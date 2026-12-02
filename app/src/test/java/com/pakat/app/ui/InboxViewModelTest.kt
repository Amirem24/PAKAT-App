package com.pakat.app.ui

import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.ConversationSummary
import com.pakat.core.domain.model.Folder
import com.pakat.core.domain.model.InboxMode
import com.pakat.core.domain.model.SmartRule
import com.pakat.core.domain.model.TrashEntry
import com.pakat.core.domain.model.TrashOutcome
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.FolderRepository
import com.pakat.core.domain.repository.InboxPreferencesRepository
import com.pakat.core.domain.repository.TrashRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Issue #111: the Inbox ViewModel owns loading, paging, selection
 * and bulk operations — tested here against fake repositories,
 * without any composable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {

    private fun conversation(id: Long) = Conversation(
        summary = ConversationSummary(
            threadId = id,
            addresses = listOf("+989120000$id"),
            snippet = "snippet $id",
            timestampMillis = id,
            messageCount = 1,
            hasUnread = false,
        ),
    )

    private class FakeConversations(private val all: List<Conversation>) :
        ConversationRepository {
        override suspend fun listConversations(): List<Conversation> = all
        override suspend fun listConversations(limit: Int): List<Conversation> =
            all.take(limit)
        override suspend fun isMutedForAddress(address: String): Boolean = false
        override suspend fun quarantinedMessageCount(): Int = 3
    }

    private class FakeOrganisation : ConversationOrganisationRepository {
        val pinned = mutableListOf<Pair<Long, Boolean>>()
        override suspend fun setPinned(threadId: Long, pinned: Boolean): Boolean {
            this.pinned += threadId to pinned
            return true
        }
        override suspend fun setArchived(threadId: Long, archived: Boolean) = true
        override suspend fun setMuted(threadId: Long, muted: Boolean) = true
    }

    private class FakeFolders : FolderRepository {
        override suspend fun listFolders(): List<Folder> = listOf(Folder(1, "Work"))
        override suspend fun createFolder(name: String, smartRule: SmartRule?): Long? = 2
        override suspend fun renameFolder(folderId: Long, name: String) = true
        override suspend fun deleteFolder(folderId: Long) = true
        override suspend fun setMembership(folderId: Long, threadId: Long, member: Boolean) = true
        override suspend fun folderThreadIds(folderId: Long): Set<Long> = emptySet()
        override suspend fun threadFolderIds(threadId: Long): Set<Long> = emptySet()
    }

    private class FakeInboxPrefs : InboxPreferencesRepository {
        var stored: InboxMode = InboxMode.CLASSIC
        override suspend fun inboxMode(): InboxMode = stored
        override suspend fun setInboxMode(mode: InboxMode): Boolean {
            stored = mode
            return true
        }
    }

    private class FakeTrash(var outcome: TrashOutcome = TrashOutcome.Success) :
        TrashRepository {
        val trashed = mutableListOf<Long>()
        override suspend fun trashConversation(threadId: Long): TrashOutcome {
            trashed += threadId
            return outcome
        }
        override suspend fun listTrash(): List<TrashEntry> = emptyList()
        override suspend fun restore(snapshotId: Long): TrashOutcome = TrashOutcome.Success
        override suspend fun deleteForever(snapshotId: Long) = true
        override suspend fun purgeExpired(nowMillis: Long) = 0
        override suspend fun retentionDays(): Int = 30
        override suspend fun setRetentionDays(days: Int) = true
    }

    private lateinit var organisation: FakeOrganisation
    private lateinit var prefs: FakeInboxPrefs
    private lateinit var trash: FakeTrash

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        organisation = FakeOrganisation()
        prefs = FakeInboxPrefs()
        trash = FakeTrash()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(total: Int = 3) = InboxViewModel(
        FakeConversations((1..total).map { conversation(it.toLong()) }),
        organisation,
        FakeFolders(),
        prefs,
        trash,
    )

    @Test
    fun `init loads conversations folders mode and quarantine count`() {
        val state = viewModel().uiState.value
        assertTrue(state.loaded)
        assertEquals(3, state.conversations.size)
        assertEquals(listOf("Work"), state.folders.map { it.name })
        assertEquals(3, state.quarantineCount)
        assertEquals(InboxMode.CLASSIC, state.mode)
    }

    @Test
    fun `loadMore grows the window until the list is exhausted`() {
        val vm = viewModel(total = 130)
        assertEquals(INBOX_PAGE, vm.uiState.value.conversations.size)
        assertTrue(vm.uiState.value.hasMore)
        vm.loadMore()
        assertEquals(2 * INBOX_PAGE, vm.uiState.value.conversations.size)
        assertTrue(vm.uiState.value.hasMore)
        vm.loadMore()
        assertEquals(130, vm.uiState.value.conversations.size)
        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `setMode updates state and persists the preference`() {
        val vm = viewModel()
        vm.setMode(InboxMode.CATEGORIZED)
        assertEquals(InboxMode.CATEGORIZED, vm.uiState.value.mode)
        assertEquals(InboxMode.CATEGORIZED, prefs.stored)
    }

    @Test
    fun `bulk pin applies to the selection then clears it`() {
        val vm = viewModel()
        vm.updateSelection(setOf(1L, 2L))
        vm.bulkSetPinned(true)
        assertEquals(listOf(1L to true, 2L to true), organisation.pinned)
        assertTrue(vm.uiState.value.selection.isEmpty())
    }

    @Test
    fun `trash selection reports the first failure outcome`() {
        trash.outcome = TrashOutcome.ContainsMms
        val vm = viewModel()
        vm.updateSelection(setOf(1L))
        var reported: TrashOutcome? = null
        var called = false
        vm.trashSelection { outcome ->
            reported = outcome
            called = true
        }
        assertTrue(called)
        assertEquals(TrashOutcome.ContainsMms, reported)
        assertEquals(listOf(1L), trash.trashed)
        assertTrue(vm.uiState.value.selection.isEmpty())
    }
}
