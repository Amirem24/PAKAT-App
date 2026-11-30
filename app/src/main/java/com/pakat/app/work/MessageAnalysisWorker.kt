package com.pakat.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pakat.core.data.aicore.MessageAnalysisRepository
import com.pakat.core.data.di.DataEntryPoint
import dagger.hilt.android.EntryPointAccessors

/**
 * One analysis pass (spec 02 §3): verdicts for the newest
 * not-yet-analysed messages. Unique + KEEP like the other passes; if
 * a full batch was stored there may be more history waiting, so the
 * worker re-enqueues itself once (REPLACE after completion is safe —
 * the pass is idempotent and skips analysed rows).
 */
class MessageAnalysisWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val telephonyEntryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            com.pakat.core.telephony.di.TelephonyEntryPoint::class.java,
        )
        if (!telephonyEntryPoint.smsRoleManager().isSmsRoleHeld) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            DataEntryPoint::class.java,
        )
        val stored = runCatching {
            entryPoint.messageAnalysisRepository().analyzePending()
        }.getOrDefault(0)
        if (stored >= MessageAnalysisRepository.DEFAULT_BATCH) {
            enqueue(applicationContext, replace = true)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "pakat-message-analysis"

        fun enqueue(context: Context, replace: Boolean = false) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK,
                if (replace) {
                    ExistingWorkPolicy.REPLACE
                } else {
                    ExistingWorkPolicy.KEEP
                },
                OneTimeWorkRequestBuilder<MessageAnalysisWorker>().build(),
            )
        }
    }
}
