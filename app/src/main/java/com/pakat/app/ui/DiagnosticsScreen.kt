package com.pakat.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pakat.app.R
import com.pakat.core.domain.model.ProviderStats
import com.pakat.core.telephony.provider.TelephonyProbe
import com.pakat.core.telephony.sms.SmsSender
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.telephony.telephony.ReceivedSmsLog
import java.text.DateFormat
import java.util.Date

/**
 * Post-role diagnostics screen (spec 04 — M0 items 5-7).
 *
 * Everything on this screen exists to validate the real Android telephony contract
 * on a real device and to produce the evidence for the M0 checklist:
 *  1. role held (verified via RoleManager, re-checked on resume)
 *  2. actual runtime permission state (manifest presence is not enough)
 *  3. provider read probe (write is proven by the receive path)
 *  4. real SMS send with sent callback; Delivered only with a valid network report
 *  5. receive log fed by SmsReceiver
 *
 * This screen is replaced by the real Inbox in M2b. It accesses the context
 * directly on purpose — the M1 module/ViewModel architecture (spec 01 §4.2/§4.3)
 * is where provider access moves behind repositories.
 */
@Composable
fun DiagnosticsScreen(
    telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var destination by rememberSaveable { mutableStateOf("") }
    var messageBody by rememberSaveable { mutableStateOf("") }
    val sendEvents = remember { mutableStateListOf<String>() }
    var sending by remember { mutableStateOf(false) }
    var providerStats by remember { mutableStateOf<ProviderStats?>(null) }
    var sendPath by remember { mutableStateOf<TelephonyProbe.SendPathProbe?>(null) }
    var selectedSubId by remember { mutableStateOf<Int?>(null) }
    var notifRequested by remember { mutableStateOf(false) }

    val received by ReceivedSmsLog.entries.collectAsState()

    // Provider-backed inbox: the Provider is the source of truth, so this
    // list survives process death and reboot — unlike the process log below,
    // which by design only shows what arrived while this process lives.
    var providerInbox by remember {
        mutableStateOf<List<com.pakat.core.domain.model.ProviderMessage>?>(null)
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun refreshInbox() {
        scope.launch {
            providerInbox = runCatching { telephonyRepository.listRecentMessages(10) }
                .getOrElse { emptyList() }
        }
    }
    androidx.compose.runtime.LaunchedEffect(received.size) { refreshInbox() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val permissions = remember {
        listOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_MMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.m0_diag_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.m0_diag_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- 1. Role -------------------------------------------------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_role_card)) {
                Text(
                    text = stringResource(R.string.m0_diag_role_held),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // --- 2. Runtime permissions ----------------------------------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_perms_card)) {
                Text(
                    text = stringResource(R.string.m0_diag_perms_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                permissions.forEach { permission ->
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        permission,
                    ) == PackageManager.PERMISSION_GRANTED
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = permission.removePrefix("android.permission."),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (granted) {
                                    stringResource(R.string.granted)
                                } else {
                                    stringResource(R.string.denied)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (granted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                            if (!granted &&
                                permission == Manifest.permission.POST_NOTIFICATIONS &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                TextButton(
                                    onClick = {
                                        if (!notifRequested) {
                                            notifRequested = true
                                            notifPermissionLauncher.launch(permission)
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.m0_diag_request_notif))
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 3. Provider read probe ----------------------------------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_provider_card)) {
                Button(onClick = { providerStats = TelephonyProbe.stats(context) }) {
                    Text(stringResource(R.string.m0_diag_provider_query))
                }
                providerStats?.let { stats ->
                    Text(
                        text = if (stats.queryOk) {
                            stringResource(
                                R.string.m0_diag_provider_result,
                                stats.totalSms,
                                stats.inboxSms,
                            )
                        } else {
                            stringResource(R.string.m0_diag_provider_error, stats.error ?: "?")
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // --- 4. Send test SMS ------------------------------------------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_send_card)) {
                Button(onClick = { sendPath = TelephonyProbe.sendPath(context) }) {
                    Text(stringResource(R.string.m0_diag_sendpath_query))
                }
                sendPath?.let { probe ->
                    val activeText = probe.activeSubscriptions
                        .takeIf { it.isNotEmpty() }
                        ?.joinToString(separator = "; ")
                        ?: "—"
                    Text(
                        text = stringResource(
                            R.string.m0_diag_sendpath_result,
                            probe.defaultSmsPackage ?: "—",
                            probe.defaultSmsSubscriptionId,
                            activeText,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                // Minimal SIM picker (M0 diagnostics only; the product picker is
                // M2a). Without it a dual-SIM device with no default SMS SIM
                // cannot send at all: SmsManager fails the send with
                // RESULT_NO_DEFAULT_SMS_APP (32) when no subscription resolves,
                // which is why real SMS apps always pick the SIM in-app.
                val probe = sendPath
                val effectiveSubId = selectedSubId
                    ?: probe?.defaultSmsSubscriptionId
                        ?.takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
                    ?: probe?.activeSubscriptionIds?.singleOrNull()?.second
                if (probe != null && probe.activeSubscriptionIds.size > 1) {
                    Text(
                        text = stringResource(R.string.m0_diag_send_sim_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        probe.activeSubscriptionIds.forEach { (slot, subId) ->
                            Button(onClick = { selectedSubId = subId }) {
                                Text(
                                    text = (if (effectiveSubId == subId) "✓ " else "") +
                                        stringResource(R.string.m0_diag_send_sim, slot + 1, subId),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text(stringResource(R.string.m0_diag_send_destination)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    label = { Text(stringResource(R.string.m0_diag_send_body)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Button(
                    onClick = {
                        sending = true
                        sendEvents.clear()
                        SmsSender.send(context, destination, messageBody, subscriptionId = effectiveSubId) { event ->
                            val label = when (event) {
                                SmsSender.SendEvent.Sending ->
                                    context.getString(R.string.send_event_sending)
                                SmsSender.SendEvent.Sent ->
                                    context.getString(R.string.send_event_sent)
                                SmsSender.SendEvent.Delivered ->
                                    context.getString(R.string.send_event_delivered)
                                is SmsSender.SendEvent.Failed ->
                                    context.getString(R.string.send_event_failed, event.reason)
                            }
                            sendEvents.add(0, label)
                            // Re-enable after Sent so a missing delivery report never
                            // locks the UI; Delivered/Failed end the flight as well.
                            if (event !is SmsSender.SendEvent.Sending) {
                                sending = false
                            }
                        }
                    },
                    enabled = !sending && destination.isNotBlank() && messageBody.isNotBlank(),
                ) {
                    Text(stringResource(R.string.m0_diag_send_cta))
                }
                if (sendEvents.isNotEmpty()) {
                    Text(
                        text = sendEvents.joinToString(separator = "\n"),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Text(
                    text = stringResource(R.string.m0_diag_send_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- 5. Receive log --------------------------------------------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_receive_card)) {
                if (received.isEmpty()) {
                    Text(
                        text = stringResource(R.string.m0_diag_receive_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    // M0 formatting note: platform-default date formatting only;
                    // the Jalali/Gregorian display system lands with M2c (spec 03 §2).
                    val formatter = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
                    received.forEach { entry ->
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${formatter.format(Date(entry.timestamp))} — ${entry.sender}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = entry.body,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = when (entry.providerInserted) {
                                    InsertOutcome.INSERTED -> stringResource(R.string.m0_diag_receive_inserted)
                                    InsertOutcome.DUPLICATE -> stringResource(R.string.m0_diag_receive_duplicate)
                                    InsertOutcome.FAILED -> stringResource(R.string.m0_diag_receive_failed)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.providerInserted == InsertOutcome.FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            entry.detail?.let { detail ->
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 6. Recent messages, read back from the Provider -------------------
        item {
            DiagnosticsCard(title = stringResource(R.string.m0_diag_inbox_card)) {
                Text(
                    text = stringResource(R.string.m0_diag_inbox_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { refreshInbox() }) {
                    Text(stringResource(R.string.m0_diag_inbox_refresh))
                }
                val inbox = providerInbox
                if (inbox == null) {
                    Text(
                        text = stringResource(R.string.m0_diag_inbox_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (inbox.isEmpty()) {
                    Text(
                        text = stringResource(R.string.m0_diag_inbox_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val formatter = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
                    inbox.forEach { message ->
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${formatter.format(Date(message.timestampMillis))} — ${message.sender}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = message.body,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.m0_diag_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DiagnosticsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content()
            }
        }
    }
}
