package com.pakat.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.Draft
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.SimInfo
import com.pakat.core.domain.model.TapbackFormat
import com.pakat.core.domain.model.TapbackVerb
import com.pakat.core.domain.model.ThreadMessage
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.DraftRepository
import com.pakat.core.domain.repository.MessageVerdictRepository
import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.ScheduledMessageRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.sim.SimChoice
import com.pakat.core.domain.sim.SimChoiceResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Issue #111 (from #109): one history page of a thread. */
internal const val HISTORY_PAGE = 300

/** One optimistic outgoing SMS bubble (V2-9b). */
internal data class PendingSend(val id: Long, val body: String)

/** The verdict-store key of a thread message: `"TRANSPORT:providerId"`. */
internal fun verdictKey(message: ThreadMessage): String =
    "${message.transport.uppercase()}:${message.id}"

/**
 * Immutable conversation UI state (issue #111). The composable
 * keeps the composer text, the attachment picker and dialog
 * visibility; everything loaded from — or written to — a
 * repository lives here.
 */
data class ConversationUiState(
    val conversation: Conversation? = null,
    val messages: List<ThreadMessage> = emptyList(),
    val historyWindow: Int = HISTORY_PAGE,
    val hasMoreHistory: Boolean = true,
    val loadingOlder: Boolean = false,
    val sims: List<SimInfo> = emptyList(),
    val simLabels: Map<Int, String?> = emptyMap(),
    val appDefaultSim: Int? = null,
    val simOverride: Int? = null,
    val verdicts: Map<String, MessageVerdict> = emptyMap(),
    val quarantinedKeys: Set<String> = emptySet(),
    val quarantinedAutoKeys: Set<String> = emptySet(),
    val reactions: Map<Long, String> = emptyMap(),
    val scheduledItems: List<ScheduledMessage> = emptyList(),
    val pending: List<PendingSend> = emptyList(),
    val sending: Boolean = false,
    val sendError: String? = null,
)

/** The §6.5 SIM resolution over the current state. */
fun ConversationUiState.simChoice(): SimChoice =
    simOverride?.let { SimChoice.Chosen(it, SimChoice.Source.CONVERSATION) }
        ?: SimChoiceResolver.resolve(
            conversationSim = conversation?.simSubscriptionId,
            appDefaultSim = appDefaultSim,
            deviceDefaultSmsSim = sims.firstOrNull { it.isDefaultSms }?.subscriptionId,
            activeSubscriptionIds = sims.map { it.subscriptionId },
        )

@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository,
    private val telephonyRepository: TelephonyRepository,
    private val draftRepository: DraftRepository,
    private val simPreferencesRepository: SimPreferencesRepository,
    private val reactionRepository: ReactionRepository,
    private val scheduledMessageRepository: ScheduledMessageRepository,
    private val verdictRepository: MessageVerdictRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    private var threadId: Long = -1L

    // Draft bookkeeping (§9): the persisted draft's identity and the
    // last-saved snapshot, so the autosave only writes real changes.
    private var draftLoaded = false
    private var draftId: Long? = null
    private var lastSavedBody = ""
    private var lastSavedAttachment: String? = null
    private var draftSaveJob: Job? = null

    /** Opens (or re-opens) a thread: conversation, messages, SIMs, read mark. */
    fun open(threadId: Long) {
        this.threadId = threadId
        draftLoaded = false
        draftId = null
        lastSavedBody = ""
        lastSavedAttachment = null
        _uiState.value = ConversationUiState()
        viewModelScope.launch {
            val conversation = conversationRepository.listConversations()
                .firstOrNull { it.threadId == threadId }
            _uiState.update { it.copy(conversation = conversation) }
            reloadInternal()
            val sims = telephonyRepository.activeSubscriptions()
            _uiState.update { current ->
                current.copy(
                    sims = sims,
                    appDefaultSim = simPreferencesRepository.appDefaultSim(),
                    simLabels = sims.associate {
                        it.subscriptionId to simPreferencesRepository.simLabel(it.subscriptionId)
                    },
                )
            }
            // Opening the conversation marks it read (the repository's
            // mark-read is address-based; first recipient key).
            conversation?.summary?.addresses?.firstOrNull()?.let {
                telephonyRepository.markConversationRead(it)
            }
        }
    }

    fun reload() {
        viewModelScope.launch { reloadInternal() }
    }

    private suspend fun reloadInternal() {
        val window = _uiState.value.historyWindow
        val messages = telephonyRepository.listThreadMessages(threadId, limit = window)
        val reactions = reactionRepository.reactionsFor(
            messages.filter { it.transport == "sms" }.map { it.id },
            transport = "sms",
        )
        val scheduled = scheduledMessageRepository.listForThread(threadId)
        val (verdicts, quarantined, quarantinedAuto) = verdictRepository.verdictsFor(
            messages.map { it.id to it.transport.uppercase() },
        )
        _uiState.update { current ->
            current.copy(
                messages = messages,
                reactions = reactions,
                scheduledItems = scheduled,
                verdicts = verdicts,
                quarantinedKeys = quarantined,
                quarantinedAutoKeys = quarantinedAuto,
            )
        }
    }

    /** Issue #109: grows the history window by one page and reloads. */
    fun loadOlder() {
        val state = _uiState.value
        if (state.loadingOlder || !state.hasMoreHistory) return
        if (state.messages.size < state.historyWindow) {
            _uiState.update { it.copy(hasMoreHistory = false) }
            return
        }
        _uiState.update { it.copy(loadingOlder = true) }
        viewModelScope.launch {
            val before = _uiState.value.messages.size
            _uiState.update { it.copy(historyWindow = it.historyWindow + HISTORY_PAGE) }
            reloadInternal()
            _uiState.update { current ->
                current.copy(
                    hasMoreHistory = current.hasMoreHistory &&
                        current.messages.size > before,
                    loadingOlder = false,
                )
            }
        }
    }

    // ---- Drafts (§9) ----

    /**
     * Loads the thread's draft into the bookkeeping and hands it to
     * the UI, which owns the composer text and the attachment
     * readability check (it needs the ContentResolver).
     */
    fun loadDraft(onLoaded: (Draft?) -> Unit) {
        viewModelScope.launch {
            val draft = draftRepository.draftForThread(threadId)
            if (draft != null) {
                draftId = draft.id
                lastSavedBody = draft.body
            }
            draftLoaded = true
            onLoaded(draft)
        }
    }

    /** Confirms a restored draft attachment resolved readably. */
    fun confirmDraftAttachment(stored: String) {
        lastSavedAttachment = stored
    }

    /** Debounced autosave (§9): text + chosen SIM + attachment ref. */
    fun onComposerChanged(text: String, attachmentUriString: String?) {
        if (!draftLoaded) return
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(600)
            if (text == lastSavedBody && attachmentUriString == lastSavedAttachment) {
                return@launch
            }
            if (text.isBlank() && attachmentUriString == null) {
                draftId?.let { draftRepository.deleteDraft(it) }
                draftId = null
                lastSavedBody = ""
                lastSavedAttachment = null
            } else {
                val saved = draftRepository.saveDraft(
                    Draft(
                        threadId = threadId,
                        recipients = _uiState.value.conversation
                            ?.summary?.addresses.orEmpty(),
                        body = text,
                        simSubscriptionId = _uiState.value.simOverride,
                        attachmentUris = listOfNotNull(attachmentUriString),
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
                if (saved) {
                    lastSavedBody = text
                    lastSavedAttachment = attachmentUriString
                    if (draftId == null) {
                        draftId = draftRepository.draftForThread(threadId)?.id
                    }
                }
            }
        }
    }

    /** Deletes the persisted draft after a successful send/schedule. */
    fun clearDraft() {
        draftSaveJob?.cancel()
        viewModelScope.launch {
            draftId?.let { draftRepository.deleteDraft(it) }
            draftId = null
            lastSavedBody = ""
            lastSavedAttachment = null
        }
    }

    // ---- SIM ----

    fun setSimOverride(subscriptionId: Int) {
        _uiState.update { it.copy(simOverride = subscriptionId) }
        viewModelScope.launch {
            simPreferencesRepository.setConversationSim(threadId, subscriptionId)
        }
    }

    // ---- Sending (execution stays in the UI: it needs a Context) ----

    fun beginSend() {
        _uiState.update { it.copy(sending = true, sendError = null) }
    }

    /** Adds the optimistic bubble and marks the send in flight. */
    fun addPending(body: String): PendingSend {
        val entry = PendingSend(id = System.nanoTime(), body = body)
        _uiState.update {
            it.copy(pending = it.pending + entry, sending = true, sendError = null)
        }
        return entry
    }

    fun onSmsSent(entry: PendingSend, destination: String, body: String, subId: Int) {
        _uiState.update { current ->
            current.copy(
                pending = current.pending.filterNot { it.id == entry.id },
                sending = false,
            )
        }
        viewModelScope.launch {
            telephonyRepository.insertSentSms(destination, body, subId)
            clearDraft()
            reloadInternal()
        }
    }

    fun onSmsFailed(
        entry: PendingSend,
        reason: String,
        currentText: String,
        restoreText: (String) -> Unit,
    ) {
        _uiState.update { current ->
            current.copy(
                pending = current.pending.filterNot { it.id == entry.id },
                sending = false,
                sendError = reason,
            )
        }
        if (currentText.isBlank()) restoreText(entry.body)
    }

    /** MMS handed off: clear the draft, let the Provider row land, reload. */
    fun onMmsHandedOff() {
        clearDraft()
        viewModelScope.launch {
            delay(1500)
            reloadInternal()
            _uiState.update { it.copy(sending = false) }
        }
    }

    fun onMmsFailed(reason: String) {
        _uiState.update { it.copy(sending = false, sendError = reason) }
    }

    // ---- Reactions (§7.3) ----

    /**
     * Sets the local reaction; when the Tapback-SMS conditions hold
     * (known verb, 1:1 destination, SIM resolved, setting on), the
     * formatted tapback text is handed to [tapbackSender], which owns
     * the platform send (it needs a Context).
     */
    fun applyReaction(
        message: ThreadMessage,
        emoji: String?,
        destination: String?,
        subId: Int?,
        tapbackSender: (destination: String, text: String, subId: Int) -> Unit,
    ) {
        viewModelScope.launch {
            reactionRepository.setReaction(message.id, "sms", emoji)
            _uiState.update { current ->
                current.copy(
                    reactions = if (emoji == null) {
                        current.reactions - message.id
                    } else {
                        current.reactions + (message.id to emoji)
                    },
                )
            }
            val verb = emoji?.let { TapbackVerb.forEmoji(it) } ?: return@launch
            if (destination == null || subId == null) return@launch
            if (!reactionRepository.tapbackSmsEnabled()) return@launch
            tapbackSender(destination, TapbackFormat.format(verb, message.body), subId)
        }
    }

    fun onTapbackSent(destination: String, text: String, subId: Int) {
        viewModelScope.launch {
            telephonyRepository.insertSentSms(destination, text, subId)
            reloadInternal()
        }
    }

    // ---- Advisory feedback (M3a) ----

    fun setQuarantined(message: ThreadMessage, quarantined: Boolean) {
        viewModelScope.launch {
            verdictRepository.setQuarantined(
                message.id,
                message.transport.uppercase(),
                quarantined,
                threadId = threadId,
            )
            reloadInternal()
        }
    }

    fun recordNotSpam(message: ThreadMessage) {
        viewModelScope.launch {
            verdictRepository.recordNotSpam(message.id, message.transport.uppercase())
            reloadInternal()
        }
    }

    // ---- Scheduled messages ----

    fun cancelScheduled(item: ScheduledMessage) {
        viewModelScope.launch {
            scheduledMessageRepository.cancel(item.id)
            reloadInternal()
        }
    }

    fun scheduleMessage(draft: ScheduledMessage, onResult: (Long) -> Unit) {
        viewModelScope.launch {
            onResult(scheduledMessageRepository.schedule(draft))
        }
    }
}
