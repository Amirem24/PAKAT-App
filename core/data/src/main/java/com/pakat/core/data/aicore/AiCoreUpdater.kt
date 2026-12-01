package com.pakat.core.data.aicore

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * AI Core update settings (spec 02 §9.3): consent and transport
 * preferences over app_settings. The updater is INERT until the user
 * consents — before consent it performs no network access at all
 * (M3a exit criterion).
 */
class AiCoreSettingsRepository(
    private val dbSession: DbSession,
) {
    suspend fun consentGiven(): Boolean = read(KEY_CONSENT) == "true"

    suspend fun setConsent(value: Boolean) = write(KEY_CONSENT, value.toString())

    suspend fun wifiOnly(): Boolean = read(KEY_WIFI_ONLY) != "false"

    suspend fun setWifiOnly(value: Boolean) = write(KEY_WIFI_ONLY, value.toString())

    suspend fun lastChangelog(): List<String> =
        read(KEY_CHANGELOG)?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

    suspend fun setLastChangelog(lines: List<String>) =
        write(KEY_CHANGELOG, lines.joinToString("\n"))

    /** The user's chosen protection mode (§1.1); default ADVISORY. */
    suspend fun protectionMode():
        com.pakat.core.domain.model.ProtectionMode =
        if (read(KEY_PROTECTION_MODE) == "PROTECTIVE") {
            com.pakat.core.domain.model.ProtectionMode.PROTECTIVE
        } else {
            com.pakat.core.domain.model.ProtectionMode.ADVISORY
        }

    suspend fun setProtectionMode(
        mode: com.pakat.core.domain.model.ProtectionMode,
    ) = write(KEY_PROTECTION_MODE, mode.name)

    // Protective-mode dashboard counters (M3c, doc 04 §M3c item 5):
    // event counts, not message states — auto-quarantines applied,
    // user releases of auto-quarantined messages, and not-spam
    // reports against them (reported false positives).
    suspend fun bumpProtectionStat(key: String) {
        val current = read(key)?.toLongOrNull() ?: 0L
        write(key, (current + 1).toString())
    }

    suspend fun protectionStat(key: String): Long =
        read(key)?.toLongOrNull() ?: 0L

    private suspend fun read(key: String): String? =
        runCatching { dbSession.awaitDatabase()?.appSettingsDao()?.get(key) }
            .getOrNull()

    private suspend fun write(key: String, value: String) {
        runCatching {
            dbSession.awaitDatabase()?.appSettingsDao()
                ?.put(AppSettingsEntity(key, value))
        }
    }

    companion object {
        const val KEY_CONSENT = "aicore.update_consent"
        const val KEY_WIFI_ONLY = "aicore.wifi_only"
        const val KEY_CHANGELOG = "aicore.last_changelog"
        const val KEY_PROTECTION_MODE = "aicore.protection_mode"
        const val KEY_STAT_AUTO_QUARANTINED = "protection.stat_auto_quarantined"
        const val KEY_STAT_AUTO_RELEASED = "protection.stat_auto_released"
        const val KEY_STAT_AUTO_FP = "protection.stat_auto_fp"
    }
}

/**
 * The update check itself (spec 02 §9.2/§11): signed index → package
 * download → installer verification → activation. Every failure keeps
 * the currently active pack; nothing here ever runs without consent.
 */
class AiCoreUpdater(
    private val context: Context,
    private val installer: AiCoreInstaller,
    private val settings: AiCoreSettingsRepository,
    private val rulePackRepository: RulePackRepository,
    private val modelRepository: ModelRepository,
) {

    sealed interface Outcome {
        data object NotConsented : Outcome
        data object SkippedMetered : Outcome
        data object UpToDate : Outcome
        data class Updated(val version: String) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    suspend fun checkAndUpdate(): Outcome = withContext(Dispatchers.IO) {
        if (!settings.consentGiven()) return@withContext Outcome.NotConsented
        if (settings.wifiOnly() && !isOnWifi()) {
            return@withContext Outcome.SkippedMetered
        }
        runCatching {
            val indexBytes = fetch(INDEX_URL, MAX_INDEX_BYTES)
                ?: return@withContext Outcome.Failed("index download failed")
            val index = installer.parseIndex(indexBytes)
                ?: return@withContext Outcome.Failed("index invalid")
            val indexSignature = fetch(INDEX_SIG_URL, MAX_SIG_BYTES)
                ?: return@withContext Outcome.Failed("index signature missing")
            if (!installer.verifyIndexSignature(index, indexBytes, indexSignature)) {
                return@withContext Outcome.Failed("index signature invalid")
            }
            if (index.versionCode <= installer.installedVersionCode()) {
                // The verified index describes the active pack
                // itself — refresh its eligibility marker (M3c).
                if (index.versionCode == installer.installedVersionCode()) {
                    installer.setActivePackEligible(index.protectionEligible)
                }
                return@withContext Outcome.UpToDate
            }
            val packageBytes = fetch(index.packageUrl, MAX_PACKAGE_BYTES)
                ?: return@withContext Outcome.Failed("package download failed")
            when (val staged = installer.stagePackage(packageBytes, index.packageSha256)) {
                is AiCoreInstaller.StageResult.Rejected ->
                    Outcome.Failed(staged.reason)

                is AiCoreInstaller.StageResult.Staged -> {
                    if (!installer.activateStaged()) {
                        Outcome.Failed("activation failed")
                    } else {
                        settings.setLastChangelog(staged.manifest.changelog)
                        installer.setActivePackEligible(
                            index.protectionEligible,
                        )
                        rulePackRepository.invalidate()
                        modelRepository.invalidate()
                        Outcome.Updated(staged.manifest.version)
                    }
                }
            }
        }.getOrElse { Outcome.Failed(it.message ?: "update failed") }
    }

    private fun isOnWifi(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun fetch(url: String, maxBytes: Int): ByteArray? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        connection.inputStream.use { input ->
            val buffer = ByteArray(maxBytes + 1)
            var total = 0
            while (true) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
            }
            buffer.copyOf(total)
        }
    }.getOrNull()

    companion object {
        const val INDEX_URL =
            "https://raw.githubusercontent.com/Amirem24/PAKAT-AI-Core/main/" +
                "updates/stable/ai-core.json"
        const val INDEX_SIG_URL = "$INDEX_URL.sig"
        private const val MAX_INDEX_BYTES = 256 * 1024
        private const val MAX_SIG_BYTES = 4096
        private const val MAX_PACKAGE_BYTES = 10 * 1024 * 1024
    }
}
