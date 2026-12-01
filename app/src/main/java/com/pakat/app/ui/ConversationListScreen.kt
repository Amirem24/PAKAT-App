package com.pakat.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.pakat.core.domain.model.CombinedFilter
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.ConversationCategorizer
import com.pakat.core.domain.model.ConversationCategory
import com.pakat.core.domain.model.ConversationOrdering
import com.pakat.core.domain.model.Folder
import com.pakat.core.domain.model.InboxMode
import com.pakat.core.domain.model.SmartFolderMatcher
import com.pakat.core.domain.model.SmartRule
import com.pakat.core.domain.model.TrashOutcome
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.FolderRepository
import com.pakat.core.domain.repository.InboxPreferencesRepository
import com.pakat.core.domain.repository.TrashRepository
import kotlinx.coroutines.launch

/**
 * The inbox in its three §7.1 layouts — Classic (one list, visible
 * quarantine entry with counter), Categorized (Personal / Banking-OTP /
 * Service / Promotions / Spam-Quarantine sections) and Combined (quick
 * filters + instant folder access) — with §7.2 organisation: long-press
 * selection with bulk Pin / Archive / Mute / Add-to-folder, the Archive
 * view, and user folders (custom membership + smart rules, §4.4).
 *
 * The layout is a persisted view preference only; switching it touches
 * no conversation state. Reloads whenever the screen resumes, and every
 * list renders from repository state, so what shows is what persisted.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    onOpenThread: (Long) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenContacts: () -> Unit,
) {
    var allConversations by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var mode by remember { mutableStateOf(InboxMode.CLASSIC) }
    var folders by remember { mutableStateOf<List<Folder>>(emptyList()) }
    var memberships by remember { mutableStateOf<Map<Long, Set<Long>>>(emptyMap()) }
    var quarantineCount by remember { mutableStateOf(0) }
    var activeFolder by remember { mutableStateOf<Folder?>(null) }
    var combinedFilter by remember { mutableStateOf(CombinedFilter.ALL) }
    var showLayoutMenu by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showAddToFolder by remember { mutableStateOf(false) }
    var folderToEdit by remember { mutableStateOf<Folder?>(null) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var trashError by remember { mutableStateOf<TrashOutcome?>(null) }
    var retentionDays by remember { mutableStateOf(30) }
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        allConversations = conversationRepository.listConversations()
        folders = folderRepository.listFolders()
        quarantineCount = conversationRepository.quarantinedMessageCount()
        retentionDays = trashRepository.retentionDays()
        memberships = folders.filter { it.smartRule == null }
            .associate { it.id to folderRepository.folderThreadIds(it.id) }
        mode = inboxPreferencesRepository.inboxMode()
        // A folder deleted elsewhere must not strand the folder view.
        activeFolder = activeFolder?.let { current ->
            folders.firstOrNull { it.id == current.id }
        }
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

    val inbox = ConversationOrdering.inbox(allConversations)
    val folder = activeFolder
    val displayed = when {
        showArchived -> ConversationOrdering.archived(allConversations)
        folder != null -> folderConversations(folder, inbox, memberships)
        else -> inbox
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
                            folder != null -> folder.name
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
                        if (folder != null && folder.smartRule == null) {
                            TextButton(
                                onClick = {
                                    applyBulk { id -> folderRepository.setMembership(folder.id, id, false) }
                                },
                            ) {
                                Text(stringResource(R.string.folder_remove_from))
                            }
                        }
                        TextButton(onClick = { showTrashConfirm = true }) {
                            Text(stringResource(R.string.action_delete))
                        }
                        TextButton(onClick = { showAddToFolder = true }) {
                            Text(stringResource(R.string.folder_add_to))
                        }
                        TextButton(onClick = { selection = emptySet() }) {
                            Text(stringResource(R.string.action_close))
                        }
                    } else if (folder != null) {
                        TextButton(onClick = { activeFolder = null }) {
                            Text(stringResource(R.string.action_close))
                        }
                    } else {
                        Box {
                            TextButton(onClick = { showLayoutMenu = true }) {
                                Text(stringResource(R.string.layout_label))
                            }
                            DropdownMenu(
                                expanded = showLayoutMenu,
                                onDismissRequest = { showLayoutMenu = false },
                            ) {
                                InboxMode.entries.forEach { candidate ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(modeLabel(candidate)) +
                                                    if (candidate == mode) " ✓" else "",
                                            )
                                        },
                                        onClick = {
                                            showLayoutMenu = false
                                            mode = candidate
                                            scope.launch {
                                                inboxPreferencesRepository.setInboxMode(candidate)
                                            }
                                        },
                                    )
                                }
                            }
                        }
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
                        TextButton(onClick = onOpenTrash) {
                            Text(stringResource(R.string.trash_title))
                        }
                        TextButton(onClick = onOpenDiagnostics) {
                            Text(stringResource(R.string.conv_diagnostics))
                        }
                        TextButton(onClick = onOpenSettings) {
                            Text(stringResource(R.string.settings_title))
                        }
                        TextButton(onClick = onOpenSearch) {
                            Text(stringResource(R.string.search_title))
                        }
                        TextButton(onClick = onOpenContacts) {
                            Text(stringResource(R.string.contacts_title))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (folder == null && !showArchived && mode == InboxMode.COMBINED) {
                FolderChipsRow(
                    folders = folders,
                    onOpenFolder = { activeFolder = it },
                    onNewFolder = { showNewFolder = true },
                    onEditFolder = { folderToEdit = it },
                )
                CombinedFilterRow(
                    filter = combinedFilter,
                    onFilterChange = { combinedFilter = it },
                )
            }
            when {
                loaded && displayed.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            when {
                                folder != null -> R.string.folder_empty
                                showArchived -> R.string.archive_empty
                                mode == InboxMode.COMBINED && combinedFilter != CombinedFilter.ALL ->
                                    R.string.filter_empty
                                else -> R.string.conv_empty
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                folder == null && !showArchived && mode == InboxMode.CATEGORIZED -> {
                    val grouped = ConversationCategory.entries.map { category ->
                        category to displayed.filter {
                            ConversationCategorizer.categorize(it, hasQuarantinedMessages = it.hasQuarantinedMessages) == category
                        }
                    }.filter { it.second.isNotEmpty() }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        grouped.forEach { (category, conversations) ->
                            item(key = "cat-$category") {
                                SectionHeader(stringResource(categoryLabel(category)))
                            }
                            items(conversations, key = { "cat-$category-${it.threadId}" }) { conversation ->
                                ConversationRow(
                                    conversation = conversation,
                                    selected = conversation.threadId in selection,
                                    onClick = { onRowClick(conversation, selection, onOpenThread) { selection = it } },
                                    onLongClick = { selection = selection + conversation.threadId },
                                )
                            }
                        }
                    }
                }

                else -> {
                    val baseRows = if (folder == null && !showArchived && mode == InboxMode.COMBINED) {
                        CombinedFilter.apply(combinedFilter, displayed)
                    } else {
                        displayed
                    }
                    // A thread with a quarantined message leaves the
                    // inbox in every layout (device bug, 2026-12-01:
                    // it stayed listed in Classic/Combined). It stays
                    // reachable through the quarantine entry below /
                    // the Categorized layout's quarantine section, and
                    // in folder and archive views where membership is
                    // explicit.
                    val rows = if (folder == null && !showArchived) {
                        baseRows.filterNot { it.hasQuarantinedMessages }
                    } else {
                        baseRows
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        if (folder == null && !showArchived &&
                            (mode == InboxMode.CLASSIC || mode == InboxMode.COMBINED) &&
                            quarantineCount > 0
                        ) {
                            item(key = "quarantine-entry") {
                                QuarantineEntryRow(
                                    count = quarantineCount,
                                    onClick = {
                                        mode = InboxMode.CATEGORIZED
                                        scope.launch {
                                            inboxPreferencesRepository.setInboxMode(InboxMode.CATEGORIZED)
                                        }
                                    },
                                )
                            }
                        }
                        items(rows, key = { it.threadId }) { conversation ->
                            ConversationRow(
                                conversation = conversation,
                                selected = conversation.threadId in selection,
                                onClick = { onRowClick(conversation, selection, onOpenThread) { selection = it } },
                                onLongClick = { selection = selection + conversation.threadId },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFolder) {
        NewFolderDialog(
            onDismiss = { showNewFolder = false },
            onCreate = { name, rule ->
                showNewFolder = false
                scope.launch {
                    folderRepository.createFolder(name, rule)
                    reload()
                }
            },
        )
    }

    if (showAddToFolder) {
        AddToFolderDialog(
            folders = folders.filter { it.smartRule == null },
            onDismiss = { showAddToFolder = false },
            onPick = { target ->
                showAddToFolder = false
                applyBulk { id -> folderRepository.setMembership(target.id, id, true) }
            },
        )
    }

    if (showTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showTrashConfirm = false },
            title = { Text(stringResource(R.string.trash_confirm_title)) },
            text = { Text(stringResource(R.string.trash_confirm_body, retentionDays)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTrashConfirm = false
                        val targets = selection.toList()
                        selection = emptySet()
                        scope.launch {
                            var firstError: TrashOutcome? = null
                            targets.forEach { id ->
                                val outcome = trashRepository.trashConversation(id)
                                if (outcome != TrashOutcome.Success && firstError == null) {
                                    firstError = outcome
                                }
                            }
                            trashError = firstError
                            reload()
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTrashConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    trashError?.let { outcome ->
        AlertDialog(
            onDismissRequest = { trashError = null },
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
                TextButton(onClick = { trashError = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    folderToEdit?.let { target ->
        EditFolderDialog(
            folder = target,
            onDismiss = { folderToEdit = null },
            onRename = { name ->
                folderToEdit = null
                scope.launch {
                    folderRepository.renameFolder(target.id, name)
                    reload()
                }
            },
            onDelete = {
                folderToEdit = null
                if (activeFolder?.id == target.id) activeFolder = null
                scope.launch {
                    folderRepository.deleteFolder(target.id)
                    reload()
                }
            },
        )
    }
}

private fun onRowClick(
    conversation: Conversation,
    selection: Set<Long>,
    onOpenThread: (Long) -> Unit,
    setSelection: (Set<Long>) -> Unit,
) {
    if (selection.isNotEmpty()) {
        setSelection(selection.toggle(conversation.threadId))
    } else {
        onOpenThread(conversation.threadId)
    }
}

private fun folderConversations(
    folder: Folder,
    inbox: List<Conversation>,
    memberships: Map<Long, Set<Long>>,
): List<Conversation> =
    if (folder.smartRule != null) {
        inbox.filter { SmartFolderMatcher.matches(folder, it) }
    } else {
        val ids = memberships[folder.id].orEmpty()
        inbox.filter { it.threadId in ids }
    }

private fun modeLabel(mode: InboxMode): Int = when (mode) {
    InboxMode.CLASSIC -> R.string.mode_classic
    InboxMode.CATEGORIZED -> R.string.mode_categorized
    InboxMode.COMBINED -> R.string.mode_combined
}

private fun categoryLabel(category: ConversationCategory): Int = when (category) {
    ConversationCategory.PERSONAL -> R.string.cat_personal
    ConversationCategory.BANKING_OTP -> R.string.cat_banking
    ConversationCategory.SERVICE -> R.string.cat_service
    ConversationCategory.PROMOTIONS -> R.string.cat_promotions
    ConversationCategory.SPAM_QUARANTINE -> R.string.cat_spam
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun QuarantineEntryRow(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.quarantine_entry),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.quarantine_count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChipsRow(
    folders: List<Folder>,
    onOpenFolder: (Folder) -> Unit,
    onNewFolder: () -> Unit,
    onEditFolder: (Folder) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        folders.forEach { folder ->
            Box(
                modifier = Modifier.combinedClickable(
                    onClick = { onOpenFolder(folder) },
                    onLongClick = { onEditFolder(folder) },
                ),
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onOpenFolder(folder) },
                    label = { Text(folder.name) },
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        FilterChip(
            selected = false,
            onClick = onNewFolder,
            label = { Text("+ " + stringResource(R.string.folder_new)) },
        )
    }
}

@Composable
private fun CombinedFilterRow(filter: CombinedFilter, onFilterChange: (CombinedFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = filter == CombinedFilter.ALL,
            onClick = { onFilterChange(CombinedFilter.ALL) },
            label = { Text(stringResource(R.string.filter_all)) },
        )
        Spacer(Modifier.width(8.dp))
        FilterChip(
            selected = filter == CombinedFilter.UNREAD,
            onClick = { onFilterChange(CombinedFilter.UNREAD) },
            label = { Text(stringResource(R.string.filter_unread)) },
        )
        Spacer(Modifier.width(8.dp))
        FilterChip(
            selected = filter == CombinedFilter.PINNED,
            onClick = { onFilterChange(CombinedFilter.PINNED) },
            label = { Text(stringResource(R.string.filter_pinned)) },
        )
    }
}

@Composable
private fun NewFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String, SmartRule?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var ruleKind by remember { mutableStateOf(0) } // 0 manual, 1 sender, 2 snippet
    var ruleText by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && (ruleKind == 0 || ruleText.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_new)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folder_name_hint)) },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = ruleKind == 0, onClick = { ruleKind = 0 })
                    Text(stringResource(R.string.folder_rule_none))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = ruleKind == 1, onClick = { ruleKind = 1 })
                    Text(stringResource(R.string.folder_rule_sender))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = ruleKind == 2, onClick = { ruleKind = 2 })
                    Text(stringResource(R.string.folder_rule_snippet))
                }
                if (ruleKind != 0) {
                    OutlinedTextField(
                        value = ruleText,
                        onValueChange = { ruleText = it },
                        label = { Text(stringResource(R.string.folder_rule_text_hint)) },
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val rule = when (ruleKind) {
                        1 -> SmartRule.SenderContains(ruleText.trim())
                        2 -> SmartRule.SnippetContains(ruleText.trim())
                        else -> null
                    }
                    onCreate(name.trim(), rule)
                },
            ) {
                Text(stringResource(R.string.folder_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun AddToFolderDialog(
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onPick: (Folder) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_add_to)) },
        text = {
            Column {
                folders.forEach { folder ->
                    TextButton(onClick = { onPick(folder) }) {
                        Text(folder.name)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun EditFolderDialog(
    folder: Folder,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(folder.name) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folder_name_hint)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onRename(name.trim()) },
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.folder_delete))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        },
    )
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
            // M3a Advisory badge: the thread's strongest stored verdict.
            val verdictLabelRes = categoryLabelRes(conversation.verdictCategory)
            if (verdictLabelRes != null) {
                Text(
                    text = stringResource(verdictLabelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (
                        conversation.verdictCategory ==
                        com.pakat.core.domain.model.MessageCategory.PHISHING ||
                        conversation.verdictCategory ==
                        com.pakat.core.domain.model.MessageCategory.SCAM
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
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

/** Today → time; this year → day/month; older → full date (§2 entry point; fa renders Jalali). */
private fun formatListTime(timestampMillis: Long): String =
    PakatDates.listTimestamp(timestampMillis)
