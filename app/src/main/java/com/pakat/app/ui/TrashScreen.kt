package com.pakat.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.domain.model.TrashEntry
import com.pakat.core.domain.model.TrashOutcome
import com.pakat.core.domain.repository.TrashRepository
import kotlinx.coroutines.launch

/**
 * The Trash screen (§7.4): snapshots of deleted conversations with
 * Restore and Delete Forever. Opening the screen first purges snapshots
 * past the retention window. Every action reports its real outcome —
 * a health-gate refusal is explained, never silently swallowed.
 */
@Composable
fun TrashScreen(
    trashRepository: TrashRepository,
) {
    var entries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<TrashEntry?>(null) }
    var confirmDeleteForever by remember { mutableStateOf<TrashEntry?>(null) }
    var errorOutcome by remember { mutableStateOf<TrashOutcome?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        trashRepository.purgeExpired(System.currentTimeMillis())
        entries = trashRepository.listTrash()
        loaded = true
    }

    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().pakatCanvas(PakatGradientLevel.Header)) {
        Text(
            text = stringResource(R.string.trash_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
        )
        if (loaded && entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.trash_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries, key = { it.snapshotId }) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { picked = entry }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = entry.addresses.joinToString(", "),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.snippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.trash_messages_count, entry.messageCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    picked?.let { entry ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(entry.addresses.joinToString(", ")) },
            text = { Text(stringResource(R.string.trash_messages_count, entry.messageCount)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        picked = null
                        scope.launch {
                            val outcome = trashRepository.restore(entry.snapshotId)
                            if (outcome != TrashOutcome.Success) errorOutcome = outcome
                            reload()
                        }
                    },
                ) {
                    Text(stringResource(R.string.trash_restore))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        picked = null
                        confirmDeleteForever = entry
                    },
                ) {
                    Text(stringResource(R.string.trash_delete_forever))
                }
            },
        )
    }

    confirmDeleteForever?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDeleteForever = null },
            title = { Text(stringResource(R.string.trash_delete_forever)) },
            text = { Text(stringResource(R.string.trash_delete_forever_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteForever = null
                        scope.launch {
                            if (!trashRepository.deleteForever(entry.snapshotId)) {
                                errorOutcome = TrashOutcome.DbUnhealthy
                            }
                            reload()
                        }
                    },
                ) {
                    Text(stringResource(R.string.trash_delete_forever))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteForever = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    errorOutcome?.let { outcome ->
        AlertDialog(
            onDismissRequest = { errorOutcome = null },
            title = { Text(stringResource(R.string.trash_title)) },
            text = {
                Text(
                    stringResource(
                        when (outcome) {
                            TrashOutcome.DbUnhealthy -> R.string.trash_error_db
                            TrashOutcome.ContainsMms -> R.string.trash_error_mms
                            else -> R.string.trash_error_generic
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { errorOutcome = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
