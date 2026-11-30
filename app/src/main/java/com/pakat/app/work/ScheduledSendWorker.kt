package com.pakat.app.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pakat.app.R
import com.pakat.core.data.di.DataEntryPoint
import com.pakat.core.domain.model.ScheduledMessageState
import com.pakat.core.telephony.di.TelephonyEntryPoint
import com.pakat.core.telephony.sms.SmsSender
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Fires one scheduled SMS (§9). Defined behaviours:
 *
 * - the row is gone (cancelled) → nothing to do;
 * - SIM-blocked / failed rows never refire on their own — the user
 *   resolves them in the thread;
 * - the SMS role is not held at fire time → the row stays, marked
 *   BLOCKED_ROLE, and the user is told; it fires from the role-grant
 *   requeue once PAKAT is the default SMS app again. Another app never
 *   sends it;
 * - the stored SIM is gone → BLOCKED_SIM + user told (the composer rule:
 *   never silently switch SIMs);
 * - otherwise the standard [SmsSender] path sends it, the sent row is
 *   recorded in the Provider, and the schedule row is deleted. A send
 *   failure marks the row FAILED with the reason — visible in the
 *   thread, never silently retried.
 */
class ScheduledSendWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1)
        if (id <= 0) return Result.success()

        val dataEntryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            DataEntryPoint::class.java,
        )
        val repository = dataEntryPoint.scheduledMessageRepository()
        val message = repository.get(id) ?: return Result.success()
        if (message.state == ScheduledMessageState.BLOCKED_SIM ||
            message.state == ScheduledMessageState.FAILED
        ) {
            return Result.success()
        }

        val telephonyEntryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            TelephonyEntryPoint::class.java,
        )
        if (!telephonyEntryPoint.smsRoleManager().isSmsRoleHeld) {
            repository.updateState(id, ScheduledMessageState.BLOCKED_ROLE)
            notifyUser(R.string.scheduled_blocked_role)
            return Result.success()
        }

        val telephony = telephonyEntryPoint.telephonyRepository()
        val storedSim = message.subscriptionId
        if (storedSim != null) {
            val simStillThere = telephony.activeSubscriptions()
                .any { it.subscriptionId == storedSim }
            if (!simStillThere) {
                repository.updateState(id, ScheduledMessageState.BLOCKED_SIM)
                notifyUser(R.string.scheduled_blocked_sim)
                return Result.success()
            }
        }

        val destination = message.recipients.firstOrNull() ?: run {
            repository.delete(id)
            return Result.success()
        }
        val event = sendAwaiting(destination, message.body, storedSim)
        return when (event) {
            is SmsSender.SendEvent.Sent -> {
                telephony.insertSentSms(destination, message.body, storedSim)
                repository.delete(id)
                Result.success()
            }
            is SmsSender.SendEvent.Failed -> {
                repository.updateState(id, ScheduledMessageState.FAILED, event.reason)
                notifyUser(R.string.scheduled_failed)
                Result.success()
            }
            else -> Result.success()
        }
    }

    /** Bridges the callback-style [SmsSender] into a single awaited event. */
    private suspend fun sendAwaiting(
        destination: String,
        body: String,
        subscriptionId: Int?,
    ): SmsSender.SendEvent = suspendCancellableCoroutine { continuation ->
        val resumed = AtomicBoolean(false)
        SmsSender.send(applicationContext, destination, body, subscriptionId) { event ->
            when (event) {
                is SmsSender.SendEvent.Sent, is SmsSender.SendEvent.Failed -> {
                    if (resumed.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resume(event)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun notifyUser(textRes: Int) {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
            ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE,
                applicationContext.getString(R.string.notif_channel_service),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.app_name))
            .setContentText(applicationContext.getString(textRes))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(NOTIFICATION_ID_BASE + inputData.getLong(KEY_ID, 0).toInt(), notification)
        }
    }

    companion object {
        const val KEY_ID = "scheduled_id"
        private const val CHANNEL_SERVICE = "pakat_service"
        private const val NOTIFICATION_ID_BASE = 500_000
    }
}
