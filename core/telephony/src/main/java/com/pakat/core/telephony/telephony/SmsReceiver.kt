package com.pakat.core.telephony.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.telephony.di.TelephonyEntryPoint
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
 * Still out of scope here: UDH multipart reassembly across broadcasts and
 * the DB-unhealthy receive path (M1 items 5/6), AI/Room/FTS/quarantine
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

        val sender = messages.first().displayOriginatingAddress ?: run {
            Log.w(TAG, "SMS_DELIVER without originating address — ignored")
            return
        }
        val body = messages.joinToString(separator = "") { it.displayMessageBody ?: "" }
        val timestamp = messages.maxOf { it.timestampMillis }
        val subscriptionId = intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, INVALID_SUBSCRIPTION_ID)
            .takeIf { it != INVALID_SUBSCRIPTION_ID }

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TelephonyEntryPoint::class.java,
        )

        val pendingResult = goAsync()
        receiveScope.launch {
            try {
                // Provider insert first (fail-open): a failure is reported as
                // FAILED, never thrown into the receive path (spec 01 §6.1).
                val outcome = runCatching {
                    entryPoint.telephonyRepository().insertReceivedSms(
                        IncomingSms(sender, body, timestamp, subscriptionId),
                    )
                }.onFailure { throwable ->
                    // Masked logging only — no message body or number (spec 01 §15).
                    Log.w(TAG, "Provider insert failed (receipt stays fail-open)", throwable)
                }.getOrDefault(InsertOutcome.FAILED)

                ReceivedSmsLog.record(
                    ReceivedSms(
                        sender = sender,
                        body = body,
                        timestamp = timestamp,
                        subscriptionId = subscriptionId ?: INVALID_SUBSCRIPTION_ID,
                        providerInserted = outcome,
                    ),
                )

                entryPoint.incomingSmsNotifier()
                    .notifyIncomingSms(sender, body, timestamp)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "PAKAT.SmsReceiver"

        /** PhoneConstants.SUBSCRIPTION_KEY — the extra SMS_DELIVER carries the sub id in. */
        const val EXTRA_SUBSCRIPTION_ID = "subscription"
        const val INVALID_SUBSCRIPTION_ID = -1

        /** Process-lifetime scope for receive work; jobs are short Provider IPC. */
        val receiveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
