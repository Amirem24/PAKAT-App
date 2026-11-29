package com.pakat.app.telephony

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import android.util.Log
import com.pakat.app.notif.Notifications
import kotlin.math.abs

/**
 * Receives SMS_DELIVER broadcasts — the Default SMS app contract
 * (spec 01 §5.2 receiver requirements, §6.1 receive pipeline).
 *
 * M0 scope (spec 04 — M0 items 5 and 6):
 *  - minimal PDU validation via [Telephony.Sms.Intents.getMessagesFromIntent]
 *  - conservative duplicate check over recent Provider rows (spec 01 §6.1.3)
 *  - idempotent insert into the Telephony Provider, fail-open on failure
 *  - in-memory receive log for the M0 diagnostics screen
 *  - basic notification (full MessagingStyle set arrives with M1, spec 01 §11)
 *
 * Deliberately out of scope for M0 (documented, not silently missing):
 *  - UDH multipart reassembly across separate broadcasts (M1, spec 01 §6.1.2)
 *  - AI / Room / FTS / quarantine writes (M1+ / M3a, spec 01 §6.1.4-6)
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

        // Provider insert first (fail-open): an insert failure must never lose the SMS
        // and must never crash the receive path (spec 01 §6.1 delivery rules).
        val insertResult = runCatching {
            insertIntoProviderIfNotDuplicate(context, sender, body, timestamp, subscriptionId)
        }.onFailure { throwable ->
            // Masked logging only — no full message body or number in logs (spec 01 §15).
            Log.w(TAG, "Provider insert failed (receipt stays fail-open)", throwable)
        }.getOrDefault(InsertStatus.FAILED)

        ReceivedSmsLog.record(
            ReceivedSms(
                sender = sender,
                body = body,
                timestamp = timestamp,
                subscriptionId = subscriptionId,
                providerInserted = insertResult,
            ),
        )

        Notifications.notifyIncomingSms(context, sender, body, timestamp)
    }

    private fun insertIntoProviderIfNotDuplicate(
        context: Context,
        sender: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
    ): InsertStatus {
        com.pakat.app.provider.ProviderAccessAudit.record("SmsReceiver.providerInsert")
        val resolver = context.contentResolver
        if (isLikelyDuplicate(resolver, sender, body, timestamp)) {
            return InsertStatus.DUPLICATE
        }

        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, sender)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, timestamp)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            if (subscriptionId != INVALID_SUBSCRIPTION_ID) {
                put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
            }
        }

        val uri: Uri? = resolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        return if (uri != null) InsertStatus.INSERTED else InsertStatus.FAILED
    }

    /**
     * Conservative duplicate detection over the most recent Provider rows
     * (spec 01 §6.1.3): same sender + body within a short window. On any ambiguity
     * the row is treated as NOT a duplicate — an uncertain match must never
     * suppress a new message. Independent of Room by design (Room does not exist in M0).
     */
    private fun isLikelyDuplicate(
        resolver: android.content.ContentResolver,
        sender: String,
        body: String,
        timestamp: Long,
    ): Boolean {
        val selection = "${Telephony.Sms.ADDRESS}=? AND ${Telephony.Sms.TYPE}=?"
        val selectionArgs = arrayOf(sender, Telephony.Sms.MESSAGE_TYPE_INBOX.toString())

        val cursor = resolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            PROJECTION_BODY_AND_DATE,
            selection,
            selectionArgs,
            "${Telephony.Sms.DATE} DESC",
        ) ?: return false

        cursor.use {
            var checked = 0
            while (it.moveToNext() && checked < RECENT_ROW_SCAN_LIMIT) {
                checked++
                val rowBody = it.getString(0) ?: continue
                val rowDate = it.getLong(1)
                if (rowBody == body && abs(rowDate - timestamp) <= DUPLICATE_WINDOW_MS) {
                    return true
                }
            }
        }
        return false
    }

    private companion object {
        const val TAG = "PAKAT.SmsReceiver"

        /** PhoneConstants.SUBSCRIPTION_KEY — the extra SMS_DELIVER carries the sub id in. */
        const val EXTRA_SUBSCRIPTION_ID = "subscription"
        const val INVALID_SUBSCRIPTION_ID = -1

        const val RECENT_ROW_SCAN_LIMIT = 25
        const val DUPLICATE_WINDOW_MS = 10_000L

        val PROJECTION_BODY_AND_DATE = arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE)
    }
}
