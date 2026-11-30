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
import com.pakat.core.domain.repository.ReactionRepository
import kotlinx.coroutines.launch

/**
 * Settings — functional skeleton (the design pass comes later). For now
 * it carries the one user-visible switch M2b needs: the Tapback-SMS
 * setting (§7.3), which defaults OFF and is the only path by which a
 * local reaction ever leaves the device.
 */
@Composable
fun SettingsScreen(reactionRepository: ReactionRepository) {
    val scope = rememberCoroutineScope()
    var tapbackEnabled by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        tapbackEnabled = reactionRepository.tapbackSmsEnabled()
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
    }
}
