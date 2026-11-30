package com.pakat.app.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.ScheduledMessageState
import com.pakat.core.domain.model.ScheduledSendTime
import com.pakat.core.domain.repository.ScheduledMessageRepository
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Owns the WorkManager side of scheduled sends (§9). One unique job per
 * scheduled message; the row in the encrypted DB is the durable record
 * and this is only its trigger — WorkManager itself also persists jobs
 * across reboots, and the role-grant requeue below is the backstop that
 * additionally restores the wall-clock intent after a timezone change.
 *
 * Timing is minute-precision by design: WorkManager's tolerant window
 * is the delivery mechanism (exact alarms are restricted on modern
 * Android and unnecessary for a scheduled SMS).
 */
object ScheduledSendScheduler {

    fun enqueue(context: Context, message: ScheduledMessage) {
        val delayMillis = (message.sendAtMillis - System.currentTimeMillis())
            .coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ScheduledSendWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ScheduledSendWorker.KEY_ID to message.id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(message.id),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context, id: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(id))
    }

    /**
     * Boot / role-grant requeue (§9): every PENDING or role-blocked row
     * gets its instant recomputed from the stored wall time in the
     * CURRENT zone (a timezone change preserves the wall-clock intent),
     * role-blocked rows return to PENDING, and a fresh job is queued.
     * SIM-blocked and failed rows are the user's to resolve — untouched.
     */
    suspend fun requeueRequeueable(
        context: Context,
        repository: ScheduledMessageRepository,
    ) {
        val zoneId = ZoneId.systemDefault().id
        repository.listRequeueable().forEach { message ->
            val recomputed = ScheduledSendTime.recomputeInZone(message.wallTimeIso, zoneId)
            repository.updateSendAt(message.id, recomputed, zoneId)
            if (message.state == ScheduledMessageState.BLOCKED_ROLE) {
                repository.updateState(message.id, ScheduledMessageState.PENDING)
            }
            enqueue(
                context,
                message.copy(sendAtMillis = recomputed, zoneId = zoneId),
            )
        }
    }

    private fun uniqueName(id: Long) = "pakat-scheduled-$id"
}
