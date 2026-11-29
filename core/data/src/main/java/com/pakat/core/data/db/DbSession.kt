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
open class DbSession @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keyManager: DatabaseKeyManager,
    private val monitor: DbHealthMonitor,
) {

    /** Test seam: the failure matrix drives sessions against a throwaway DB. */
    constructor(
        context: Context,
        keyManager: DatabaseKeyManager,
        monitor: DbHealthMonitor,
        databaseName: String,
    ) : this(context, keyManager, monitor) {
        this.databaseName = databaseName
    }

    private var databaseName: String = PakatDatabaseFactory.DATABASE_NAME

    val health: StateFlow<DbHealth> = monitor.health

    private val openMutex = Mutex()
    @Volatile private var database: PakatDatabase? = null

    /** Opens + verifies the DB once; returns the resulting health state. */
    open suspend fun ensureOpen(): DbHealth {
        if (health.value == DbHealth.HEALTHY && database != null) return DbHealth.HEALTHY
        return openMutex.withLock {
            if (health.value == DbHealth.HEALTHY && database != null) {
                return DbHealth.HEALTHY
            }
            database = try {
                PakatDatabaseFactory.openVerified(context, keyManager, monitor, databaseName)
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

    /**
     * [ensureOpen] + [databaseOrNull], for callers that need the DB if it
     * can be opened at all. `databaseOrNull` alone races the cold start:
     * before the first open completes it returns null, and callers read
     * "empty" state that is really "not open yet" — seen on device as the
     * conversation list briefly losing its pin/archive overlays on every
     * cold start, then snapping back once the DB was warm. Idempotent;
     * once HEALTHY this is a fast path.
     */
    suspend fun awaitDatabase(): PakatDatabase? {
        ensureOpen()
        return databaseOrNull()
    }

    /** Fail-closed gate for destructive operations (spec 01 §4.1.1). */
    fun requireHealthyForDestructive(): Boolean = health.value == DbHealth.HEALTHY
}
