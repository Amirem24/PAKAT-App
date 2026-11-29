package com.pakat.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pakat.app.work.ReconciliationWorker
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.reconcile.MetadataReconciler
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point and Hilt root (ADR-0005, spec 04 M1 item 1).
 *
 * Startup duties (spec 01 §6.1): open + verify the encrypted DB (failure
 * only degrades metadata features — SMS receive never depends on it), run
 * the mandatory startup Provider reconciliation scan, and keep a periodic
 * WorkManager reconciliation as the deferrable second path.
 */
@HiltAndroidApp
class PakatApplication : Application() {

    @Inject lateinit var dbSession: DbSession
    @Inject lateinit var metadataReconciler: MetadataReconciler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            dbSession.ensureOpen()
            metadataReconciler.reconcile()
        }
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            UNIQUE_RECONCILIATION_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReconciliationWorker>(6, TimeUnit.HOURS).build(),
        )
    }

    private companion object {
        const val UNIQUE_RECONCILIATION_WORK = "pakat-reconciliation"
    }
}
