package com.pakat.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pakat.core.data.di.DataEntryPoint
import dagger.hilt.android.EntryPointAccessors

/**
 * Incremental FTS indexing pass (spec 01 §8): scans the Provider and
 * adds whatever the encrypted index is missing. Unique + KEEP, so
 * repeated triggers (startup, role grant, search screen) collapse into
 * one pass; a cancelled or failed pass leaves the remainder for the
 * next trigger — resume is the same code path, with no duplicates
 * (the sync diffs by Provider id).
 */
class SearchIndexWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Same defense in depth as ReconciliationWorker: no role, no
        // Provider access (§5.1).
        val telephonyEntryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            com.pakat.core.telephony.di.TelephonyEntryPoint::class.java,
        )
        if (!telephonyEntryPoint.smsRoleManager().isSmsRoleHeld) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            DataEntryPoint::class.java,
        )
        entryPoint.searchIndexRepository().syncNewMessages()
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "pakat-search-index"

        fun enqueue(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<SearchIndexWorker>().build(),
            )
        }
    }
}
