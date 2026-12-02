package com.pakat.app.ui

import com.pakat.core.domain.model.AnalysisCandidate
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.ConversationSummary
import com.pakat.core.domain.model.Draft
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.IndexableMessage
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.domain.model.InsertResult
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.ProviderMessage
import com.pakat.core.domain.model.ProviderStats
import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.SimInfo
import com.pakat.core.domain.model.SnapshotMessage
import com.pakat.core.domain.model.ThreadMessage
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.DraftRepository
import com.pakat.core.domain.repository.MessageVerdictRepository
import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.ScheduledMessageRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.sim.SimChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Issue #111: the Conversation ViewModel owns thread loading,
 * history paging, SIM state, verdict actions, reactions, pending
 * sends and the draft bookkeeping — tested against fakes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConversationViewModelTest {

    private val testScope = TestScope()

    private fun message(id: Long, outgoing: Boolean = false) = ThreadMessage(
        id = id,
        transport = "sms",
        address = "+989121234567",
        body = "body $id",
        timestampMillis = id * 1000,
        outgoing = outgoing,
        subscriptionId = null,
    )

    private class FakeTelephony(private val all: List<ThreadMessage>) : TelephonyRepository {
        val insertedSent = mutableListOf<Triple<String, String, Int?>>()
        val markedRead = mutableListOf<String>()
        override suspend fun insertReceivedSms(sms: IncomingSms) = InsertOutcome.INSERTED
        override suspend fun insertReceivedSmsDetailed(sms: IncomingSms) =
            InsertResult(InsertOutcome.INSERTED, 1L)
        override suspend fun providerStats() =
            ProviderStats(true, 0, 0, null)
        override suspend fun listRecentMessages(limit: Int): List<ProviderMessage> = emptyList()
        override suspend fun listSmsForSearchIndex(limit: Int): List<IndexableMessage> = emptyList()
        override suspend fun listMessagesForAnalysis(limit: Int): List<AnalysisCandidate> = emptyList()
        override suspend fun messageForFeedback(providerId: Long): AnalysisCandidate? = null
        override suspend fun markConversationRead(sender: String): Int {
            markedRead += sender
            return 1
        }
        override suspend fun activeSubscriptions(): List<SimInfo> = listOf(
            SimInfo(7, 0, "SIM 1", "Irancell", isDefaultSms = true),
        )
        override suspend fun listConversations(): List<ConversationSummary> = emptyList()
        override suspend fun listConversations(limit: Int): List<ConversationSummary> = emptyList()
        override suspend fun conversationSummary(threadId: Long): ConversationSummary? = null
        override suspend fun listThreadMessages(threadId: Long, limit: Int) =
            all.take(limit)
        override suspend fun insertSentSms(address: String, body: String, subscriptionId: Int?): Boolean {
            insertedSent += Triple(address, body, subscriptionId)
            return true
        }
        override suspend fun listThreadForSnapshot(threadId: Long): List<SnapshotMessage> = emptyList()
        override suspend fun deleteThread(threadId: Long) = true
        override suspend fun insertRestoredSms(message: SnapshotMessage) = true
        override suspend fun messageExists(address: String, body: String, timestampMillis: Long) = false
    }

    private class FakeConversations : ConversationRepository {
        override suspend fun listConversations(): List<Conversation> = listOf(
            Conversation(
                summary = ConversationSummary(42, listOf("+989121234567"), "s", 1, 1, true),
            ),
        )
        override suspend fun listConversations(limit: Int) = listConversations()
        override suspend fun isMutedForAddress(address: String) = false
        override suspend fun quarantinedMessageCount() = 0
    }

    private class FakeDrafts(var stored: Draft? = null) : DraftRepository {
        val saved = mutableListOf<Draft>()
        val deleted = mutableListOf<Long>()
        override suspend fun draftForThread(threadId: Long): Draft? = stored
        override suspend fun drafts(): List<Draft> = listOfNotNull(stored)
        override suspend fun saveDraft(draft: Draft): Boolean {
            saved += draft
            stored = draft.copy(id = 5)
            return true
        }
        override suspend fun deleteDraft(id: Long): Boolean {
            deleted += id
            return true
        }
    }

    private class FakeSimPrefs : SimPreferencesRepository {
        val conversationSims = mutableMapOf<Long, Int?>()
        override suspend fun conversationSim(threadId: Long): Int? = conversationSims[threadId]
        override suspend fun setConversationSim(threadId: Long, subscriptionId: Int?): Boolean {
            conversationSims[threadId] = subscriptionId
            return true
        }
        override suspend fun appDefaultSim(): Int? = null
        override suspend fun setAppDefaultSim(subscriptionId: Int?) = true
        override suspend fun simLabel(subscriptionId: Int): String? = null
        override suspend fun setSimLabel(subscriptionId: Int, label: String?) = true
    }

    private class FakeReactions : ReactionRepository {
        var tapbackEnabled = false
        val set = mutableListOf<Triple<Long, String, String?>>()
        override suspend fun reaction(providerId: Long, transport: String): String? = null
        override suspend fun reactionsFor(ids: List<Long>, transport: String): Map<Long, String> = emptyMap()
        override suspend fun setReaction(providerId: Long, transport: String, emoji: String?): Boolean {
            set += Triple(providerId, transport, emoji)
            return true
        }
        override suspend fun tapbackSmsEnabled(): Boolean = tapbackEnabled
        override suspend fun setTapbackSmsEnabled(enabled: Boolean) = true
    }

    private class FakeScheduled : ScheduledMessageRepository {
        val cancelled = mutableListOf<Long>()
        override suspend fun schedule(message: ScheduledMessage): Long = 9
        override suspend fun get(id: Long): ScheduledMessage? = null
        override suspend fun listForThread(threadId: Long): List<ScheduledMessage> = emptyList()
        override suspend fun listRequeueable(): List<ScheduledMessage> = emptyList()
        override suspend fun cancel(id: Long): Boolean {
            cancelled += id
            return true
        }
        override suspend fun delete(id: Long) = true
        override suspend fun updateState(id: Long, state: com.pakat.core.domain.model.ScheduledMessageState, failureReason: String?) = true
        override suspend fun updateSendAt(id: Long, sendAtMillis: Long, zoneId: String) = true
    }

    private class FakeVerdicts : MessageVerdictRepository {
        val quarantined = mutableListOf<Triple<Long, String, Boolean>>()
        val notSpam = mutableListOf<Pair<Long, String>>()
        override suspend fun verdictsFor(
            keys: List<Pair<Long, String>>,
        ): Triple<Map<String, MessageVerdict>, Set<String>, Set<String>> =
            Triple(emptyMap(), emptySet(), emptySet())
        override suspend fun setQuarantined(
            providerId: Long,
            transportType: String,
            quarantined: Boolean,
            threadId: Long?,
        ) {
            this.quarantined += Triple(providerId, transportType, quarantined)
        }
        override suspend fun recordNotSpam(providerId: Long, transportType: String) {
            notSpam += providerId to transportType
        }
    }

    private lateinit var telephony: FakeTelephony
    private lateinit var drafts: FakeDrafts
    private lateinit var verdicts: FakeVerdicts

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher(testScope.testScheduler))
        telephony = FakeTelephony((1..650).map { message(it.toLong()) })
        drafts = FakeDrafts()
        verdicts = FakeVerdicts()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = ConversationViewModel(
        FakeConversations(),
        telephony,
        drafts,
        FakeSimPrefs(),
        FakeReactions(),
        FakeScheduled(),
        verdicts,
    )

    @Test
    fun `open loads the first page, sims and marks the thread read`() {
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        val state = vm.uiState.value
        assertEquals(42L, state.conversation?.threadId)
        assertEquals(HISTORY_PAGE, state.messages.size)
        assertEquals(listOf(7), state.sims.map { it.subscriptionId })
        assertEquals(SimChoice.Chosen(7, SimChoice.Source.DEVICE_DEFAULT), state.simChoice())
        assertEquals(listOf("+989121234567"), telephony.markedRead)
    }

    @Test
    fun `loadOlder grows the window and stops at the thread start`() {
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        vm.loadOlder()
        testScope.runCurrent()
        assertEquals(600, vm.uiState.value.messages.size)
        assertTrue(vm.uiState.value.hasMoreHistory)
        vm.loadOlder()
        testScope.runCurrent()
        assertEquals(650, vm.uiState.value.messages.size)
        // The window (900) now exceeds the thread size; the next
        // loadOlder ends paging without growing further — the same
        // semantics the screen had before the extraction.
        vm.loadOlder()
        testScope.runCurrent()
        assertEquals(650, vm.uiState.value.messages.size)
        assertFalse(vm.uiState.value.hasMoreHistory)
    }

    @Test
    fun `pending send resolves into an inserted sent row and clears the draft`() {
        drafts.stored = Draft(id = 5, threadId = 42, body = "hi")
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        vm.loadDraft { }
        testScope.runCurrent()
        val entry = vm.addPending("hello")
        assertEquals(1, vm.uiState.value.pending.size)
        assertTrue(vm.uiState.value.sending)
        vm.onSmsSent(entry, "+989121234567", "hello", 7)
        testScope.runCurrent()
        assertTrue(vm.uiState.value.pending.isEmpty())
        assertFalse(vm.uiState.value.sending)
        assertEquals(
            listOf(Triple("+989121234567", "hello", 7)),
            telephony.insertedSent,
        )
        assertEquals(listOf(5L), drafts.deleted)
    }

    @Test
    fun `failed send removes the bubble and restores the text when blank`() {
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        val entry = vm.addPending("retry me")
        var restored: String? = null
        vm.onSmsFailed(entry, "no service", currentText = "") { restored = it }
        assertTrue(vm.uiState.value.pending.isEmpty())
        assertEquals("no service", vm.uiState.value.sendError)
        assertEquals("retry me", restored)
    }

    @Test
    fun `quarantine and not-spam reach the verdict store`() {
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        val target = message(3)
        vm.setQuarantined(target, true)
        testScope.runCurrent()
        vm.recordNotSpam(target)
        testScope.runCurrent()
        assertEquals(listOf(Triple(3L, "SMS", true)), verdicts.quarantined)
        assertEquals(listOf(3L to "SMS"), verdicts.notSpam)
    }

    @Test
    fun `composer changes autosave the draft after the debounce`() {
        val vm = viewModel()
        vm.open(42)
        testScope.runCurrent()
        vm.loadDraft { }
        testScope.runCurrent()
        vm.onComposerChanged("draft text", null)
        testScope.advanceTimeBy(700)
        testScope.runCurrent()
        assertEquals(1, drafts.saved.size)
        assertEquals("draft text", drafts.saved.single().body)
        // An unchanged composer does not save again.
        vm.onComposerChanged("draft text", null)
        testScope.advanceTimeBy(700)
        testScope.runCurrent()
        assertEquals(1, drafts.saved.size)
    }
}
