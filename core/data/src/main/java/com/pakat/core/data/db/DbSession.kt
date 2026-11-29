package com.pakat.core.data.db

import android.content.Context
import com.pakat.core.domain.DbHealth
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the single [PakatDatabase] instance and its health lifecycle
 * (spec 01 §4.1.1, §6.1 DB-unhealthy rules).
 *
 * Contract:
 * - [ensureOpen] is idempotent and never throws: any open/verify failure is
 *   mapped onto [health] and returned. The receive path never waits on this —
 *   SMS delivery is independent of DB health by construction (the receiver
 *   performs no Room access at all).
 * - [databaseOrNull] is non-null ONLY in [DbHealth.HEALTHY].
 * - [requireHealthyForDestructive] is the fail-closed gate every destructive
 *   or irreversible operation must pass (quarantine apply, Trash commit,
 *   Provider mutations): while unhealthy they are blocked with zero side
 *   effects.
 */
@Singleton
class DbSession @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keyManager: DatabaseKeyManager,
    private val monitor: DbHealthMonitor,
) {

    val health: StateFlow<DbHealth> = monitor.health

    private val openMutex = Mutex()
    @Volatile private var database: PakatDatabase? = null

    /** Opens + verifies the DB once; returns the resulting health state. */
    suspend fun ensureOpen(): DbHealth {
        if (health.value == DbHealth.HEALTHY && database != null) return DbHealth.HEALTHY
        return openMutex.withLock {
            if (health.value == DbHealth.HEALTHY && database != null) {
                return DbHealth.HEALTHY
            }
            database = try {
                PakatDatabaseFactory.openVerified(context, keyManager, monitor)
            } catch (t: Throwable) {
                null // openVerified already recorded the mapped health state
            }
            health.value
        }
    }

    /** Closes any open instance and re-runs the verified open (recovery path). */
    suspend fun retryOpen(): DbHealth {
        openMutex.withLock {
            runCatching { database?.close() }
            database = null
        }
        return ensureOpen()
    }

    fun databaseOrNull(): PakatDatabase? =
        if (health.value == DbHealth.HEALTHY) database else null

    /** Fail-closed gate for destructive operations (spec 01 §4.1.1). */
    fun requireHealthyForDestructive(): Boolean = health.value == DbHealth.HEALTHY
}
