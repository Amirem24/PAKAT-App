package com.pakat.core.telephony.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.pakat.core.domain.model.AddressMatch
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.domain.model.TapbackFormat
import com.pakat.core.telephony.di.TelephonyEntryPoint
import com.pakat.core.telephony.sms.UdhParser
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives SMS_DELIVER broadcasts — the Default SMS app contract
 * (spec 01 §5.2 receiver requirements, §6.1 receive pipeline).
 *
 * M1 shape (spec 04 M1 item 2): the receiver only parses the broadcast; the
 * Provider insert (with the conservative duplicate check) belongs to
 * [com.pakat.core.domain.repository.TelephonyRepository], and the user
 * notification goes through the [com.pakat.core.telephony.notify.IncomingSmsNotifier]
 * port. Both are resolved through [TelephonyEntryPoint] because the system
 * instantiates this receiver.
 *
 * Delivery rules preserved from M0: insert first, fail-open — an insert
 * failure never loses the SMS and never crashes the receive path; the
 * in-memory diagnostics log records every outcome.
 *
 * Multipart: one SMS_DELIVER broadcast carries exactly one logical
 * message — the platform's InboundSmsHandler tracks concatenated segments
 * and dispatches them together — so the parts are joined in broadcast
 * order into a single message. This is the pattern every mainstream
 * open-source SMS app uses (QKSMS `ReceiveSms`, Fossify Messages
 * `SmsReceiver`); no UDH parsing is involved. It replaces the stricter
 * §6.1.2 UDH-validated assembly by the owner's explicit direction
 * (2026-11-29) after that approach split a real carrier multipart into
 * separate Provider rows on device. Still out of scope here: the
 * DB-unhealthy receive path (M1 item 6) and AI/Room/FTS/quarantine
 * writes (M3a).
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) {
            Log.w(TAG, "SMS_DELIVER without parseable PDUs — ignored")
            return
        }

        val subscriptionId = intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, INVALID_SUBSCRIPTION_ID)
            .takeIf { it != INVALID_SUBSCRIPTION_ID }

        // Masked broadcast diagnostics: how the parts actually arrived —
        // raw-PDU UDHI bits (ground truth from the PDU itself) versus what
        // the UDH parser made of the stack's userData bytes. No content,
        // no numbers (§15).
        @Suppress("DEPRECATION")
        val rawPdus: List<ByteArray> = (intent.extras?.get(EXTRA_PDUS) as? Array<*>)
            ?.mapNotNull { it as? ByteArray } ?: emptyList()
        val pduFormat = intent.getStringExtra(EXTRA_FORMAT)
        val udhiBits = messages.indices.joinToString(separator = "") { index ->
            when (com.pakat.core.telephony.sms.PduHeaderProbe.hasUserDataHeader(rawPdus.getOrNull(index), pduFormat)) {
                true -> "1"
                false -> "0"
                null -> "?"
            }
        }
        val concatSummary = messages.mapNotNull { UdhParser.parseConcat(it.userData) }
            .joinToString(separator = ",", prefix = "[", postfix = "]") {
                "#${it.refNumber}:${it.sequenceNumber}/${it.totalParts}"
            }
            .takeIf { it != "[]" } ?: "none"

        // One broadcast = one message (see class doc): join the parts in
        // broadcast order. A broadcast without an originating address is
        // unusable (§6.1.1).
        val sender = messages.first().displayOriginatingAddress ?: run {
            Log.w(TAG, "SMS_DELIVER without originating address — ignored")
            return
        }
        val incoming = listOf(
            IncomingSms(
                sender = sender,
                body = messages.joinToString(separator = "") { it.displayMessageBody ?: "" },
                timestampMillis = messages.maxOf { it.timestampMillis },
                subscriptionId = subscriptionId,
            ),
        )
        val broadcastDetail =
            "pdus=${messages.size} · udhi=$udhiBits · concat=$concatSummary · out=${incoming.size}"
        Log.i(TAG, "SMS_DELIVER $broadcastDetail")

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TelephonyEntryPoint::class.java,
        )

        val pendingResult = goAsync()
        receiveScope.launch {
            try {
                for (sms in incoming) {
                    // Tapback intake (§7.3): a text in a known Tapback
                    // format whose quoted body matches a message in the
                    // sender's one thread becomes a local reaction on
                    // that message instead of a new Provider row. Any
                    // doubt — unknown format, no/ambiguous thread, no
                    // exact body match — and it stays a normal SMS.
                    val consumedAsReaction = runCatching {
                        consumeAsTapback(entryPoint, sms)
                    }.getOrDefault(false)
                    if (consumedAsReaction) {
                        ReceivedSmsLog.record(
                            ReceivedSms(
                                sender = sms.sender,
                                body = sms.body,
                                timestamp = sms.timestampMillis,
                                subscriptionId = sms.subscriptionId ?: INVALID_SUBSCRIPTION_ID,
                                providerInserted = InsertOutcome.DUPLICATE,
                                detail = "$broadcastDetail · tapback→reaction",
                            ),
                        )
                        entryPoint.incomingSmsNotifier()
                            .notifyIncomingSms(sms.sender, sms.body, sms.timestampMillis)
                        continue
                    }

                    // Provider insert first (fail-open): a failure is reported
                    // as FAILED, never thrown into the receive path (§6.1).
                    val result = runCatching {
                        entryPoint.telephonyRepository()
                            .insertReceivedSmsDetailed(sms)
                    }.onFailure { throwable ->
                        // Masked logging only — no message body or number (§15).
                        Log.w(TAG, "Provider insert failed (receipt stays fail-open)", throwable)
                    }.getOrDefault(
                        com.pakat.core.domain.model.InsertResult(
                            InsertOutcome.FAILED,
                        ),
                    )
                    val outcome = result.outcome

                    ReceivedSmsLog.record(
                        ReceivedSms(
                            sender = sms.sender,
                            body = sms.body,
                            timestamp = sms.timestampMillis,
                            subscriptionId = sms.subscriptionId ?: INVALID_SUBSCRIPTION_ID,
                            providerInserted = outcome,
                            detail = broadcastDetail,
                        ),
                    )

                    entryPoint.incomingSmsNotifier()
                        .notifyIncomingSms(
                            sms.sender,
                            sms.body,
                            sms.timestampMillis,
                            providerId = if (outcome == InsertOutcome.INSERTED) {
                                result.providerId
                            } else {
                                null
                            },
                        )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * §7.3 confident-link check: the body parses as a Tapback, the sender
     * maps to exactly one thread, and that thread holds an SMS whose body
     * equals the quoted text exactly (the latest such message wins).
     * Returns true only when the reaction was stored.
     */
    private suspend fun consumeAsTapback(
        entryPoint: TelephonyEntryPoint,
        sms: IncomingSms,
    ): Boolean {
        val (verb, quotedBody) = TapbackFormat.parse(sms.body) ?: return false
        val telephony = entryPoint.telephonyRepository()
        val threads = telephony.listConversations()
            .filter { summary -> summary.addresses.any { AddressMatch.matches(it, sms.sender) } }
        if (threads.size != 1) return false
        val original = telephony.listThreadMessages(threads.single().threadId, limit = 300)
            .filter { it.transport == "sms" && it.body == quotedBody }
            .maxByOrNull { it.timestampMillis }
            ?: return false
        return entryPoint.reactionRepository()
            .setReaction(original.id, "sms", verb.emoji)
    }

    private companion object {
        const val TAG = "PAKAT.SmsReceiver"

        /** PhoneConstants.SUBSCRIPTION_KEY — the extra SMS_DELIVER carries the sub id in. */
        const val EXTRA_SUBSCRIPTION_ID = "subscription"
        const val EXTRA_PDUS = "pdus"
        const val EXTRA_FORMAT = "format"
        const val INVALID_SUBSCRIPTION_ID = -1

        /** Process-lifetime scope for receive work; jobs are short Provider IPC. */
        val receiveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
