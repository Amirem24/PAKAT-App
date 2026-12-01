package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.pakat.core.designsystem.components.PakatSwitch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatSecondaryButton
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.categoryColors
import kotlinx.coroutines.launch

/**
 * Smart Filter (override §6.3, UI-7): the protection surface as its
 * own page — Protection mode, AI Core updates and the Personal AI
 * Profile, moved out of Settings unchanged. Everything shown is a
 * real control or a real state: there is deliberately NO master
 * on/off switch and NO sensitivity slider, because neither exists
 * in the engine (thresholds ship inside the signed AI Core pack);
 * the header status line states the actual mode instead.
 */
@Composable
fun SmartFilterScreen(
    onOpenTestMessage: () -> Unit,
    onOpenPrivacy: () -> Unit,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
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
        refreshAiCore()
        refreshProtection()
        refreshProfile()
        loaded = true
    }

    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(
            title = stringResource(R.string.smart_title),
            subtitle = stringResource(R.string.smart_explainer),
        )
        // Explicit state label (§6.3): the mode the engine is
        // actually in, never a decorative status.
        val protective = protectionMode ==
            com.pakat.core.domain.model.ProtectionMode.PROTECTIVE
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            Box(
                modifier = Modifier.size(10.dp).clip(CircleShape)
                    .background(
                        if (protective) {
                            MaterialTheme.categoryColors.personal.fill
                        } else {
                            MaterialTheme.categoryColors.transactions.fill
                        },
                    ),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (protective) {
                        R.string.smart_status_protective
                    } else {
                        R.string.smart_status_advisory
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // Privacy page entry (UI-9, §6.6).
        Spacer(Modifier.height(16.dp))
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.privacy_title),
                description = stringResource(R.string.smart_privacy_desc),
                icon = Icons.Filled.Lock,
                onClick = onOpenPrivacy,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            PakatSwitch(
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
            PakatSwitch(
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
        // Test Message sandbox entry (UI-8, §6.4).
        Spacer(Modifier.height(20.dp))
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.test_title),
                description = stringResource(R.string.smart_test_desc),
                icon = Icons.Filled.Science,
                onClick = onOpenTestMessage,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
