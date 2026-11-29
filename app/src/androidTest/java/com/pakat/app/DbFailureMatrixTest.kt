package com.pakat.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.db.DatabaseKeyManager
import com.pakat.core.data.db.DbHealthMonitor
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageMetadataEntity
import com.pakat.core.data.reconcile.MetadataReconciler
import com.pakat.core.data.reconcile.ReconcileResult
import com.pakat.core.domain.DbHealth
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.telephony.data.TelephonyRepositoryImpl
import java.security.KeyStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * M1 failure matrix (spec 04 M1 item 4 + exit criteria; spec 01 §4.1.1/§6.1):
 *
 * - t1: the healthy path — a Provider message is registered by reconciliation
 *   exactly once (idempotent), as discovered-not-analyzed.
 * - t2: every unhealthy state is observable, closes the destructive gate,
 *   nulls DB access, and makes reconciliation skip with zero Room writes.
 * - t3: REAL key loss (Keystore alias deleted under a live wrapped blob)
 *   maps to KEY_UNAVAILABLE, and an SMS still lands in the Provider —
 *   receive is fail-open and independent of DB health.
 *
 * Runs last in the CI script: t3 destroys the wrapping key for the process.
 * Requires the Default SMS role (granted by PostRoleDiagnosticsTest earlier
 * in the same CI job) for the Provider inserts.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DbFailureMatrixTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val repository by lazy { TelephonyRepositoryImpl(context) }

    companion object {
        const val MATRIX_DB = "pakat-matrix-test.db"
        const val SENDER = "+989120000001"

        /**
         * Each CI class run reinstalls the app, which clears the role holder
         * granted by PostRoleDiagnosticsTest's run — grant it for this run.
         */
        @JvmStatic
        @org.junit.BeforeClass
        fun grantRole() {
            RoleShell.grantSmsRole()
        }
    }

    @Before
    fun cleanMatrixDb() {
        context.deleteDatabase(MATRIX_DB)
    }

    @Test
    fun t1_healthyPath_reconcileRegistersMetadataIdempotently() = runBlocking {
        val session = DbSession(context, DatabaseKeyManager(context), DbHealthMonitor(), MATRIX_DB)
        assertEquals(DbHealth.HEALTHY, session.ensureOpen())
        assertTrue(session.requireHealthyForDestructive())
        assertNotNull(session.databaseOrNull())

        val marker = "PAKAT_MATRIX_${System.nanoTime()}"
        val outcome = repository.insertReceivedSms(
            IncomingSms(SENDER, marker, System.currentTimeMillis(), null),
        )
        assertEquals(InsertOutcome.INSERTED, outcome)
        val providerId = repository.listRecentMessages(50)
            .firstOrNull { it.body == marker }?.providerId
        assertNotNull("inserted message must be readable from the Provider", providerId)

        val reconciler = MetadataReconciler(repository, session)
        val first = reconciler.reconcile()
        assertTrue(first is ReconcileResult.Completed)
        assertTrue((first as ReconcileResult.Completed).registered >= 1)

        val dao = session.databaseOrNull()!!.messageMetadataDao()
        val row = dao.get(providerId!!, MessageMetadataEntity.TRANSPORT_SMS)
        assertNotNull("reconciliation must register the Provider message", row)
        assertNull("fresh metadata is discovered, not analyzed", row!!.analyzedAtMillis)
        assertFalse(row.quarantined)

        val second = reconciler.reconcile()
        assertTrue(second is ReconcileResult.Completed)
        assertEquals(
            "reconciliation must be idempotent",
            0,
            (second as ReconcileResult.Completed).registered,
        )

        // §4.4 + M1 exit criterion: metadata stores NO message text — the
        // marker body must not appear in the DB/WAL/SHM bytes on disk.
        val db = session.databaseOrNull()!!
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
            it.moveToFirst()
        }
        db.close()
        val dbFile = context.getDatabasePath(MATRIX_DB)
        val markerBytes = marker.toByteArray(Charsets.UTF_8)
        for (suffix in listOf("", "-wal", "-shm")) {
            val f = java.io.File(dbFile.path + suffix)
            if (f.exists()) {
                assertFalse(
                    "message text leaked into ${f.name}",
                    containsSubarray(f.readBytes(), markerBytes),
                )
            }
        }
    }

    private fun containsSubarray(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }

    @Test
    fun t2_simulatedUnhealthyStates_gatesClosedAndReconcileSkips() = runBlocking {
        val unhealthy = listOf(
            DbHealth.UNAVAILABLE,
            DbHealth.KEY_UNAVAILABLE,
            DbHealth.INTEGRITY_FAILED,
            DbHealth.MIGRATION_FAILED,
        )
        for (state in unhealthy) {
            val monitor = DbHealthMonitor()
            val session = object : DbSession(
                context, DatabaseKeyManager(context), monitor, MATRIX_DB,
            ) {
                override suspend fun ensureOpen(): DbHealth {
                    monitor.forceState(state)
                    return state
                }
            }
            assertEquals(state, session.ensureOpen())
            assertEquals("state must be observable", state, session.health.value)
            assertNull("no DB handle while unhealthy", session.databaseOrNull())
            assertFalse(
                "destructive gate must be closed in $state",
                session.requireHealthyForDestructive(),
            )
            val result = MetadataReconciler(repository, session).reconcile()
            assertEquals(
                "reconciler must skip with zero Room writes in $state",
                ReconcileResult.SkippedUnhealthy(state),
                result,
            )
        }
    }

    @Test
    fun t3_keyLoss_realPath_receiveStillLandsInProvider() = runBlocking {
        // Real key loss: the wrapped blob stays on disk, its Keystore key dies.
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(DatabaseKeyManager.KEY_ALIAS)) {
            keyStore.deleteEntry(DatabaseKeyManager.KEY_ALIAS)
        }

        val session = DbSession(context, DatabaseKeyManager(context), DbHealthMonitor(), MATRIX_DB)
        assertEquals(
            "deleted Keystore key must map to KEY_UNAVAILABLE",
            DbHealth.KEY_UNAVAILABLE,
            session.ensureOpen(),
        )
        assertNull(session.databaseOrNull())
        assertFalse(session.requireHealthyForDestructive())

        // Receive is fail-open: the Provider path never touches the DB.
        val marker = "PAKAT_MATRIX_KEYLOSS_${System.nanoTime()}"
        val outcome = repository.insertReceivedSms(
            IncomingSms(SENDER, marker, System.currentTimeMillis(), null),
        )
        assertEquals(InsertOutcome.INSERTED, outcome)
        assertTrue(
            "message must be in the Provider despite the dead DB",
            repository.listRecentMessages(50).any { it.body == marker },
        )

        val result = MetadataReconciler(repository, session).reconcile()
        assertEquals(ReconcileResult.SkippedUnhealthy(DbHealth.KEY_UNAVAILABLE), result)
    }
}
