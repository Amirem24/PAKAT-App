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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.domain.model.LockScreenPrivacy
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.domain.repository.ReactionRepository
import kotlinx.coroutines.launch

/**
 * Settings (override §6.8 groups, UI-6/UI-7): Messaging (the
 * Tapback-SMS switch, §7.3, default OFF — the only path by which a
 * local reaction ever leaves the device), Notifications (lock-screen
 * privacy) and the entry into the Smart Filter page, which carries
 * Protection, AI Core and the Personal Profile.
 */
@Composable
fun SettingsScreen(
    reactionRepository: ReactionRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    onOpenSmartFilter: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tapbackEnabled by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(LockScreenPrivacy.FULL) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        tapbackEnabled = reactionRepository.tapbackSmsEnabled()
        privacy = notificationPreferencesRepository.lockScreenPrivacy()
        loaded = true
    }

    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Soft)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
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
                PakatSwitch(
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

        // The Smart Filter page (UI-7) carries Protection, AI Core
        // and the Personal Profile now; Settings keeps the entry.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.aicore_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.smart_title),
                description = stringResource(R.string.settings_smartfilter_desc),
                icon = Icons.Filled.Shield,
                onClick = onOpenSmartFilter,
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
