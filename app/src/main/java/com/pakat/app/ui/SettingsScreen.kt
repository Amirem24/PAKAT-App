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
    }
}
