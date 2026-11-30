package com.pakat.app.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.reconcile.MetadataReconciler
import com.pakat.core.telephony.role.SmsRoleManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Owns WHEN reconciliation runs (spec 01 §6.1 triggers):
 *
 * - app start, and
 * - the moment the Default SMS role becomes held,
 *
 * plus the periodic WorkManager backstop. **Provider access is forbidden
 * before the role is held (spec 01 §5.1)** — the DB open is ours and always
 * allowed, but every Provider-touching pass is role-gated here, and the
 * worker re-checks the role itself in case it is revoked later.
 */
@Singleton
class ReconciliationCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val roleManager: SmsRoleManager,
    private val dbSession: DbSession,
    private val reconciler: MetadataReconciler,
    private val scheduledMessageRepository:
        com.pakat.core.domain.repository.ScheduledMessageRepository,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rolePassDone = AtomicBoolean(false)

    fun onAppStart() {
        scope.launch { dbSession.ensureOpen() }
        if (roleManager.isSmsRoleHeld) onRoleGranted()
    }

    /** Runs the post-role pass once per process; later calls are no-ops. */
    fun onRoleGranted() {
        if (!rolePassDone.compareAndSet(false, true)) return
        enqueuePeriodic()
        scope.launch {
            dbSession.ensureOpen()
            reconciler.reconcile()
        }
        // Search indexing rides the same trigger (§8): incremental and
        // idempotent, so this is a cheap no-op once the index is warm.
        SearchIndexWorker.enqueue(context)
        // Message analysis rides the same trigger (spec 02 §3):
        // verdicts are computed post-insert, never on the receive path.
        MessageAnalysisWorker.enqueue(context)
        // Scheduled sends requeue on the same trigger (§9): covers the
        // reboot backstop and role re-grant after a BLOCKED_ROLE wait,
        // and recomputes instants after a timezone change.
        scope.launch {
            ScheduledSendScheduler.requeueRequeueable(context, scheduledMessageRepository)
        }
    }

    private fun enqueuePeriodic() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_RECONCILIATION_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReconciliationWorker>(6, TimeUnit.HOURS).build(),
        )
    }

    private companion object {
        const val UNIQUE_RECONCILIATION_WORK = "pakat-reconciliation"
    }
}
