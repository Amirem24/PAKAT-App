package com.pakat.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
) {
    val scope = rememberCoroutineScope()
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
        loaded = true
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_tapback_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.settings_tapback_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = tapbackEnabled,
                enabled = loaded,
                onCheckedChange = { checked ->
                    tapbackEnabled = checked
                    scope.launch { reactionRepository.setTapbackSmsEnabled(checked) }
                },
            )
        }
        Text(
            text = stringResource(R.string.settings_privacy_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 24.dp),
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

        // --- AI Core (§9.3): version, consent, transport, manual check.
        Text(
            text = stringResource(R.string.aicore_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 24.dp),
        )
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.aicore_consent),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.aicore_consent_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = aiConsent,
                enabled = loaded,
                onCheckedChange = { checked ->
                    aiConsent = checked
                    scope.launch { aiCoreSettingsRepository.setConsent(checked) }
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.aicore_wifi_only),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = aiWifiOnly,
                enabled = loaded,
                onCheckedChange = { checked ->
                    aiWifiOnly = checked
                    scope.launch { aiCoreSettingsRepository.setWifiOnly(checked) }
                },
            )
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.material3.TextButton(
            enabled = loaded && !aiChecking,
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
                    aiChecking = false
                }
            },
        ) {
            Text(
                text = stringResource(
                    if (aiChecking) R.string.aicore_checking else R.string.aicore_check,
                ),
            )
        }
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
}
