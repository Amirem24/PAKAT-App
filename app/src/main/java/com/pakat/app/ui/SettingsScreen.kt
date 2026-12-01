package com.pakat.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.app.ui.components.PakatPageHeader
import com.pakat.app.ui.components.PakatSecondaryButton
import com.pakat.app.ui.components.PakatSectionTitle
import com.pakat.app.ui.components.PakatSettingRow
import com.pakat.app.ui.components.PakatSurfaceCard
import com.pakat.core.domain.model.LockScreenPrivacy
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.domain.repository.ReactionRepository
import kotlinx.coroutines.launch

/**
 * Settings — functional skeleton (the design pass comes later). For now
 * it carries the one user-visible switch M2b needs: the Tapback-SMS
 * setting (§7.3), which defaults OFF and is the only path by which a
 * local reaction ever leaves the device.
 */
@Composable
fun SettingsScreen(
    reactionRepository: ReactionRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
) {
    val scope = rememberCoroutineScope()
    // Hoisted for the whole screen: the AI Core and Profile sections
    // both use it, and the grouped cards are separate lambdas now.
    val context = androidx.compose.ui.platform.LocalContext.current
    var tapbackEnabled by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(LockScreenPrivacy.FULL) }
    var loaded by remember { mutableStateOf(false) }

    // M3a step 7: AI Core update state (§9.3).
    var aiConsent by remember { mutableStateOf(false) }
    var aiWifiOnly by remember { mutableStateOf(true) }
    var aiPackId by remember { mutableStateOf("") }
    var aiPackVersion by remember { mutableStateOf(0) }
    var aiInstalledLabel by remember { mutableStateOf<String?>(null) }
    var aiChangelog by remember { mutableStateOf<List<String>>(emptyList()) }
    var aiStatus by remember { mutableStateOf<String?>(null) }
    var aiChecking by remember { mutableStateOf(false) }

    // M3c step 1: Protection mode state (§1.1/§15).
    var protectionMode by remember {
        mutableStateOf(
            com.pakat.core.domain.model.ProtectionMode.ADVISORY,
        )
    }
    var packEligible by remember { mutableStateOf(false) }
    var protectionStats by remember { mutableStateOf<Triple<Long, Long, Long>?>(null) }

    suspend fun refreshProtection() {
        protectionMode = protectionGate.mode()
        packEligible = protectionGate.activePackEligible()
        protectionStats = Triple(
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_QUARANTINED,
            ),
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_RELEASED,
            ),
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_FP,
            ),
        )
    }

    // M3b step 6: Personal AI Profile state (§6.5).
    var profileStats by remember {
        mutableStateOf<
            com.pakat.core.domain.repository.PersonalProfileStats?,
            >(null)
    }
    var profileStatus by remember { mutableStateOf<String?>(null) }

    suspend fun refreshProfile() {
        profileStats = personalProfileRepository.stats()
    }

    suspend fun refreshAiCore() {
        aiConsent = aiCoreSettingsRepository.consentGiven()
        aiWifiOnly = aiCoreSettingsRepository.wifiOnly()
        val pack = rulePackRepository.activePack()
        aiPackId = pack.packId
        aiPackVersion = pack.version
        aiInstalledLabel = aiCoreInstaller.installedManifest()?.version
        aiChangelog = aiCoreSettingsRepository.lastChangelog()
    }

    LaunchedEffect(Unit) {
        tapbackEnabled = reactionRepository.tapbackSmsEnabled()
        privacy = notificationPreferencesRepository.lockScreenPrivacy()
        refreshAiCore()
        refreshProtection()
        refreshProfile()
        loaded = true
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        PakatPageHeader(title = stringResource(R.string.settings_title))

        // Override §6.8: clear groups, each a heading + one shared
        // white container — no long list of separate cards.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_messaging),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.settings_tapback_title),
                description = stringResource(R.string.settings_tapback_desc),
                icon = Icons.Filled.EmojiEmotions,
            ) {
                Switch(
                    checked = tapbackEnabled,
                    enabled = loaded,
                    onCheckedChange = { checked ->
                        tapbackEnabled = checked
                        scope.launch { reactionRepository.setTapbackSmsEnabled(checked) }
                    },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_notifications),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
        Text(
            text = stringResource(R.string.settings_privacy_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.settings_privacy_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LockScreenPrivacy.entries.forEach { candidate ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                androidx.compose.material3.RadioButton(
                    selected = privacy == candidate,
                    enabled = loaded,
                    onClick = {
                        privacy = candidate
                        scope.launch {
                            notificationPreferencesRepository.setLockScreenPrivacy(candidate)
                        }
                    },
                )
                Text(
                    text = stringResource(
                        when (candidate) {
                            LockScreenPrivacy.FULL -> R.string.settings_privacy_full
                            LockScreenPrivacy.SENDER_ONLY -> R.string.settings_privacy_sender
                            LockScreenPrivacy.HIDDEN -> R.string.settings_privacy_hidden
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        }

        // --- Protection mode (M3c, §1.1/§15): the Protective option
        // exists only while the active AI Core pack is eligible.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.protection_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
        Text(
            text = stringResource(R.string.protection_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.RadioButton(
                selected = protectionMode ==
                    com.pakat.core.domain.model.ProtectionMode.ADVISORY,
                onClick = {
                    scope.launch {
                        protectionGate.setMode(
                            com.pakat.core.domain.model.ProtectionMode.ADVISORY,
                        )
                        protectionMode =
                            com.pakat.core.domain.model.ProtectionMode.ADVISORY
                    }
                },
            )
            Text(
                text = stringResource(R.string.protection_advisory),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.RadioButton(
                selected = protectionMode ==
                    com.pakat.core.domain.model.ProtectionMode.PROTECTIVE,
                enabled = packEligible,
                onClick = {
                    scope.launch {
                        protectionGate.setMode(
                            com.pakat.core.domain.model.ProtectionMode.PROTECTIVE,
                        )
                        protectionMode =
                            com.pakat.core.domain.model.ProtectionMode.PROTECTIVE
                    }
                },
            )
            Text(
                text = stringResource(R.string.protection_protective),
                style = MaterialTheme.typography.bodyMedium,
                color = if (packEligible) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (!packEligible) {
            Text(
                text = stringResource(R.string.protection_not_eligible),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (protectionMode ==
            com.pakat.core.domain.model.ProtectionMode.PROTECTIVE
        ) {
            Text(
                text = stringResource(R.string.protection_active_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        protectionStats?.let { (auto, released, fp) ->
            if (auto > 0 || released > 0 || fp > 0) {
                Text(
                    text = stringResource(
                        R.string.protection_stats,
                        auto.toInt(),
                        released.toInt(),
                        fp.toInt(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        }

        // --- AI Core (§9.3): version, consent, transport, manual check.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.aicore_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
        Text(
            text = stringResource(R.string.aicore_active_pack, aiPackId, aiPackVersion),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        aiInstalledLabel?.let { version ->
            Text(
                text = stringResource(R.string.aicore_installed_version, version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PakatSettingRow(
            title = stringResource(R.string.aicore_consent),
            description = stringResource(R.string.aicore_consent_desc),
            icon = Icons.Filled.Update,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Switch(
                checked = aiConsent,
                enabled = loaded,
                onCheckedChange = { checked ->
                    aiConsent = checked
                    scope.launch { aiCoreSettingsRepository.setConsent(checked) }
                },
            )
        }
        PakatSettingRow(
            title = stringResource(R.string.aicore_wifi_only),
            icon = Icons.Filled.Wifi,
        ) {
            Switch(
                checked = aiWifiOnly,
                enabled = loaded,
                onCheckedChange = { checked ->
                    aiWifiOnly = checked
                    scope.launch { aiCoreSettingsRepository.setWifiOnly(checked) }
                },
            )
        }
        PakatSecondaryButton(
            text = stringResource(
                if (aiChecking) R.string.aicore_checking else R.string.aicore_check,
            ),
            enabled = loaded && !aiChecking,
            modifier = Modifier.padding(top = 12.dp),
            onClick = {
                aiChecking = true
                aiStatus = null
                scope.launch {
                    val outcome = aiCoreUpdater.checkAndUpdate()
                    aiStatus = when (outcome) {
                        com.pakat.core.data.aicore.AiCoreUpdater.Outcome.NotConsented ->
                            context.getString(R.string.aicore_not_consented)

                        com.pakat.core.data.aicore.AiCoreUpdater.Outcome.SkippedMetered ->
                            context.getString(R.string.aicore_skipped_metered)

                        com.pakat.core.data.aicore.AiCoreUpdater.Outcome.UpToDate ->
                            context.getString(R.string.aicore_up_to_date)

                        is com.pakat.core.data.aicore.AiCoreUpdater.Outcome.Updated ->
                            context.getString(R.string.aicore_updated, outcome.version)

                        is com.pakat.core.data.aicore.AiCoreUpdater.Outcome.Failed ->
                            context.getString(R.string.aicore_failed, outcome.reason)
                    }
                    refreshAiCore()
                    refreshProtection()
                    aiChecking = false
                }
            },
        )
        aiStatus?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (aiChangelog.isNotEmpty()) {
            Text(
                text = stringResource(R.string.aicore_changelog_title),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp),
            )
            aiChangelog.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        }

        // --- Personal AI Profile (§6.5): stats, export/import, reset.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.profile_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
        Text(
            text = stringResource(R.string.profile_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        profileStats?.let { stats ->
            Text(
                text = stringResource(
                    R.string.profile_stats,
                    stats.spamExamples,
                    stats.hamExamples,
                    stats.activeFeatures,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (stats.frozen) {
                Text(
                    text = stringResource(R.string.profile_frozen),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val json = personalProfileRepository.exportJson()
                    val written = json != null && runCatching {
                        context.contentResolver.openOutputStream(uri)
                            ?.use { it.write(json.toByteArray()) }
                    }.isSuccess
                    profileStatus = context.getString(
                        if (written) {
                            R.string.profile_exported
                        } else {
                            R.string.profile_export_failed
                        },
                    )
                }
            }
        }
        val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .OpenDocument(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val ok = runCatching {
                        val text = context.contentResolver
                            .openInputStream(uri)
                            ?.readBytes()?.toString(Charsets.UTF_8)
                        text != null &&
                            personalProfileRepository.importJson(text)
                    }.getOrDefault(false)
                    profileStatus = context.getString(
                        if (ok) {
                            R.string.profile_imported
                        } else {
                            R.string.profile_import_failed
                        },
                    )
                    refreshProfile()
                }
            }
        }
        Row {
            androidx.compose.material3.TextButton(
                enabled = loaded,
                onClick = {
                    exportLauncher.launch("pakat-personal-profile.json")
                },
            ) { Text(stringResource(R.string.profile_export)) }
            androidx.compose.material3.TextButton(
                enabled = loaded,
                onClick = {
                    importLauncher.launch(arrayOf("application/json"))
                },
            ) { Text(stringResource(R.string.profile_import)) }
            androidx.compose.material3.TextButton(
                enabled = loaded,
                onClick = {
                    scope.launch {
                        personalProfileRepository.reset()
                        profileStatus =
                            context.getString(R.string.profile_reset_done)
                        refreshProfile()
                    }
                },
            ) { Text(stringResource(R.string.profile_reset)) }
        }
        profileStatus?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
        Spacer(Modifier.height(12.dp))
    }
}
