package com.pakat.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCategoryChip
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatProgressRing
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPressScale
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.theme.categoryColors
import com.pakat.core.designsystem.theme.pakatCanvas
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
 * no conversation state. Reloads whenever the screen resumes and whenever the
 * Telephony Provider changes while it is visible (issue #110), and every
 * list renders from repository state, so what shows is what persisted.
 */
private const val INBOX_PAGE = 60

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
    simPreferencesRepository: com.pakat.core.domain.repository.SimPreferencesRepository,
    deviceContactsRepository: com.pakat.core.domain.repository.DeviceContactsRepository,
    onOpenThread: (Long) -> Unit,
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
    // Override §6.1 category chips: in the Categorized layout a chip
    // narrows the sections to one category; null shows them all.
    var categoryFilter by remember { mutableStateOf<ConversationCategory?>(null) }
    var showCompose by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showAddToFolder by remember { mutableStateOf(false) }
    var folderToEdit by remember { mutableStateOf<Folder?>(null) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var trashError by remember { mutableStateOf<TrashOutcome?>(null) }
    var retentionDays by remember { mutableStateOf(30) }
    // Issue #108: conversations load in pages; the window grows as
    // the user scrolls toward the end of either list layout.
    var inboxWindow by remember { mutableIntStateOf(INBOX_PAGE) }
    var inboxHasMore by remember { mutableStateOf(true) }
    var loadingMoreInbox by remember { mutableStateOf(false) }
    val mainListState = rememberLazyListState()
    val categorizedListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        val loadedConversations = conversationRepository.listConversations(inboxWindow)
        allConversations = loadedConversations
        inboxHasMore = loadedConversations.size >= inboxWindow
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

    /** Issue #108: grows the conversation window by one page. */
    fun loadMoreInbox() {
        if (loadingMoreInbox || !inboxHasMore) return
        loadingMoreInbox = true
        scope.launch {
            val before = allConversations.size
            inboxWindow += INBOX_PAGE
            reload()
            if (allConversations.size <= before) inboxHasMore = false
            loadingMoreInbox = false
        }
    }

    LaunchedEffect(mainListState) {
        snapshotFlow {
            val info = mainListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (total > 0 && lastVisible >= total - 5) loadMoreInbox()
        }
    }
    LaunchedEffect(categorizedListState) {
        snapshotFlow {
            val info = categorizedListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (total > 0 && lastVisible >= total - 5) loadMoreInbox()
        }
    }
    val lifecycleOwner = LocalContext.current as LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { reload() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Issue #110: a message arriving while the Inbox is on screen
    // must appear without leaving or backgrounding the app.
    ObserveTelephonyChanges { scope.launch { reload() } }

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
        modifier = Modifier.pakatCanvas(PakatGradientLevel.Header),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        floatingActionButton = {
            if (selection.isEmpty() && folder == null && !showArchived) {
                ComposeFab(onClick = { showCompose = true })
            }
        },
        topBar = {
            if (selection.isEmpty() && folder == null && !showArchived) {
                InboxHeader(
                    titleOverride = if (
                        mode == InboxMode.CATEGORIZED &&
                        categoryFilter != null
                    ) {
                        stringResource(categoryLabel(categoryFilter!!))
                    } else {
                        null
                    },
                    mode = mode,
                    onModeChange = { candidate ->
                        mode = candidate
                        scope.launch {
                            inboxPreferencesRepository.setInboxMode(candidate)
                        }
                    },
                    onOpenSearch = onOpenSearch,
                    onOpenArchive = {
                        showArchived = true
                        selection = emptySet()
                    },
                    onOpenTrash = onOpenTrash,
                )
            } else {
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
                    } else if (showArchived) {
                        // The plain inbox states use InboxHeader; this
                        // bar only remains for selection/folder/archive.
                        TextButton(
                            onClick = {
                                showArchived = false
                                selection = emptySet()
                            },
                        ) {
                            Text(stringResource(R.string.conv_title))
                        }
                    }
                },
            )
            }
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
                    val grouped = ConversationCategory.entries
                        .filter { categoryFilter == null || it == categoryFilter }
                        .map { category ->
                            category to displayed.filter {
                                ConversationCategorizer.categorize(it, hasQuarantinedMessages = it.hasQuarantinedMessages) == category
                            }
                        }.filter { it.second.isNotEmpty() }
                    Column(modifier = Modifier.fillMaxSize()) {
                    CategoryChipsRow(
                        selected = categoryFilter,
                        onSelect = { categoryFilter = it },
                        quarantineCount = quarantineCount,
                    )
                    LazyColumn(state = categorizedListState, modifier = Modifier.fillMaxSize()) {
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
                    LazyColumn(state = mainListState, modifier = Modifier.fillMaxSize()) {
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
                        if (loadingMoreInbox) {
                            item(key = "inbox-loading-more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PakatProgressRing()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCompose) {
        ComposeMessageSheet(
            telephonyRepository = telephonyRepository,
            simPreferencesRepository = simPreferencesRepository,
            deviceContactsRepository = deviceContactsRepository,
            onDismiss = { showCompose = false },
            onSent = { recipient ->
                showCompose = false
                scope.launch {
                    reload()
                    val match = runCatching {
                        conversationRepository.listConversations()
                    }.getOrDefault(emptyList()).firstOrNull { conversation ->
                        conversation.summary.addresses.any { address ->
                            com.pakat.core.domain.model.AddressMatch
                                .matches(address, recipient)
                        }
                    }
                    if (match != null) onOpenThread(match.summary.threadId)
                }
            },
        )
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

/**
 * Override §6.1 header: large "Messages" title, Search and a More
 * menu (layout modes, archive, trash). Settings and Contacts live
 * in the bottom navigation now.
 */
@Composable
private fun InboxHeader(
    mode: InboxMode,
    onModeChange: (InboxMode) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    titleOverride: String? = null,
) {
    var showMenu by remember { mutableStateOf(false) }
    // §5.5 large-title header: Title.Large, switching to the
    // active category's name while a chip filter is on. (The
    // §3.10 scroll-collapse compact bar is not wired here — the
    // header sits above three different list branches; recorded
    // as a named deviation of this step.)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.pakat.core.designsystem.components.PakatLargeTitle(
            title = titleOverride ?: stringResource(R.string.conv_title),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onOpenSearch) {
            Icon(
                Icons.Filled.Search,
                contentDescription = stringResource(R.string.search_title),
            )
        }
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.common_more),
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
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
                            showMenu = false
                            onModeChange(candidate)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.archive_title)) },
                    onClick = {
                        showMenu = false
                        onOpenArchive()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.trash_title)) },
                    onClick = {
                        showMenu = false
                        onOpenTrash()
                    },
                )
            }
        }
    }
}

/** V2 §2.2 token triplet for a conversation-list category. */
@Composable
private fun categoryTokens(
    category: ConversationCategory,
): com.pakat.core.designsystem.theme.PakatCategory =
    when (category) {
        ConversationCategory.PERSONAL -> MaterialTheme.categoryColors.personal
        ConversationCategory.BANKING_OTP, ConversationCategory.SERVICE ->
            MaterialTheme.categoryColors.transactions
        ConversationCategory.PROMOTIONS -> MaterialTheme.categoryColors.promotions
        ConversationCategory.SPAM_QUARANTINE -> MaterialTheme.categoryColors.junk
    }

/** V2 §2.2 token triplet for a stored message verdict category. */
@Composable
private fun verdictTokens(
    category: com.pakat.core.domain.model.MessageCategory?,
): com.pakat.core.designsystem.theme.PakatCategory = when (category) {
    com.pakat.core.domain.model.MessageCategory.PERSONAL -> MaterialTheme.categoryColors.personal
    com.pakat.core.domain.model.MessageCategory.BANKING_OTP,
    com.pakat.core.domain.model.MessageCategory.SERVICE,
    -> MaterialTheme.categoryColors.transactions
    com.pakat.core.domain.model.MessageCategory.PROMOTION ->
        MaterialTheme.categoryColors.promotions
    com.pakat.core.domain.model.MessageCategory.SCAM,
    com.pakat.core.domain.model.MessageCategory.PHISHING,
    -> MaterialTheme.categoryColors.junk
    else -> MaterialTheme.categoryColors.unknown
}

/**
 * Override §6.1 category chips over the Categorized layout: All
 * plus one chip per category, each carrying its §3.2 color as a
 * dot/tint — the label text always stays visible.
 */
@Composable
private fun CategoryChipsRow(
    selected: ConversationCategory?,
    onSelect: (ConversationCategory?) -> Unit,
    quarantineCount: Int = 0,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PakatCategoryChip(
            label = stringResource(R.string.filter_all),
            color = MaterialTheme.colorScheme.primary,
            selected = selected == null,
            onClick = { onSelect(null) },
        )
        ConversationCategory.entries.forEach { category ->
            Spacer(Modifier.width(8.dp))
            Box {
                PakatCategoryChip(
                    label = stringResource(categoryLabel(category)),
                    color = categoryTokens(category).fill,
                    selected = selected == category,
                    onClick = { onSelect(category) },
                    containerColor = categoryTokens(category).tint,
                    textColor = categoryTokens(category).text,
                )
                // §5.5: the Quarantine chip carries the pending
                // count badge (baseline folds Junk into the same
                // SPAM_QUARANTINE list, so one badge serves both).
                if (category == ConversationCategory.SPAM_QUARANTINE &&
                    quarantineCount > 0
                ) {
                    com.pakat.core.designsystem.components.PakatCountBadge(
                        count = quarantineCount,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun QuarantineEntryRow(count: Int, onClick: () -> Unit) {
    val junk = MaterialTheme.categoryColors.junk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(junk.tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Shield,
                contentDescription = null,
                tint = junk.fill,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.quarantine_entry),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.quarantine_count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PakatCategoryChip(
            label = stringResource(R.string.filter_all),
            color = MaterialTheme.colorScheme.primary,
            selected = filter == CombinedFilter.ALL,
            onClick = { onFilterChange(CombinedFilter.ALL) },
        )
        Spacer(Modifier.width(8.dp))
        PakatCategoryChip(
            label = stringResource(R.string.filter_unread),
            color = MaterialTheme.colorScheme.primary,
            selected = filter == CombinedFilter.UNREAD,
            onClick = { onFilterChange(CombinedFilter.UNREAD) },
        )
        Spacer(Modifier.width(8.dp))
        PakatCategoryChip(
            label = stringResource(R.string.filter_pinned),
            color = MaterialTheme.colorScheme.primary,
            selected = filter == CombinedFilter.PINNED,
            onClick = { onFilterChange(CombinedFilter.PINNED) },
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
    val rowCategory = ConversationCategorizer.categorize(
        conversation,
        hasQuarantinedMessages = conversation.hasQuarantinedMessages,
    )
    val avatarTokens = categoryTokens(rowCategory)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Avatar: soft category-tinted circle with the title's
        // initial (§6.1 — category color stays a small indicator).
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(avatarTokens.tint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = conversation.displayTitle.trim().firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = avatarTokens.text,
            )
        }
        Spacer(Modifier.width(12.dp))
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
            // M3a Advisory badge: the thread's strongest stored
            // verdict, as a small tinted chip in its category color.
            val verdictLabelRes = categoryLabelRes(conversation.verdictCategory)
            if (verdictLabelRes != null) {
                val chipTokens = verdictTokens(conversation.verdictCategory)
                Row(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .clip(CircleShape)
                        .background(chipTokens.tint)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(chipTokens.fill),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(verdictLabelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = chipTokens.text,
                    )
                }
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

/**
 * The compose FAB (UI Override v2 §5.5): 56dp, squircle radius 18,
 * brand primary, pencil glyph, e2 elevation; §3.1 press scale.
 */
@Composable
private fun ComposeFab(onClick: () -> Unit) {
    val tokens = MaterialTheme.pakatTokens
    val interaction = remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .shadow(
                com.pakat.core.designsystem.theme.PakatElevation.e2,
                com.pakat.core.designsystem.theme.squircle(18.dp),
            )
            .background(
                tokens.brandPrimary,
                com.pakat.core.designsystem.theme.squircle(18.dp),
            )
            .pakatPressScale(interaction, 0.94f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = stringResource(R.string.compose_title),
            tint = tokens.brandOnPrimary,
            modifier = Modifier.size(24.dp),
        )
    }
}
