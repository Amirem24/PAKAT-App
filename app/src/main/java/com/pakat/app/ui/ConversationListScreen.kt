package com.pakat.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.pakat.app.R
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.ConversationOrdering
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The Classic inbox (§7.1) with §7.2 organisation: Provider conversations
 * with the ThreadMetadata overlay applied — pinned first, newest first,
 * archived excluded (the Archive view shows those instead). Long-press
 * enters selection mode with bulk Pin / Archive / Mute actions; the
 * writes go through [ConversationOrganisationRepository] and the list
 * reloads from the merged state, so what shows is what persisted.
 * Reloads whenever the screen resumes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    onOpenThread: (Long) -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    var allConversations by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        allConversations = conversationRepository.listConversations()
        loaded = true
    }

    LaunchedEffect(Unit) { reload() }
    val lifecycleOwner = LocalContext.current as LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { reload() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val displayed = if (showArchived) {
        ConversationOrdering.archived(allConversations)
    } else {
        ConversationOrdering.inbox(allConversations)
    }
    val selectedConversations = displayed.filter { it.threadId in selection }
    val allSelectedPinned = selectedConversations.isNotEmpty() && selectedConversations.all { it.pinned }
    val allSelectedMuted = selectedConversations.isNotEmpty() && selectedConversations.all { it.muted }

    fun applyBulk(write: suspend (Long) -> Boolean) {
        val targets = selection.toList()
        selection = emptySet()
        scope.launch {
            targets.forEach { write(it) }
            reload()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            selection.isNotEmpty() ->
                                stringResource(R.string.selected_count, selection.size)
                            showArchived -> stringResource(R.string.archive_title)
                            else -> stringResource(R.string.conv_title)
                        },
                    )
                },
                actions = {
                    if (selection.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                applyBulk { id -> organisationRepository.setPinned(id, !allSelectedPinned) }
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (allSelectedPinned) R.string.action_unpin else R.string.action_pin,
                                ),
                            )
                        }
                        TextButton(
                            onClick = {
                                applyBulk { id -> organisationRepository.setMuted(id, !allSelectedMuted) }
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (allSelectedMuted) R.string.action_unmute else R.string.action_mute,
                                ),
                            )
                        }
                        TextButton(
                            onClick = {
                                applyBulk { id -> organisationRepository.setArchived(id, !showArchived) }
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (showArchived) R.string.action_unarchive else R.string.action_archive,
                                ),
                            )
                        }
                        TextButton(onClick = { selection = emptySet() }) {
                            Text(stringResource(R.string.action_close))
                        }
                    } else {
                        TextButton(
                            onClick = {
                                showArchived = !showArchived
                                selection = emptySet()
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (showArchived) R.string.conv_title else R.string.archive_title,
                                ),
                            )
                        }
                        TextButton(onClick = onOpenDiagnostics) {
                            Text(stringResource(R.string.conv_diagnostics))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (loaded && displayed.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (showArchived) R.string.archive_empty else R.string.conv_empty,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(displayed, key = { it.threadId }) { conversation ->
                    ConversationRow(
                        conversation = conversation,
                        selected = conversation.threadId in selection,
                        onClick = {
                            if (selection.isNotEmpty()) {
                                selection = selection.toggle(conversation.threadId)
                            } else {
                                onOpenThread(conversation.threadId)
                            }
                        },
                        onLongClick = {
                            selection = selection + conversation.threadId
                        },
                    )
                }
            }
        }
    }
}

private fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val summary = conversation.summary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surface,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = conversation.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (summary.hasUnread) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (summary.hasUnread) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatListTime(summary.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (conversation.pinned) {
                Text(
                    text = stringResource(R.string.label_pinned),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (conversation.muted) {
                Text(
                    text = stringResource(R.string.label_muted),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.hasUnread) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

/** Today → time; this year → day/month; older → full date. Locale-driven (fa gets Jalali). */
private fun formatListTime(timestampMillis: Long): String {
    if (timestampMillis <= 0) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    val pattern = when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "HH:mm"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> "d MMM"
        else -> "yyyy/MM/dd"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMillis))
}
