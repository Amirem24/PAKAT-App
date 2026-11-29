package com.pakat.core.telephony.sms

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
 *  - sends from an explicit subscription: the caller's SIM choice when given,
 *    otherwise the device default SMS subscription (spec 01 §6.5 errata 1.3.1:
 *    getSmsManagerForSubscriptionId on API 31+; on API 30 there is no public
 *    per-subscription SmsManager, so the deprecated getDefault() is used).
 *    The product SIM picker lands with M2a; the diagnostics screen's minimal
 *    picker exists because a dual-SIM device with no default SIM set cannot
 *    send at all without an in-app choice (device session #2, 2026-11-29)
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

    /** Platform extra on failed sent PendingIntents: radio-specific error code. */
    private const val EXTRA_ERROR_CODE = "errorCode"
    private const val RECEIVER_TIMEOUT_MS = 2 * 60 * 1000L

    /** Token for the receiver-timeout callback on the main handler. */
    private val TIMEOUT_TOKEN = Any()

    /** Guards the single-flight contract described above. */
    private val inFlight = AtomicBoolean(false)

    /**
     * Sends [body] to [destination]. Events arrive on the main thread.
     *
     * [subscriptionId] is the SIM the user picked in the UI; when null, the
     * subscription is resolved (default SMS subscription, else the single
     * active one). An SMS app must never depend on a system-wide default SIM:
     * inside SmsManager, a persisted send whose subscription cannot be
     * resolved fails with RESULT_NO_DEFAULT_SMS_APP (32) before reaching the
     * radio (AOSP SmsManager.resolveSubscriptionForOperation), so on a
     * dual-SIM device with "always ask" set, only an explicit in-app SIM
     * choice can send at all. The product SIM picker lands with M2a
     * (spec 01 §6.5); the M0 diagnostics screen carries a minimal one so the
     * M0 send gate is testable on dual-SIM devices.
     */
    fun send(
        context: Context,
        destination: String,
        body: String,
        subscriptionId: Int? = null,
        onEvent: (SendEvent) -> Unit,
    ) {
        if (!inFlight.compareAndSet(false, true)) {
            onEvent(SendEvent.Failed("another send is already in flight"))
            return
        }

        val appContext = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())

        // Resolve the send subscription BEFORE touching SmsManager (see above:
        // an unresolved subscription is exactly what produced code 32 in M0
        // device session #1 — the message never reached the radio).
        val resolvedSubscriptionId = subscriptionId
            ?.takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
            ?: resolveSmsSubscriptionId(appContext)
        if (resolvedSubscriptionId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            inFlight.set(false)
            onEvent(
                SendEvent.Failed(
                    "no SMS subscription selected — pick a SIM above " +
                        "(this device has no default SMS SIM)",
                ),
            )
            return
        }
        val smsManager = managerFor(resolvedSubscriptionId)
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
                            // For generic / RIL failures the platform may attach a
                            // radio-specific "errorCode" extra — keep it for diagnosis.
                            val suffix = if (intent.hasExtra(EXTRA_ERROR_CODE)) {
                                " (radio errorCode ${intent.getIntExtra(EXTRA_ERROR_CODE, 0)})"
                            } else {
                                ""
                            }
                            onEvent(SendEvent.Failed(failureReason(resultCode) + suffix))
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
                            // A delivery resultCode is a TP-Status value from the
                            // status-report PDU, NOT an SmsManager RESULT_* code —
                            // it must never be mapped through failureReason().
                            onEvent(SendEvent.Failed("delivery report status: code $resultCode"))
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
     * SmsManager for an already-resolved [subscriptionId] (spec 01 §6.5,
     * errata 1.3.1): getSmsManagerForSubscriptionId on API 31+. On API 30 there
     * is no public per-subscription factory — SmsManager.getDefault()
     * (deprecated in API 31) covers the device default subscription, which is
     * the subscription that was resolved, so the fallback stays consistent.
     */
    private fun managerFor(subscriptionId: Int): SmsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

    /**
     * Resolves the one subscription M0 may send from (spec 01 §6.5: the default
     * SMS subscription). When the user never set a default, a single active
     * subscription is unambiguous and is used; on a dual-SIM device with no
     * default ("always ask") this stays INVALID and the caller fails fast —
     * guessing a SIM would be worse than not sending.
     */
    private fun resolveSmsSubscriptionId(context: Context): Int {
        val defaultId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager.getDefaultSmsSubscriptionId()
        } else {
            SubscriptionManager.getDefaultSmsSubscriptionId()
        }
        if (defaultId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) return defaultId

        val active = runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
        }.getOrNull().orEmpty()
        return if (active.size == 1) {
            active.first().subscriptionId
        } else {
            SubscriptionManager.INVALID_SUBSCRIPTION_ID
        }
    }

    /**
     * Human-readable names for the documented SmsManager RESULT_* sent-result
     * codes. Every code the platform can deliver to the sent PendingIntent must
     * land here — an unmapped raw "code N" was misread in M0 device session #1
     * as an undocumented OEM/radio error, when 32 is in fact the documented
     * RESULT_NO_DEFAULT_SMS_APP. (These constants are compile-time inlined, so
     * referencing codes added after API 30 is safe on minSdk 30.)
     */
    private fun failureReason(resultCode: Int): String = when (resultCode) {
        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "generic failure"
        SmsManager.RESULT_ERROR_RADIO_OFF -> "radio off"
        SmsManager.RESULT_ERROR_NULL_PDU -> "null PDU"
        SmsManager.RESULT_ERROR_NO_SERVICE -> "no service"
        SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "limit exceeded"
        SmsManager.RESULT_ERROR_FDN_CHECK_FAILURE -> "FDN check failure"
        SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED -> "short code not allowed"
        SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED -> "short code never allowed"
        SmsManager.RESULT_RADIO_NOT_AVAILABLE -> "radio not available"
        SmsManager.RESULT_NETWORK_REJECT -> "network reject"
        SmsManager.RESULT_INVALID_ARGUMENTS -> "invalid arguments"
        SmsManager.RESULT_INVALID_STATE -> "invalid state"
        SmsManager.RESULT_NO_MEMORY -> "no memory"
        SmsManager.RESULT_INVALID_SMS_FORMAT -> "invalid SMS format"
        SmsManager.RESULT_SYSTEM_ERROR -> "system error"
        SmsManager.RESULT_MODEM_ERROR -> "modem error"
        SmsManager.RESULT_NETWORK_ERROR -> "network error"
        SmsManager.RESULT_ENCODING_ERROR -> "encoding error"
        SmsManager.RESULT_INVALID_SMSC_ADDRESS -> "invalid SMSC address"
        SmsManager.RESULT_OPERATION_NOT_ALLOWED -> "operation not allowed"
        SmsManager.RESULT_INTERNAL_ERROR -> "internal error"
        SmsManager.RESULT_NO_RESOURCES -> "no resources"
        SmsManager.RESULT_CANCELLED -> "cancelled"
        SmsManager.RESULT_REQUEST_NOT_SUPPORTED -> "request not supported"
        SmsManager.RESULT_NO_BLUETOOTH_SERVICE -> "no Bluetooth service"
        SmsManager.RESULT_INVALID_BLUETOOTH_ADDRESS -> "invalid Bluetooth address"
        SmsManager.RESULT_BLUETOOTH_DISCONNECTED -> "Bluetooth disconnected"
        SmsManager.RESULT_UNEXPECTED_EVENT_STOP_SENDING -> "unexpected event: sending stopped"
        SmsManager.RESULT_SMS_BLOCKED_DURING_EMERGENCY -> "SMS blocked during emergency"
        SmsManager.RESULT_SMS_SEND_RETRY_FAILED -> "SMS send retry failed"
        SmsManager.RESULT_REMOTE_EXCEPTION -> "remote exception in telephony"
        SmsManager.RESULT_NO_DEFAULT_SMS_APP ->
            "no default SMS app / no default SMS subscription (RESULT_NO_DEFAULT_SMS_APP)"
        else -> "code $resultCode"
    }
}
