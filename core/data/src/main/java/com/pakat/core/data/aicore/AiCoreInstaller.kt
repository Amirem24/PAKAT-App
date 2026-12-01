package com.pakat.core.data.aicore

import android.content.Context
import com.pakat.core.domain.aicore.Ed25519
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** The signed update index (updates/stable/ai-core.json, PACKAGE-FORMAT). */
data class AiCoreIndex(
    val version: String,
    val versionCode: Int,
    val minAppVersionCode: Int,
    val packageUrl: String,
    val packageSha256: String,
    val keyId: String,
    val changelog: List<String>,
    /** `protection.eligible` from the signed index (§5.4/§10.4). */
    val protectionEligible: Boolean = false,
)

/** A verified package manifest (inside the .pakat-ai archive). */
data class AiCoreManifest(
    val version: String,
    val versionCode: Int,
    val keyId: String,
    val minAppVersionCode: Int,
    val changelog: List<String>,
    val files: List<String>,
)

/**
 * AI Core package verification + atomic install (spec 02 §11,
 * PACKAGE-FORMAT validation order):
 *
 * index signature → package SHA-256 (from the signed index) →
 * manifest signature (by key-id) → per-file digests → allowlist /
 * size / traversal limits → rule-pack smoke test → anti-downgrade →
 * staging dir → atomic pointer swap, previous version kept for
 * rollback. Anything rejected leaves the active pack untouched.
 *
 * The archive is a plain ZIP with an allowlisted layout; only data
 * files exist in it — no code, no scripts, nothing executable.
 */
class AiCoreInstaller(
    context: Context,
    private val publicKeys: Map<String, ByteArray>,
    private val appVersionCode: Int,
) {

    sealed interface StageResult {
        data class Staged(val manifest: AiCoreManifest) : StageResult
        data class Rejected(val reason: String) : StageResult
    }

    private val rootDir = File(context.filesDir, "aicore")
    private val stagingDir = File(rootDir, "staging")
    private val currentDir = File(rootDir, "current")
    private val previousDir = File(rootDir, "previous")

    // --- index ---

    fun parseIndex(indexBytes: ByteArray): AiCoreIndex? = runCatching {
        val obj = JSONObject(indexBytes.toString(Charsets.UTF_8))
        if (obj.optString("product") != PRODUCT) return null
        val changelog = obj.optJSONArray("changelog")?.let { array ->
            (0 until array.length()).map { array.optString(it) }
        } ?: emptyList()
        AiCoreIndex(
            version = obj.getString("version"),
            versionCode = obj.getInt("versionCode"),
            minAppVersionCode = obj.optInt("minAppVersionCode", 0),
            packageUrl = obj.getString("packageUrl"),
            packageSha256 = obj.getString("packageSha256").lowercase(),
            keyId = obj.getString("keyId"),
            changelog = changelog,
            protectionEligible = obj.optJSONObject("protection")
                ?.optBoolean("eligible", false) ?: false,
        )
    }.getOrNull()

    /** The index is itself signed; an unknown key-id rejects it. */
    fun verifyIndexSignature(index: AiCoreIndex, indexBytes: ByteArray, signature: ByteArray): Boolean {
        val key = publicKeys[index.keyId] ?: return false
        return Ed25519.verify(key, indexBytes, signature)
    }

    // --- package ---

    fun stagePackage(packageBytes: ByteArray, expectedSha256Hex: String): StageResult {
        if (sha256Hex(packageBytes) != expectedSha256Hex.lowercase()) {
            return StageResult.Rejected("package hash mismatch")
        }
        val entries = unzip(packageBytes)
            ?: return StageResult.Rejected("archive unreadable or over limits")
        val manifestBytes = entries[MANIFEST_PATH]
            ?: return StageResult.Rejected("manifest missing")
        val manifest = parseManifest(manifestBytes)
            ?: return StageResult.Rejected("manifest invalid")
        val key = publicKeys[manifest.keyId]
            ?: return StageResult.Rejected("unknown key-id")
        val signature = entries[SIGNATURE_PATH]
            ?: return StageResult.Rejected("signature missing")
        if (!Ed25519.verify(key, manifestBytes, signature)) {
            return StageResult.Rejected("manifest signature invalid")
        }
        if (manifest.minAppVersionCode > appVersionCode) {
            return StageResult.Rejected("requires a newer app")
        }
        val digests = entries[DIGESTS_PATH]?.toString(Charsets.UTF_8)
            ?: return StageResult.Rejected("digests missing")
        if (!verifyDigests(entries, digests)) {
            return StageResult.Rejected("file digest mismatch")
        }
        for (path in manifest.files) {
            if (path !in ALLOWED_PATHS || entries[path] == null) {
                return StageResult.Rejected("manifest file missing: $path")
            }
        }
        // Smoke test: the payload must parse as a rule pack.
        val rulesBytes = entries[RULES_PATH]
            ?: return StageResult.Rejected("rules missing")
        if (RulePackJson.parse(rulesBytes.toString(Charsets.UTF_8))
            !is RulePackJson.Result.Ok
        ) {
            return StageResult.Rejected("rules smoke test failed")
        }
        // Package format v2: the model set is all-or-nothing. A pack
        // declaring any of the three ML files must declare and carry
        // all of them — and carry none it does not declare — and
        // each must pass the strict parsers. A partial or unparsable
        // set would silently change verdict behaviour, so it rejects
        // the whole pack; a rules-only pack (v1) installs as before.
        val declaredModel = MODEL_PATHS.count { it in manifest.files }
        val carriedModel = MODEL_PATHS.count { it in entries }
        if (declaredModel != carriedModel) {
            return StageResult.Rejected("model set declaration mismatch")
        }
        if (declaredModel in 1..2) {
            return StageResult.Rejected("partial model set")
        }
        if (declaredModel == MODEL_PATHS.size) {
            val modelOk = ModelJson.parseModel(
                entries.getValue(MODEL_PATH).toString(Charsets.UTF_8),
            ) is ModelJson.Result.Ok
            val calibratorOk = ModelJson.parseCalibrator(
                entries.getValue(CALIBRATOR_PATH).toString(Charsets.UTF_8),
            ) is ModelJson.Result.Ok
            val limitsOk = ModelJson.parseLimits(
                entries.getValue(LIMITS_PATH).toString(Charsets.UTF_8),
            ) is ModelJson.Result.Ok
            if (!modelOk || !calibratorOk || !limitsOk) {
                return StageResult.Rejected("model smoke test failed")
            }
        }
        // Anti-downgrade / anti-replay (§11 step 8).
        if (manifest.versionCode <= installedVersionCode()) {
            return StageResult.Rejected("not newer than the installed pack")
        }
        // Stage: write the verified payload set, nothing else.
        runCatching {
            stagingDir.deleteRecursively()
            stagingDir.mkdirs()
            for ((path, bytes) in entries) {
                if (path !in ALLOWED_PATHS) continue
                val target = File(stagingDir, path)
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
            }
        }.getOrElse { return StageResult.Rejected("staging write failed") }
        return StageResult.Staged(manifest)
    }

    /** Atomic pointer swap: current → previous, staging → current. */
    fun activateStaged(): Boolean {
        if (!File(stagingDir, MANIFEST_PATH).exists()) return false
        return runCatching {
            previousDir.deleteRecursively()
            if (currentDir.exists()) {
                check(currentDir.renameTo(previousDir)) { "rotate failed" }
            }
            check(stagingDir.renameTo(currentDir)) { "activate failed" }
            true
        }.getOrDefault(false)
    }

    /** Restores the previous pack after a bad activation (§13). */
    fun rollback(): Boolean {
        if (!File(previousDir, MANIFEST_PATH).exists()) return false
        return runCatching {
            currentDir.deleteRecursively()
            check(previousDir.renameTo(currentDir)) { "rollback failed" }
            // The restored pack's eligibility is unknown until the
            // next verified index check — clear the marker so
            // Protective cannot stay active on an unverified pack
            // (doc 04 §M3c exit criterion).
            eligibilityFile.delete()
            true
        }.getOrDefault(false)
    }

    // --- protection eligibility (M3c) ---

    private val eligibilityFile = File(rootDir, "protection-eligible")

    /**
     * Records the ACTIVE pack's `protection.eligible`, taken from
     * the signature-verified index at install/check time. The
     * marker lives beside the pack dirs so it follows the pack
     * lifecycle (cleared by [rollback]).
     */
    fun setActivePackEligible(eligible: Boolean) {
        runCatching {
            rootDir.mkdirs()
            eligibilityFile.writeText(if (eligible) "true" else "false")
        }
    }

    /** Fail-closed: no marker (or unreadable) means not eligible. */
    fun activePackEligible(): Boolean = runCatching {
        eligibilityFile.readText().trim() == "true"
    }.getOrDefault(false)

    fun installedManifest(): AiCoreManifest? {
        val file = File(currentDir, MANIFEST_PATH)
        if (!file.exists()) return null
        return runCatching { parseManifest(file.readBytes()) }.getOrNull()
    }

    fun installedVersionCode(): Int = installedManifest()?.versionCode ?: 0

    /** The active updated rules file, when a verified pack is installed. */
    fun activeRulesFile(): File? {
        val file = File(currentDir, RULES_PATH)
        return file.takeIf { it.exists() }
    }

    // --- internals ---

    private fun parseManifest(bytes: ByteArray): AiCoreManifest? = runCatching {
        val obj = JSONObject(bytes.toString(Charsets.UTF_8))
        if (obj.optString("product") != PRODUCT) return null
        val files = obj.optJSONArray("files")?.let { array ->
            (0 until array.length()).map { array.optString(it) }
        } ?: return null
        val changelog = obj.optJSONArray("changelog")?.let { array ->
            (0 until array.length()).map { array.optString(it) }
        } ?: emptyList()
        AiCoreManifest(
            version = obj.getString("version"),
            versionCode = obj.getInt("versionCode"),
            keyId = obj.getString("keyId"),
            minAppVersionCode = obj.optInt("minAppVersionCode", 0),
            changelog = changelog,
            files = files,
        )
    }.getOrNull()

    private fun unzip(bytes: ByteArray): Map<String, ByteArray>? {
        val entries = mutableMapOf<String, ByteArray>()
        var total = 0L
        return runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    // Exact allowlist names only — traversal is impossible
                    // because nothing outside the set is ever written.
                    if (entry.name !in ALLOWED_PATHS) return null
                    if (entries.size >= MAX_ENTRIES) return null
                    val content = zip.readBytes()
                    if (content.size > MAX_ENTRY_BYTES) return null
                    total += content.size
                    if (total > MAX_TOTAL_BYTES) return null
                    entries[entry.name] = content
                    zip.closeEntry()
                }
            }
            entries
        }.getOrNull()
    }

    private fun verifyDigests(entries: Map<String, ByteArray>, digestsText: String): Boolean {
        val listed = mutableMapOf<String, String>()
        for (line in digestsText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val parts = trimmed.split(Regex("\\s+"), limit = 2)
            if (parts.size != 2) return false
            listed[parts[1].trim()] = parts[0].lowercase()
        }
        // Every payload file must be listed and match. The signature
        // files authenticate themselves (the manifest signature is
        // verified directly; this digest list is inside the signed
        // set by path, not by content).
        for ((path, bytes) in entries) {
            if (path.startsWith("signatures/")) continue
            val expected = listed[path] ?: return false
            if (sha256Hex(bytes) != expected) return false
        }
        return true
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val PRODUCT = "PAKAT_AI_CORE"
        const val MANIFEST_PATH = "manifest.json"
        const val RULES_PATH = "rules/rules.json"
        const val MODEL_PATH = "model/model.json"
        const val CALIBRATOR_PATH = "metadata/calibrator-params.json"
        const val LIMITS_PATH = "metadata/personalization-limits.json"
        const val SIGNATURE_PATH = "signatures/manifest.sig"
        const val DIGESTS_PATH = "signatures/digests.sha256"

        /** Package format v2: the ML artefact set (all-or-nothing). */
        val MODEL_PATHS = listOf(MODEL_PATH, CALIBRATOR_PATH, LIMITS_PATH)

        /** Production signing key (key-id → raw Ed25519 public key). */
        const val PRODUCTION_KEY_ID = "pakat-ai-2026-1"
        const val PRODUCTION_PUBLIC_KEY_B64 = "2jFuXIJWinOgwzj1Nr2tStJqZs5zOeRJ8MDTMnmTl80="

        private const val MAX_ENTRIES = 16
        private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 8 * 1024 * 1024

        private val ALLOWED_PATHS = setOf(
            MANIFEST_PATH,
            RULES_PATH,
            MODEL_PATH,
            CALIBRATOR_PATH,
            LIMITS_PATH,
            SIGNATURE_PATH,
            DIGESTS_PATH,
        )

        fun productionKeys(): Map<String, ByteArray> = mapOf(
            PRODUCTION_KEY_ID to android.util.Base64.decode(
                PRODUCTION_PUBLIC_KEY_B64,
                android.util.Base64.DEFAULT,
            ),
        )
    }
}
