package com.pakat.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pakat.core.domain.model.AddressMatch
import com.pakat.core.domain.model.CombinedFilter
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.ConversationCategory
import com.pakat.core.domain.model.Folder
import com.pakat.core.domain.model.InboxMode
import com.pakat.core.domain.model.SmartRule
import com.pakat.core.domain.model.TrashOutcome
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.FolderRepository
import com.pakat.core.domain.repository.InboxPreferencesRepository
import com.pakat.core.domain.repository.TrashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Issue #111 (from #108): Inbox page size — one window per load. */
internal const val INBOX_PAGE = 60

/**
 * Immutable Inbox UI state (issue #111). The screen renders this and
 * forwards events to [InboxViewModel]; repository orchestration,
 * selection and bulk operations live in the ViewModel, not in the
 * composable.
 */
data class InboxUiState(
    val conversations: List<Conversation> = emptyList(),
    val loaded: Boolean = false,
    val showArchived: Boolean = false,
    val selection: Set<Long> = emptySet(),
    val mode: InboxMode = InboxMode.CLASSIC,
    val folders: List<Folder> = emptyList(),
    val memberships: Map<Long, Set<Long>> = emptyMap(),
    val quarantineCount: Int = 0,
    val activeFolder: Folder? = null,
    val combinedFilter: CombinedFilter = CombinedFilter.ALL,
    val categoryFilter: ConversationCategory? = null,
    val retentionDays: Int = 30,
    val inboxWindow: Int = INBOX_PAGE,
    val hasMore: Boolean = true,
    val loadingMore: Boolean = false,
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository,
    private val organisationRepository: ConversationOrganisationRepository,
    private val folderRepository: FolderRepository,
    private val inboxPreferencesRepository: InboxPreferencesRepository,
    private val trashRepository: TrashRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch { reloadInternal() }
    }

    private suspend fun reloadInternal() {
        val window = _uiState.value.inboxWindow
        val loadedConversations = conversationRepository.listConversations(window)
        val folders = folderRepository.listFolders()
        val quarantineCount = conversationRepository.quarantinedMessageCount()
        val retentionDays = trashRepository.retentionDays()
        val memberships = folders.filter { it.smartRule == null }
            .associate { it.id to folderRepository.folderThreadIds(it.id) }
        val mode = inboxPreferencesRepository.inboxMode()
        _uiState.update { current ->
            current.copy(
                conversations = loadedConversations,
                hasMore = loadedConversations.size >= window,
                folders = folders,
                quarantineCount = quarantineCount,
                retentionDays = retentionDays,
                memberships = memberships,
                mode = mode,
                // A folder deleted elsewhere must not strand the view.
                activeFolder = current.activeFolder?.let { active ->
                    folders.firstOrNull { it.id == active.id }
                },
                loaded = true,
            )
        }
    }

    /** Issue #108: grows the conversation window by one page. */
    fun loadMore() {
        val state = _uiState.value
        if (state.loadingMore || !state.hasMore) return
        _uiState.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            val before = _uiState.value.conversations.size
            _uiState.update { it.copy(inboxWindow = it.inboxWindow + INBOX_PAGE) }
            reloadInternal()
            _uiState.update { current ->
                current.copy(
                    hasMore = current.hasMore && current.conversations.size > before,
                    loadingMore = false,
                )
            }
        }
    }

    fun setMode(mode: InboxMode) {
        _uiState.update { it.copy(mode = mode) }
        viewModelScope.launch { inboxPreferencesRepository.setInboxMode(mode) }
    }

    /** Entering or leaving the Archive view clears the selection. */
    fun setShowArchived(show: Boolean) {
        _uiState.update { it.copy(showArchived = show, selection = emptySet()) }
    }

    fun openFolder(folder: Folder?) {
        _uiState.update { it.copy(activeFolder = folder) }
    }

    fun setCombinedFilter(filter: CombinedFilter) {
        _uiState.update { it.copy(combinedFilter = filter) }
    }

    fun setCategoryFilter(category: ConversationCategory?) {
        _uiState.update { it.copy(categoryFilter = category) }
    }

    fun updateSelection(selection: Set<Long>) {
        _uiState.update { it.copy(selection = selection) }
    }

    private fun applyBulk(write: suspend (Long) -> Boolean) {
        val targets = _uiState.value.selection.toList()
        _uiState.update { it.copy(selection = emptySet()) }
        viewModelScope.launch {
            targets.forEach { write(it) }
            reloadInternal()
        }
    }

    fun bulkSetPinned(pinned: Boolean) =
        applyBulk { organisationRepository.setPinned(it, pinned) }

    fun bulkSetMuted(muted: Boolean) =
        applyBulk { organisationRepository.setMuted(it, muted) }

    fun bulkSetArchived(archived: Boolean) =
        applyBulk { organisationRepository.setArchived(it, archived) }

    fun bulkRemoveFromFolder(folderId: Long) =
        applyBulk { folderRepository.setMembership(folderId, it, false) }

    fun bulkAddToFolder(folderId: Long) =
        applyBulk { folderRepository.setMembership(folderId, it, true) }

    /** Moves the selection to Trash; reports the first failure, if any. */
    fun trashSelection(onDone: (TrashOutcome?) -> Unit) {
        val targets = _uiState.value.selection.toList()
        _uiState.update { it.copy(selection = emptySet()) }
        viewModelScope.launch {
            var firstError: TrashOutcome? = null
            targets.forEach { id ->
                val outcome = trashRepository.trashConversation(id)
                if (outcome != TrashOutcome.Success && firstError == null) {
                    firstError = outcome
                }
            }
            reloadInternal()
            onDone(firstError)
        }
    }

    fun createFolder(name: String, rule: SmartRule?) {
        viewModelScope.launch {
            folderRepository.createFolder(name, rule)
            reloadInternal()
        }
    }

    fun renameFolder(folderId: Long, name: String) {
        viewModelScope.launch {
            folderRepository.renameFolder(folderId, name)
            reloadInternal()
        }
    }

    fun deleteFolder(folderId: Long) {
        _uiState.update { current ->
            if (current.activeFolder?.id == folderId) {
                current.copy(activeFolder = null)
            } else {
                current
            }
        }
        viewModelScope.launch {
            folderRepository.deleteFolder(folderId)
            reloadInternal()
        }
    }

    /**
     * Compose-sheet follow-up: reload, then resolve the thread the
     * recipient's address belongs to (null when none exists yet).
     */
    fun onComposeSent(recipient: String, onResolved: (Long?) -> Unit) {
        viewModelScope.launch {
            reloadInternal()
            val match = runCatching { conversationRepository.listConversations() }
                .getOrDefault(emptyList())
                .firstOrNull { conversation ->
                    conversation.summary.addresses.any { address ->
                        AddressMatch.matches(address, recipient)
                    }
                }
            onResolved(match?.summary?.threadId)
        }
    }
}
