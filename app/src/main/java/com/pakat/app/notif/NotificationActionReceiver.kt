package com.pakat.app.notif

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import com.pakat.app.R
import androidx.core.app.RemoteInput
import com.pakat.core.telephony.di.TelephonyEntryPoint
import com.pakat.core.telephony.sms.SmsSender
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles conversation-notification actions (spec 01 §11.2):
 *
 * - Mark as read → Provider update through [com.pakat.core.domain.repository.TelephonyRepository]
 *   (never a direct ContentResolver call from UI-layer code, §4.3), then the
 *   conversation notification is cancelled.
 * - Quick reply → the standard send path ([SmsSender], with its explicit-SIM
 *   resolution and sent/delivered callbacks); on Sent, the reply is appended
 *   to the notification's MessagingStyle.
 *
 * Masked logging only — reply text and numbers never reach the log (§15).
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sender = intent.getStringExtra(Notifications.EXTRA_SENDER) ?: return
        val appContext = context.applicationContext
        when (intent.action) {
            Notifications.ACTION_MARK_READ -> {
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    TelephonyEntryPoint::class.java,
                )
                val pending = goAsync()
                actionScope.launch {
                    try {
                        entryPoint.telephonyRepository().markConversationRead(sender)
                        Notifications.cancelConversation(appContext, sender)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Notifications.ACTION_COPY_CODE -> {
                val code = intent.getStringExtra(Notifications.EXTRA_CODE) ?: return
                val clipboard = appContext.getSystemService(ClipboardManager::class.java)
                    ?: return
                clipboard.setPrimaryClip(ClipData.newPlainText("otp", code))
                // Android 13+ shows its own copy confirmation; older
                // versions get a toast so the tap never feels dead.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.otp_copied),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            Notifications.ACTION_REPLY -> {
                val reply = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(Notifications.REMOTE_INPUT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (reply.isEmpty()) return
                SmsSender.send(appContext, sender, reply, subscriptionId = null) { event ->
                    when (event) {
                        SmsSender.SendEvent.Sent -> Notifications.notifyReplySent(
                            appContext, sender, reply, System.currentTimeMillis(),
                        )
                        is SmsSender.SendEvent.Failed ->
                            Log.w(TAG, "quick reply failed: ${event.reason}")
                        else -> Unit
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "PAKAT.NotifAction"
        val actionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
