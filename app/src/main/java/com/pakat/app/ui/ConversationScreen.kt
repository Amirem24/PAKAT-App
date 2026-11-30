package com.pakat.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.Draft
import com.pakat.core.domain.model.SimInfo
import com.pakat.core.domain.model.TapbackFormat
import com.pakat.core.domain.model.TapbackVerb
import com.pakat.core.domain.model.ThreadMessage
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.DraftRepository
import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.sim.SimChoice
import com.pakat.core.domain.sim.SimChoiceResolver
import com.pakat.core.domain.sim.SimDisplayName
import com.pakat.core.telephony.sms.SmsSender
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One conversation (§7.1) with the composer (§9 drafts, §6.5 SIM choice):
 *
 * - The draft auto-saves (debounced) to the encrypted DB and is restored
 *   on entry — it survives process death, unlike the M0 diagnostics card.
 * - The send SIM comes from [SimChoiceResolver]; a stored-but-removed
 *   SIM blocks sending behind an explicit pick — never a silent switch.
 * - A sent SMS is written to the Provider's sent box by the app (the
 *   platform does not do it for the default SMS app).
 * - Group threads are read-only here; group sending lands with the MMS
 *   step (M2b step 5).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    threadId: Long,
    conversationRepository: ConversationRepository,
    telephonyRepository: TelephonyRepository,
    draftRepository: DraftRepository,
    simPreferencesRepository: SimPreferencesRepository,
    reactionRepository: ReactionRepository,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var conversation by remember { mutableStateOf<Conversation?>(null) }
    var messages by remember { mutableStateOf<List<ThreadMessage>>(emptyList()) }
    var sims by remember { mutableStateOf<List<SimInfo>>(emptyList()) }
    var simLabels by remember { mutableStateOf<Map<Int, String?>>(emptyMap()) }
    var appDefaultSim by remember { mutableStateOf<Int?>(null) }

    var text by remember { mutableStateOf("") }
    var draftLoaded by remember { mutableStateOf(false) }
    var draftId by remember { mutableStateOf<Long?>(null) }
    var lastSavedBody by remember { mutableStateOf("") }

    var simOverride by remember { mutableStateOf<Int?>(null) }
    var simMenuOpen by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    var reactions by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var reactionTarget by remember { mutableStateOf<ThreadMessage?>(null) }

    suspend fun reloadMessages() {
        messages = telephonyRepository.listThreadMessages(threadId, limit = 300)
        reactions = reactionRepository.reactionsFor(
            messages.filter { it.transport == "sms" }.map { it.id },
            transport = "sms",
        )
    }

    /**
     * Sets (or clears) the local reaction on [message] (§7.3). The
     * reaction is local-only unless the Tapback-SMS setting is on, the
     * emoji is one of the six known verbs, the thread is 1:1 and a SIM
     * is resolved — only then is the Tapback text also sent as an SMS.
     */
    fun applyReaction(
        message: ThreadMessage,
        emoji: String?,
        destination: String?,
        subId: Int?,
    ) {
        scope.launch {
            reactionRepository.setReaction(message.id, "sms", emoji)
            reactions = if (emoji == null) {
                reactions - message.id
            } else {
                reactions + (message.id to emoji)
            }
            val verb = emoji?.let { TapbackVerb.forEmoji(it) } ?: return@launch
            if (destination == null || subId == null) return@launch
            if (!reactionRepository.tapbackSmsEnabled()) return@launch
            val tapbackText = TapbackFormat.format(verb, message.body)
            SmsSender.send(context, destination, tapbackText, subId) { event ->
                if (event is SmsSender.SendEvent.Sent) {
                    scope.launch {
                        telephonyRepository.insertSentSms(destination, tapbackText, subId)
                        reloadMessages()
                    }
                }
            }
        }
    }

    LaunchedEffect(threadId) {
        conversation = conversationRepository.listConversations()
            .firstOrNull { it.threadId == threadId }
        reloadMessages()
        sims = telephonyRepository.activeSubscriptions()
        appDefaultSim = simPreferencesRepository.appDefaultSim()
        simLabels = sims.associate { it.subscriptionId to simPreferencesRepository.simLabel(it.subscriptionId) }
        val draft = draftRepository.draftForThread(threadId)
        if (draft != null) {
            text = draft.body
            draftId = draft.id
            lastSavedBody = draft.body
        }
        draftLoaded = true
        // Opening the conversation marks it read (first recipient key —
        // the repository's mark-read is address-based).
        conversation?.summary?.addresses?.firstOrNull()?.let {
            telephonyRepository.markConversationRead(it)
        }
    }

    // Debounced draft autosave (§9). Blank text removes the draft.
    LaunchedEffect(text, simOverride) {
        if (!draftLoaded) return@LaunchedEffect
        delay(600)
        if (text == lastSavedBody) return@LaunchedEffect
        if (text.isBlank()) {
            draftId?.let { draftRepository.deleteDraft(it) }
            draftId = null
            lastSavedBody = ""
        } else {
            val saved = draftRepository.saveDraft(
                Draft(
                    threadId = threadId,
                    recipients = conversation?.summary?.addresses.orEmpty(),
                    body = text,
                    simSubscriptionId = simOverride,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
            if (saved) {
                lastSavedBody = text
                if (draftId == null) {
                    draftId = draftRepository.draftForThread(threadId)?.id
                }
            }
        }
    }

    val addresses = conversation?.summary?.addresses.orEmpty()
    val isGroup = addresses.size > 1
    val choice: SimChoice = simOverride?.let { SimChoice.Chosen(it, SimChoice.Source.CONVERSATION) }
        ?: SimChoiceResolver.resolve(
            conversationSim = conversation?.simSubscriptionId,
            appDefaultSim = appDefaultSim,
            deviceDefaultSmsSim = sims.firstOrNull { it.isDefaultSms }?.subscriptionId,
            activeSubscriptionIds = sims.map { it.subscriptionId },
        )
    val chosenSimId = (choice as? SimChoice.Chosen)?.subscriptionId
    val chosenSimName = chosenSimId?.let { id ->
        sims.firstOrNull { it.subscriptionId == id }?.let { info ->
            SimDisplayName.of(info.slotIndex, simLabels[id])
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(conversation?.displayTitle.orEmpty()) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                when {
                    isGroup -> Text(
                        text = stringResource(R.string.composer_group_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    choice is SimChoice.StoredSimGone -> Text(
                        text = stringResource(R.string.composer_sim_gone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    choice is SimChoice.NoSimAvailable -> Text(
                        text = stringResource(R.string.composer_no_sim),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                sendError?.let { error ->
                    Text(
                        text = stringResource(R.string.composer_send_failed, error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (!isGroup) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.composer_hint)) },
                            maxLines = 5,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Box {
                                TextButton(
                                    onClick = { simMenuOpen = true },
                                    enabled = sims.size > 1,
                                ) {
                                    Text(chosenSimName ?: "—")
                                }
                                DropdownMenu(
                                    expanded = simMenuOpen,
                                    onDismissRequest = { simMenuOpen = false },
                                ) {
                                    sims.forEach { info ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(SimDisplayName.of(info.slotIndex, simLabels[info.subscriptionId]))
                                            },
                                            onClick = {
                                                simMenuOpen = false
                                                simOverride = info.subscriptionId
                                                scope.launch {
                                                    simPreferencesRepository
                                                        .setConversationSim(threadId, info.subscriptionId)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            Button(
                                enabled = text.isNotBlank() && chosenSimId != null && !sending,
                                onClick = {
                                    val destination = addresses.firstOrNull() ?: return@Button
                                    val body = text
                                    val subId = chosenSimId ?: return@Button
                                    sending = true
                                    sendError = null
                                    SmsSender.send(context, destination, body, subId) { event ->
                                        when (event) {
                                            is SmsSender.SendEvent.Sent -> {
                                                sending = false
                                                text = ""
                                                scope.launch {
                                                    telephonyRepository.insertSentSms(destination, body, subId)
                                                    draftId?.let { draftRepository.deleteDraft(it) }
                                                    draftId = null
                                                    lastSavedBody = ""
                                                    reloadMessages()
                                                }
                                            }
                                            is SmsSender.SendEvent.Failed -> {
                                                sending = false
                                                sendError = event.reason
                                            }
                                            else -> Unit
                                        }
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.composer_send))
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(messages, key = { "${it.transport}:${it.id}" }) { message ->
                MessageBubble(
                    message = message,
                    reaction = reactions[message.id],
                    onLongPress = {
                        if (message.transport == "sms") reactionTarget = message
                    },
                )
            }
        }
    }

    reactionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reactionTarget = null },
            title = { Text(stringResource(R.string.reaction_picker_title)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TapbackVerb.entries.forEach { verb ->
                        TextButton(
                            onClick = {
                                reactionTarget = null
                                applyReaction(
                                    message = target,
                                    emoji = verb.emoji,
                                    destination = if (isGroup) null else addresses.firstOrNull(),
                                    subId = chosenSimId,
                                )
                            },
                        ) {
                            Text(verb.emoji, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            },
            confirmButton = {
                if (reactions.containsKey(target.id)) {
                    TextButton(
                        onClick = {
                            reactionTarget = null
                            applyReaction(target, null, null, null)
                        },
                    ) {
                        Text(stringResource(R.string.reaction_remove))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { reactionTarget = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ThreadMessage,
    reaction: String?,
    onLongPress: () -> Unit,
) {
    val alignment = if (message.outgoing) Alignment.End else Alignment.Start
    val colors = if (message.outgoing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(colors)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = message.body.ifBlank {
                    if (message.transport == "mms") stringResource(R.string.thread_mms_placeholder) else ""
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestampMillis)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (reaction != null) {
                Spacer(Modifier.width(6.dp))
                Text(text = reaction, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
