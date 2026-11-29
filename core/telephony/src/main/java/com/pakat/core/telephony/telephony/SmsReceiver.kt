package com.pakat.core.telephony.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.telephony.di.TelephonyEntryPoint
import com.pakat.core.telephony.sms.MultipartAssembler
import com.pakat.core.telephony.sms.SmsPart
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
 * Multipart: PDUs are validated and reassembled by [MultipartAssembler]
 * against their UDH (§6.1.2). Still out of scope here: the DB-unhealthy
 * receive path (M1 item 6) and AI/Room/FTS/quarantine writes (M3a).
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

        // Minimal PDU validation (§6.1.1): parts without an originating
        // address are unusable and skipped; UDH fields drive reassembly.
        val parts = messages.mapNotNull { message ->
            val partSender = message.displayOriginatingAddress ?: run {
                Log.w(TAG, "SMS_DELIVER part without originating address — skipped")
                return@mapNotNull null
            }
            // getUserDataHeader() is a hidden API — the UDH concatenation
            // fields are parsed from the raw user-data bytes instead.
            val concat = UdhParser.parseConcat(message.userData)
            SmsPart(
                sender = partSender,
                body = message.displayMessageBody ?: "",
                timestampMillis = message.timestampMillis,
                subscriptionId = subscriptionId,
                concatRef = concat?.refNumber,
                totalParts = concat?.totalParts,
                sequenceNumber = concat?.sequenceNumber,
            )
        }
        if (parts.isEmpty()) return

        // UDH multipart reassembly (§6.1.2): provably complete groups merge;
        // anything ambiguous stays as independent messages.
        val incoming = MultipartAssembler.assemble(parts)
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
                    // Provider insert first (fail-open): a failure is reported
                    // as FAILED, never thrown into the receive path (§6.1).
                    val outcome = runCatching {
                        entryPoint.telephonyRepository().insertReceivedSms(sms)
                    }.onFailure { throwable ->
                        // Masked logging only — no message body or number (§15).
                        Log.w(TAG, "Provider insert failed (receipt stays fail-open)", throwable)
                    }.getOrDefault(InsertOutcome.FAILED)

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
                        .notifyIncomingSms(sms.sender, sms.body, sms.timestampMillis)
                }
            } finally {
                pendingResult.finish()
            }
        }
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
