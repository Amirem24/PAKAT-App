package com.pakat.core.data.reconcile

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageMetadataEntity
import com.pakat.core.domain.DbHealth
import com.pakat.core.domain.repository.TelephonyRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Outcome of one reconciliation pass. */
sealed interface ReconcileResult {
    /** DB not healthy: zero Room writes were attempted (spec 01 §6.1). */
    data class SkippedUnhealthy(val health: DbHealth) : ReconcileResult

    /** [registered] Provider messages got a fresh (analysis-pending) metadata row. */
    data class Completed(val scanned: Int, val registered: Int) : ReconcileResult
}

/**
 * Idempotent Provider → Room reconciliation (spec 01 §6.1): finds Provider
 * messages that have no metadata row and registers them as
 * discovered-but-not-analyzed (effective verdict `Unknown` until M3a runs
 * the analysis). Runs at app startup, after DB recovery, and via a
 * deferrable WorkManager job — the Provider scan is the mandatory backstop,
 * so a lost job can never lose a message.
 *
 * While the DB is unhealthy this performs NO Room access at all.
 */
@Singleton
class MetadataReconciler @Inject constructor(
    private val telephonyRepository: TelephonyRepository,
    private val dbSession: DbSession,
) {

    suspend fun reconcile(limit: Int = DEFAULT_SCAN_LIMIT): ReconcileResult {
        if (dbSession.ensureOpen() != DbHealth.HEALTHY) {
            return ReconcileResult.SkippedUnhealthy(dbSession.health.value)
        }
        val db = dbSession.databaseOrNull()
            ?: return ReconcileResult.SkippedUnhealthy(dbSession.health.value)
        val dao = db.messageMetadataDao()

        val known = dao.providerIds(MessageMetadataEntity.TRANSPORT_SMS).toHashSet()
        val recent = telephonyRepository.listRecentMessages(limit)
        val now = System.currentTimeMillis()
        var registered = 0
        for (message in recent) {
            if (message.providerId in known) continue
            val rowId = dao.insertIfAbsent(
                MessageMetadataEntity(
                    providerId = message.providerId,
                    transportType = MessageMetadataEntity.TRANSPORT_SMS,
                    discoveredAtMillis = now,
                ),
            )
            if (rowId != -1L) registered++
        }
        return ReconcileResult.Completed(scanned = recent.size, registered = registered)
    }

    companion object {
        /** Bounded scan window per pass; the next pass continues the coverage. */
        const val DEFAULT_SCAN_LIMIT = 500
    }
}
