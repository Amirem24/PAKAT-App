package com.pakat.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pakat.core.data.di.DataEntryPoint
import com.pakat.core.data.reconcile.ReconcileResult
import dagger.hilt.android.EntryPointAccessors

/**
 * Deferrable reconciliation pass (spec 01 §6.1.7: WorkManager is for
 * recovery/reconciliation, never the immediate notification path). The
 * mandatory backstop is the startup Provider scan in [com.pakat.app.PakatApplication];
 * this worker only adds periodic coverage.
 */
class ReconciliationWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Defense in depth: if the role was revoked after this job was
        // enqueued, the Provider must not be touched at all (spec 01 §5.1).
        val telephonyEntryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            com.pakat.core.telephony.di.TelephonyEntryPoint::class.java,
        )
        if (!telephonyEntryPoint.smsRoleManager().isSmsRoleHeld) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            DataEntryPoint::class.java,
        )
        return when (entryPoint.metadataReconciler().reconcile()) {
            is ReconcileResult.Completed -> Result.success()
            // DB unhealthy is not a worker failure: messages stay safe in the
            // Provider and a later pass (or the startup scan) reconciles them.
            is ReconcileResult.SkippedUnhealthy -> Result.success()
        }
    }
}
