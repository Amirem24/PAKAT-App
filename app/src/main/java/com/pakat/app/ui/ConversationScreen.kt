package com.pakat.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.theme.categoryColors
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.components.PakatAvatar
import com.pakat.core.designsystem.components.PakatButton
import com.pakat.core.designsystem.components.PakatButtonVariant
import com.pakat.core.designsystem.components.PakatProgressRing
import com.pakat.core.designsystem.components.PakatSheet
import com.pakat.core.designsystem.components.PakatSheetDetent
import com.pakat.core.designsystem.components.PakatSwitch
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.theme.squircle
import com.pakat.core.domain.block.SystemBlockService
import com.pakat.core.domain.model.ContactProfile
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.app.notif.OpenConversationTracker
import com.pakat.app.work.ScheduledSendScheduler
import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.ScheduledMessageState
import com.pakat.core.domain.model.ScheduledSendTime
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.model.SearchNormalizer
import com.pakat.core.domain.model.SimInfo
import com.pakat.core.domain.model.TapbackFormat
import com.pakat.core.domain.model.TapbackVerb
import com.pakat.core.domain.model.ThreadMessage
import com.pakat.core.domain.sim.SimChoice
import com.pakat.core.domain.sim.SimDisplayName
import com.pakat.core.telephony.mms.MmsAttachment
import com.pakat.core.telephony.mms.MmsSender
import com.pakat.core.telephony.sms.SmsSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One conversation (§7.1) with the composer (§9 drafts, §6.5 SIM choice):
 *
 * - The draft auto-saves (debounced) to the encrypted DB and is restored
 *   on entry — it survives process death, unlike the M0 diagnostics card.
 * - The send SIM comes from [SimChoiceResolver]; a stored-but-removed
 *   SIM blocks sending behind an explicit pick — never a silent switch.
 * - A sent SMS is written to the Provider's sent box by the app (the
 *   platform does not do it for the default SMS app).
 * - Attachments and group threads go through the MMS path (§6.3,
 *   MmsSender/mmslib); the draft persists the attachment reference and
 *   an unreadable reference is reported, never silently sent (§9).
 * - Long-press a message for the local reaction picker (§7.3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    threadId: Long,
    contactProfileRepository: ContactProfileRepository,
    systemBlockService: SystemBlockService,
    onBack: () -> Unit,
    viewModel: ConversationViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Issue #111: thread data, SIM state, verdicts, reactions,
    // scheduled items, pending sends and the draft bookkeeping are
    // owned by ConversationViewModel; this composable keeps the
    // composer text, the attachment picker and dialog visibility.
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val conversation = state.conversation
    val messages = state.messages
    val loadingOlder = state.loadingOlder
    val sims = state.sims
    val simLabels = state.simLabels
    val simOverride = state.simOverride
    val sendError = state.sendError
    val sending = state.sending
    // V2-9b: optimistic outgoing SMS bubbles + the sender sheet.
    val pending = state.pending
    var senderSheetOpen by remember { mutableStateOf(false) }

    val reactions = state.reactions
    var reactionTarget by remember { mutableStateOf<ThreadMessage?>(null) }

    // M3a Advisory: stored verdicts + manual quarantine state per message.
    val verdicts = state.verdicts
    val quarantinedKeys = state.quarantinedKeys
    val quarantinedAutoKeys = state.quarantinedAutoKeys
    var whyTarget by remember { mutableStateOf<ThreadMessage?>(null) }

    var text by remember { mutableStateOf("") }
    var simMenuOpen by remember { mutableStateOf(false) }
    val scheduledItems = state.scheduledItems
    var scheduleStep by remember { mutableStateOf(0) } // 0 closed, 1 date, 2 time
    var scheduleDateMillis by remember { mutableStateOf<Long?>(null) }
    var scheduleError by remember { mutableStateOf<String?>(null) }

    var chatSearchOpen by remember { mutableStateOf(false) }
    var chatQuery by remember { mutableStateOf("") }
    var matchCursor by remember { mutableStateOf(0) }
    val matchIndices: List<Int> = if (chatQuery.isBlank()) {
        emptyList()
    } else {
        val needle = SearchNormalizer.normalize(chatQuery)
        messages.indices.filter {
            SearchNormalizer.normalize(messages[it].body).contains(needle)
        }
    }

    var attachmentUri by remember { mutableStateOf<Uri?>(null) }
    var attachmentGone by remember { mutableStateOf(false) }

    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            attachmentGone = false
            attachmentUri = uri
        }
    }

    // Issue #110: a message arriving while this thread is open must
    // appear in place (its notification is suppressed as the open
    // conversation, so this observer is the only update path).
    ObserveTelephonyChanges { viewModel.reload() }

    LaunchedEffect(threadId) {
        viewModel.open(threadId)
        // §9 draft restore: the ViewModel owns the bookkeeping; the
        // composer text and the attachment readability check (it
        // needs the ContentResolver) stay here.
        viewModel.loadDraft { draft ->
            if (draft != null) {
                text = draft.body
                val storedAttachment = draft.attachmentUris.firstOrNull()
                if (storedAttachment != null) {
                    scope.launch {
                        val candidate = Uri.parse(storedAttachment)
                        val readable = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(candidate)
                                    ?.use { true } ?: false
                            }.getOrDefault(false)
                        }
                        if (readable) {
                            attachmentUri = candidate
                            viewModel.confirmDraftAttachment(storedAttachment)
                        } else {
                            attachmentGone = true
                        }
                    }
                }
            }
        }
    }

    // Debounced draft autosave (§9) — debouncing and persistence
    // live in the ViewModel; this effect just bridges the composer.
    LaunchedEffect(text, simOverride, attachmentUri) {
        viewModel.onComposerChanged(text, attachmentUri?.toString())
    }

    val addresses = conversation?.summary?.addresses.orEmpty()
    val isGroup = addresses.size > 1

    // §11: while this thread is on screen its notifications are
    // suppressed — the user is looking at the messages arrive.
    LaunchedEffect(addresses) {
        if (addresses.isNotEmpty()) OpenConversationTracker.setOpen(addresses)
    }
    DisposableEffect(Unit) {
        onDispose { OpenConversationTracker.clear() }
    }
    val choice: SimChoice = state.simChoice()
    val chosenSimId = (choice as? SimChoice.Chosen)?.subscriptionId
    val chosenSimName = chosenSimId?.let { id ->
        sims.firstOrNull { it.subscriptionId == id }?.let { info ->
            SimDisplayName.of(info.slotIndex, simLabels[id])
        }
    }

    // §3.13 day separators + optimistic pending bubbles, one
    // display list for the thread column.
    val displayItems = remember(messages, pending) {
        buildList {
            var lastDay: java.time.LocalDate? = null
            messages.forEach { message ->
                val day = java.time.Instant.ofEpochMilli(message.timestampMillis)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                if (day != lastDay) {
                    add(ThreadDisplayItem.Day(message.timestampMillis, day.toString()))
                    lastDay = day
                }
                add(ThreadDisplayItem.Msg(message))
            }
            pending.forEach { add(ThreadDisplayItem.Pending(it)) }
        }
    }
    val listState = rememberLazyListState()
    // Issue #109: follow the bottom only when the NEWEST item
    // changes (first load, a sent/received message). Prepending an
    // older page grows the list at the front and must not move the
    // user's reading position.
    val lastItemKey = when (val last = displayItems.lastOrNull()) {
        is ThreadDisplayItem.Msg -> "msg:${last.message.transport}:${last.message.id}"
        is ThreadDisplayItem.Pending -> "pending:${last.entry.id}"
        is ThreadDisplayItem.Day -> "day:${last.dayKey}"
        null -> null
    }
    LaunchedEffect(lastItemKey) {
        if (displayItems.isNotEmpty()) {
            listState.animateScrollToItem(displayItems.lastIndex)
        }
    }
    // Issue #109: approaching the start of the loaded window pages
    // in the next older chunk.
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index -> if (index <= 2) viewModel.loadOlder() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    // Tapping the header opens the sender sheet
                    // (addresses + Allow/Block for 1:1 threads).
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { senderSheetOpen = true }
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PakatAvatar(
                            label = conversation?.displayTitle ?: "?",
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = conversation?.displayTitle.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { chatSearchOpen = !chatSearchOpen }) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.search_title),
                        )
                    }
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
                scheduleError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (attachmentGone) {
                    Text(
                        text = stringResource(R.string.composer_attachment_gone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                attachmentUri?.let { uri ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = uri.lastPathSegment ?: uri.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { attachmentUri = null }) {
                            Text(stringResource(R.string.composer_attachment_remove))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        TextField(
                            value = text,
                            onValueChange = { text = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.composer_hint)) },
                            maxLines = 5,
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            ),
                        )
                        Row {
                            TextButton(
                                onClick = {
                                    attachmentPicker.launch(arrayOf("image/*", "video/*"))
                                },
                            ) {
                                Text(stringResource(R.string.composer_attach))
                            }
                            // §9 scheduled send: SMS-only scope (1:1, no
                            // attachment) — groups/attachments send as MMS
                            // and are not schedulable in this step.
                            TextButton(
                                enabled = text.isNotBlank() && attachmentUri == null &&
                                    chosenSimId != null && !isGroup && !sending,
                                onClick = {
                                    scheduleError = null
                                    scheduleStep = 1
                                },
                            ) {
                                Text(stringResource(R.string.composer_schedule))
                            }
                        }
                    }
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
                                                viewModel.setSimOverride(info.subscriptionId)
                                            },
                                        )
                                    }
                                }
                            }
                            Button(
                                enabled = (text.isNotBlank() || attachmentUri != null) &&
                                    chosenSimId != null && !sending,
                                onClick = {
                                    val body = text
                                    val subId = chosenSimId ?: return@Button
                                    val attach = attachmentUri
                                    if (attach != null || isGroup) {
                                        // MMS path (§6.3): an attachment, or a
                                        // group thread (group = MMS here). The
                                        // library writes the Provider row itself.
                                        viewModel.beginSend()
                                        val mmsAttachment = attach?.let { uri ->
                                            MmsAttachment(
                                                uri = uri,
                                                mimeType = context.contentResolver.getType(uri),
                                                displayName = uri.lastPathSegment,
                                            )
                                        }
                                        val destinations = addresses
                                        scope.launch {
                                            when (
                                                val result = MmsSender.send(
                                                    context, destinations, body, mmsAttachment, subId,
                                                )
                                            ) {
                                                is MmsSender.Result.HandedOff -> {
                                                    text = ""
                                                    attachmentUri = null
                                                    viewModel.onMmsHandedOff()
                                                }
                                                is MmsSender.Result.Failed -> {
                                                    viewModel.onMmsFailed(result.reason)
                                                }
                                            }
                                        }
                                    } else {
                                        val destination = addresses.firstOrNull()
                                            ?: return@Button
                                        // Optimistic (§5.5/V2-9b): the
                                        // bubble appears at once; the
                                        // Sent event swaps it for the
                                        // real Provider row, a failure
                                        // removes it and restores the
                                        // text for a retry.
                                        val entry = viewModel.addPending(body)
                                        text = ""
                                        SmsSender.send(context, destination, body, subId) { event ->
                                            when (event) {
                                                is SmsSender.SendEvent.Sent -> {
                                                    viewModel.onSmsSent(entry, destination, body, subId)
                                                }
                                                is SmsSender.SendEvent.Failed -> {
                                                    viewModel.onSmsFailed(
                                                        entry,
                                                        event.reason,
                                                        text,
                                                    ) { restored -> text = restored }
                                                }
                                                else -> Unit
                                            }
                                        }
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.composer_send))
                            }
                        }
                    }
                }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (chatSearchOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = chatQuery,
                        onValueChange = { chatQuery = it; matchCursor = 0 },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.search_in_chat_hint)) },
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (matchIndices.isEmpty()) "0" else "${matchCursor + 1}/${matchIndices.size}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(
                        enabled = matchIndices.isNotEmpty(),
                        onClick = {
                            matchCursor = (matchCursor - 1 + matchIndices.size) % matchIndices.size
                            scope.launch { listState.scrollToItem(matchIndices[matchCursor]) }
                        },
                    ) { Text("↑") }
                    TextButton(
                        enabled = matchIndices.isNotEmpty(),
                        onClick = {
                            matchCursor = (matchCursor + 1) % matchIndices.size
                            scope.launch { listState.scrollToItem(matchIndices[matchCursor]) }
                        },
                    ) { Text("↓") }
                }
            }
            if (scheduledItems.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    scheduledItems.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when (item.state) {
                                        ScheduledMessageState.PENDING -> stringResource(
                                            R.string.scheduled_for,
                                            PakatDates.dateTime(item.sendAtMillis),
                                        )
                                        ScheduledMessageState.BLOCKED_ROLE ->
                                            stringResource(R.string.scheduled_blocked_role)
                                        ScheduledMessageState.BLOCKED_SIM ->
                                            stringResource(R.string.scheduled_blocked_sim)
                                        ScheduledMessageState.FAILED ->
                                            stringResource(R.string.scheduled_failed)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.state == ScheduledMessageState.PENDING) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.cancelScheduled(item)
                                    ScheduledSendScheduler.cancel(context, item.id)
                                },
                            ) {
                                Text(stringResource(R.string.common_cancel))
                            }
                        }
                    }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (loadingOlder) {
                    item(key = "loading-older") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            PakatProgressRing()
                        }
                    }
                }
                items(
                    displayItems,
                    key = { item ->
                        when (item) {
                            is ThreadDisplayItem.Day -> "day-${item.dayKey}"
                            is ThreadDisplayItem.Msg ->
                                "${item.message.transport}:${item.message.id}"
                            is ThreadDisplayItem.Pending ->
                                "pending-${item.entry.id}"
                        }
                    },
                ) { item ->
                    when (item) {
                        is ThreadDisplayItem.Day -> DaySeparator(item.labelMillis)
                        is ThreadDisplayItem.Msg -> MessageBubble(
                            message = item.message,
                            reaction = reactions[item.message.id],
                            verdict = verdicts[verdictKey(item.message)],
                            quarantined = verdictKey(item.message) in quarantinedKeys,
                            quarantinedAuto = verdictKey(item.message) in quarantinedAutoKeys,
                            onWhyClick = { whyTarget = item.message },
                            onLongPress = { reactionTarget = item.message },
                        )
                        is ThreadDisplayItem.Pending -> PendingBubble(item.entry)
                    }
                }
            }
        }
    }

    // Sender sheet (V2-9b): addresses, plus Allow / Block for a
    // 1:1 thread — the same stores the Rules page edits.
    if (senderSheetOpen) {
        val conv = conversation
        PakatSheet(
            onDismissRequest = { senderSheetOpen = false },
            title = conv?.displayTitle.orEmpty(),
            detent = PakatSheetDetent.Standard,
        ) {
            val singleAddress = addresses.singleOrNull()
            addresses.forEach { address ->
                Text(
                    text = BidiUtils.isolateLtr(address),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(4.dp))
            }
            if (singleAddress != null) {
                var trusted by remember(singleAddress) {
                    mutableStateOf(false)
                }
                LaunchedEffect(singleAddress) {
                    trusted = contactProfileRepository
                        .profileFor(singleAddress)?.trusted == true
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.rules_allow),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.rules_allow_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.pakatTokens.textSecondary,
                        )
                    }
                    PakatSwitch(
                        checked = trusted,
                        onCheckedChange = { value ->
                            trusted = value
                            scope.launch {
                                val existing = contactProfileRepository
                                    .profileFor(singleAddress)
                                contactProfileRepository.save(
                                    (existing ?: ContactProfile(
                                        address = singleAddress,
                                    )).copy(trusted = value),
                                )
                            }
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
                PakatButton(
                    text = stringResource(R.string.test_block_sender),
                    onClick = {
                        scope.launch {
                            systemBlockService.block(
                                singleAddress,
                                reason = null,
                                userConfirmed = true,
                            )
                            senderSheetOpen = false
                        }
                    },
                    variant = PakatButtonVariant.Neutral,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (scheduleStep == 1) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { scheduleStep = 0 },
            confirmButton = {
                TextButton(
                    onClick = {
                        scheduleDateMillis = dateState.selectedDateMillis
                        if (scheduleDateMillis != null) scheduleStep = 2
                    },
                ) {
                    Text(stringResource(R.string.common_next))
                }
            },
            dismissButton = {
                TextButton(onClick = { scheduleStep = 0 }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        ) {
            DatePicker(state = dateState, showModeToggle = false)
        }
    }

    if (scheduleStep == 2) {
        val now = LocalDateTime.now()
        val timeState = rememberTimePickerState(
            initialHour = now.hour,
            initialMinute = now.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { scheduleStep = 0 },
            title = { Text(stringResource(R.string.schedule_pick_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedDate = scheduleDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.of("UTC"))
                                .toLocalDate()
                        } ?: return@TextButton
                        val wall = LocalDateTime.of(
                            pickedDate,
                            java.time.LocalTime.of(timeState.hour, timeState.minute),
                        )
                        val zone = ZoneId.systemDefault()
                        val wallIso = wall.toString()
                        val epoch = ScheduledSendTime.toEpochMillis(wallIso, zone.id)
                        scheduleStep = 0
                        if (epoch <= System.currentTimeMillis()) {
                            scheduleError = context.getString(R.string.schedule_in_past)
                            return@TextButton
                        }
                        val body = text
                        val destination = addresses.firstOrNull() ?: return@TextButton
                        val subId = chosenSimId ?: return@TextButton
                        val draft = ScheduledMessage(
                            threadId = threadId,
                            recipients = listOf(destination),
                            body = body,
                            subscriptionId = subId,
                            sendAtMillis = epoch,
                            wallTimeIso = wallIso,
                            zoneId = zone.id,
                        )
                        viewModel.scheduleMessage(draft) { newId ->
                            if (newId > 0) {
                                ScheduledSendScheduler.enqueue(
                                    context,
                                    draft.copy(id = newId),
                                )
                                text = ""
                                viewModel.clearDraft()
                                viewModel.reload()
                            } else {
                                scheduleError =
                                    context.getString(R.string.schedule_save_failed)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.composer_schedule))
                }
            },
            dismissButton = {
                TextButton(onClick = { scheduleStep = 0 }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    reactionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reactionTarget = null },
            title = { Text(stringResource(R.string.reaction_picker_title)) },
            text = {
                Column {
                    if (target.transport == "sms") {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TapbackVerb.entries.forEach { verb ->
                                TextButton(
                                    onClick = {
                                        reactionTarget = null
                                        viewModel.applyReaction(
                                            message = target,
                                            emoji = verb.emoji,
                                            destination = if (isGroup) {
                                                null
                                            } else {
                                                addresses.firstOrNull()
                                            },
                                            subId = chosenSimId,
                                        ) { dest, tapbackText, tapbackSubId ->
                                            SmsSender.send(
                                                context, dest, tapbackText, tapbackSubId,
                                            ) { event ->
                                                if (event is SmsSender.SendEvent.Sent) {
                                                    viewModel.onTapbackSent(
                                                        dest, tapbackText, tapbackSubId,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        verb.emoji,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            }
                        }
                    }
                    // M3a Advisory actions: manual quarantine (the only
                    // quarantine in Advisory) + not-spam feedback.
                    if (!target.outgoing) {
                        val key = verdictKey(target)
                        val targetVerdict = verdicts[key]
                        if (key in quarantinedKeys) {
                            TextButton(
                                onClick = {
                                    reactionTarget = null
                                    viewModel.setQuarantined(target, false)
                                },
                            ) {
                                Text(stringResource(R.string.action_unquarantine))
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    reactionTarget = null
                                    viewModel.setQuarantined(target, true)
                                },
                            ) {
                                Text(stringResource(R.string.action_quarantine))
                            }
                        }
                        if (targetVerdict != null && targetVerdict.hasWarning) {
                            TextButton(
                                onClick = {
                                    reactionTarget = null
                                    viewModel.recordNotSpam(target)
                                },
                            ) {
                                Text(stringResource(R.string.action_not_spam))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (reactions.containsKey(target.id)) {
                    TextButton(
                        onClick = {
                            reactionTarget = null
                            viewModel.applyReaction(target, null, null, null) { _, _, _ -> }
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

    // M3a "why was this flagged?" (§8.6): renders the verdict's actual
    // reason codes — evidence that fired, never an invented explanation.
    whyTarget?.let { target ->
        val verdict = verdicts[verdictKey(target)]
        AlertDialog(
            onDismissRequest = { whyTarget = null },
            title = { Text(stringResource(R.string.why_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (verdict?.reasonCodes.isNullOrEmpty() &&
                        verdict?.protectedTransactional != true
                    ) {
                        Text(
                            text = stringResource(R.string.why_no_reasons),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    verdict?.reasonCodes?.forEach { code ->
                        val res = reasonCodeRes(code)
                        Text(
                            text = if (res != null) {
                                "• " + stringResource(res)
                            } else {
                                "• $code"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (verdict?.protectedTransactional == true) {
                        Text(
                            text = stringResource(R.string.why_protected_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { whyTarget = null }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
        )
    }
}

/** V2 §2.2 token triplet for a verdict category (chip/banner accents). */
@Composable
private fun verdictChipTokens(
    category: com.pakat.core.domain.model.MessageCategory,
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
    com.pakat.core.domain.model.MessageCategory.UNKNOWN -> MaterialTheme.categoryColors.unknown
}

private sealed interface ThreadDisplayItem {
    data class Day(val labelMillis: Long, val dayKey: String) : ThreadDisplayItem
    data class Msg(val message: ThreadMessage) : ThreadDisplayItem
    data class Pending(val entry: PendingSend) : ThreadDisplayItem
}

/** §3.13 day separator: a centred Caption pill on surfaceSubtle. */
@Composable
private fun DaySeparator(labelMillis: Long) {
    val tokens = MaterialTheme.pakatTokens
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = PakatDates.date(labelMillis),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            modifier = Modifier
                .clip(CircleShape)
                .background(tokens.surfaceSubtle)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** The optimistic bubble: the §3.13 sent style + a sending caption. */
@Composable
private fun PendingBubble(entry: PendingSend) {
    val tokens = MaterialTheme.pakatTokens
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        Box(
            modifier = Modifier
                .clip(squircle(20.dp))
                .background(tokens.brandPrimary)
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.brandOnPrimary,
            )
        }
        Text(
            text = stringResource(R.string.compose_sending),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ThreadMessage,
    reaction: String?,
    verdict: com.pakat.core.domain.model.MessageVerdict? = null,
    quarantined: Boolean = false,
    quarantinedAuto: Boolean = false,
    onWhyClick: () -> Unit = {},
    onLongPress: () -> Unit,
) {
    val alignment = if (message.outgoing) Alignment.End else Alignment.Start
    // UI Override v2 §3.13 supersedes the v1 soft-fill rule: sent
    // bubbles are brand primary with on-primary text; received are
    // surface with a subtle border; squircle radius 20.
    val tokens = MaterialTheme.pakatTokens
    val bubbleShape = squircle(20.dp)
    val bubbleModifier = if (message.outgoing) {
        Modifier
            .clip(bubbleShape)
            .background(tokens.brandPrimary)
    } else {
        Modifier
            .clip(bubbleShape)
            .background(tokens.surface)
            .border(1.dp, tokens.borderSubtle, bubbleShape)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Box(
            modifier = bubbleModifier
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Text(
                text = message.body.ifBlank {
                    if (message.transport == "mms") stringResource(R.string.thread_mms_placeholder) else ""
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (message.outgoing) {
                    tokens.brandOnPrimary
                } else {
                    tokens.textPrimary
                },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = PakatDates.time(message.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (reaction != null) {
                Spacer(Modifier.width(6.dp))
                Text(text = reaction, style = MaterialTheme.typography.bodyMedium)
            }
        }
        // M3a Advisory: category label, warning banner and quarantine
        // state under incoming bubbles. Advisory only ever labels and
        // warns — the message itself never moves on its own.
        if (!message.outgoing && verdict != null) {
            val labelRes = categoryLabelRes(verdict.category)
            if (labelRes != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Category chip: dot + label in the §3.2 color,
                    // same language as the inbox rows.
                    val chipTokens = verdictChipTokens(verdict.category)
                    Row(
                        modifier = Modifier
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
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = chipTokens.text,
                        )
                    }
                    // The why-dialog explains EVERY category, not only
                    // warnings: a promotion label without its reason
                    // codes is a dead end (device bug, 2026-12-01).
                    // The button always accompanies the label — verdicts
                    // stored before model evidence was recorded have no
                    // codes, and the dialog says so honestly instead of
                    // the button silently not existing. Warned messages
                    // keep their button in the warning row below.
                    if (!verdict.hasWarning) {
                        TextButton(onClick = onWhyClick) {
                            Text(
                                text = stringResource(R.string.why_action),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
            if (verdict.hasWarning) {
                // Override §6.2: the warning is a subtle banner in a
                // muted red tone — icon + text, never color alone —
                // with the why action inside it.
                val junk = MaterialTheme.categoryColors.junk
                Row(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(junk.tint)
                        .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = junk.fill,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.warn_suspicious),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = onWhyClick) {
                        Text(
                            text = stringResource(R.string.why_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        if (quarantined) {
            // UI-9: say WHO quarantined it — the Protective filter
            // (DB v16 auto marker) or the user — next to the reason
            // the why-action already gives.
            Text(
                text = stringResource(
                    if (quarantinedAuto) {
                        R.string.quarantined_auto_label
                    } else {
                        R.string.quarantined_manual_label
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // M2c step 6: an incoming SMS with a conservatively detected
        // one-time code gets a one-tap copy affordance under the bubble.
        if (!message.outgoing && message.transport == "sms") {
            val otpCode = remember(message.id, message.body) {
                com.pakat.core.domain.model.OtpDetector.extractCode(message.body)
            }
            if (otpCode != null) {
                val bubbleContext = LocalContext.current
                var copied by remember(message.id) { mutableStateOf(false) }
                TextButton(
                    onClick = {
                        val clipboard = bubbleContext
                            .getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText("otp", otpCode),
                        )
                        copied = true
                    },
                ) {
                    Text(
                        text = if (copied) {
                            stringResource(R.string.otp_copied)
                        } else {
                            stringResource(R.string.otp_copy_code, otpCode)
                        },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
