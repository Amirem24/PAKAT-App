package com.pakat.app.sms

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

/**
 * M0 send path (spec 01 §6.2 — M0 subset).
 *
 *  - divides the message with SmsManager.divideMessage (UCS-2 segmentation for Persian)
 *  - reports Sent when the radio accepts, and Delivered ONLY when a valid network
 *    delivery report arrives (product principle 12: send success is not delivery)
 *  - uses the device default subscription; the SIM picker lands with M2a
 *    (spec 01 §6.5 errata 1.3.1: getSmsManagerForSubscriptionId on API 31+;
 *    on API 30 there is no public per-subscription SmsManager, so the
 *    deprecated getDefault() is used — M0 only ever sends from the default SIM)
 *
 * Out of scope for M0 (documented): outgoing Provider row + status machine (M1),
 * per-conversation SIM override (M2a), retry queue with logical message id (M1).
 *
 * M0 simplicity contract: single flight — the diagnostics UI keeps at most one
 * send in progress, so fixed broadcast actions with one dynamic receiver per send
 * are sufficient. M1 replaces this with a durable queue.
 */
object SmsSender {

    sealed interface SendEvent {
        data object Sending : SendEvent
        data object Sent : SendEvent
        data object Delivered : SendEvent
        data class Failed(val reason: String) : SendEvent
    }

    private const val TAG = "PAKAT.SmsSender"
    private const val ACTION_SENT = "com.pakat.app.m0.SMS_SENT"
    private const val ACTION_DELIVERED = "com.pakat.app.m0.SMS_DELIVERED"
    private const val REQUEST_CODE_SENT = 2001
    private const val REQUEST_CODE_DELIVERED = 2002
    private const val RECEIVER_TIMEOUT_MS = 2 * 60 * 1000L

    /** Token for the receiver-timeout callback on the main handler. */
    private val TIMEOUT_TOKEN = Any()

    /** Guards the single-flight contract described above. */
    private val inFlight = AtomicBoolean(false)

    /** Sends [body] to [destination] on the default subscription. Events arrive on the main thread. */
    fun send(context: Context, destination: String, body: String, onEvent: (SendEvent) -> Unit) {
        if (!inFlight.compareAndSet(false, true)) {
            onEvent(SendEvent.Failed("another send is already in flight"))
            return
        }

        val appContext = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        val smsManager = defaultManager()
        val parts = smsManager.divideMessage(body)
        if (parts.isEmpty()) {
            inFlight.set(false)
            onEvent(SendEvent.Failed("empty message"))
            return
        }

        onEvent(SendEvent.Sending)

        val pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val sentIntent = Intent(ACTION_SENT).setPackage(appContext.packageName)
        val deliveredIntent = Intent(ACTION_DELIVERED).setPackage(appContext.packageName)
        val sentPi = PendingIntent.getBroadcast(appContext, REQUEST_CODE_SENT, sentIntent, pendingIntentFlags)
        val deliveredPi = PendingIntent.getBroadcast(appContext, REQUEST_CODE_DELIVERED, deliveredIntent, pendingIntentFlags)

        var sentReported = false
        val release = AtomicBoolean(false)
        var receiver: BroadcastReceiver? = null

        /** Idempotent teardown for this send flight. */
        fun finish() {
            if (release.compareAndSet(false, true)) {
                mainHandler.removeCallbacksAndMessages(TIMEOUT_TOKEN)
                receiver?.let { r ->
                    runCatching { appContext.unregisterReceiver(r) }
                        .onFailure { Log.d(TAG, "receiver already unregistered") }
                }
                inFlight.set(false)
            }
        }

        val flightReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    ACTION_SENT -> when (resultCode) {
                        Activity.RESULT_OK -> if (!sentReported) {
                            sentReported = true
                            onEvent(SendEvent.Sent)
                        }
                        else -> {
                            onEvent(SendEvent.Failed(failureReason(resultCode)))
                            finish()
                        }
                    }
                    ACTION_DELIVERED -> when (resultCode) {
                        // Valid network delivery report only (product principle 12).
                        Activity.RESULT_OK -> {
                            onEvent(SendEvent.Delivered)
                            finish()
                        }
                        else -> {
                            onEvent(SendEvent.Failed("delivery report: ${failureReason(resultCode)}"))
                            finish()
                        }
                    }
                }
            }
        }
        receiver = flightReceiver

        val filter = IntentFilter().apply {
            addAction(ACTION_SENT)
            addAction(ACTION_DELIVERED)
        }
        // PendingIntent broadcasts are dispatched with the creator app's identity,
        // so a not-exported receiver receives them.
        ContextCompat.registerReceiver(appContext, flightReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        // Safety net: if the network never reports back, release the single-flight slot.
        mainHandler.postAtTime(
            { finish() },
            TIMEOUT_TOKEN,
            SystemClock.uptimeMillis() + RECEIVER_TIMEOUT_MS,
        )

        runCatching {
            if (parts.size == 1) {
                smsManager.sendTextMessage(destination, null, body, sentPi, deliveredPi)
            } else {
                val sentPis = ArrayList<PendingIntent>(parts.size).apply { repeat(parts.size) { add(sentPi) } }
                val deliveredPis = ArrayList<PendingIntent>(parts.size).apply { repeat(parts.size) { add(deliveredPi) } }
                smsManager.sendMultipartTextMessage(destination, null, parts, sentPis, deliveredPis)
            }
        }.onFailure { throwable ->
            Log.w(TAG, "sendTextMessage threw", throwable)
            onEvent(SendEvent.Failed(throwable.message ?: throwable.javaClass.simpleName))
            finish()
        }
    }

    /**
     * Default-subscription SmsManager per spec 01 §6.5 (errata 1.3.1):
     * getSmsManagerForSubscriptionId on API 31+. On API 30 there is no public
     * per-subscription factory — SmsManager.getDefault() (deprecated in API 31)
     * covers the device default subscription, which is all M0 uses.
     */
    private fun defaultManager(): SmsManager {
        val subId = defaultSubscriptionId()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
        ) {
            SmsManager.getSmsManagerForSubscriptionId(subId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
    }

    private fun defaultSubscriptionId(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager.getDefaultSmsSubscriptionId()
        } else {
            SubscriptionManager.getDefaultSmsSubscriptionId()
        }

    private fun failureReason(resultCode: Int): String = when (resultCode) {
        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "generic failure"
        SmsManager.RESULT_ERROR_NO_SERVICE -> "no service"
        SmsManager.RESULT_ERROR_NULL_PDU -> "null PDU"
        SmsManager.RESULT_ERROR_RADIO_OFF -> "radio off"
        else -> "code $resultCode"
    }
}
