package com.pakat.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DatabaseKeyManager
import com.pakat.core.data.db.DbHealthMonitor
import com.pakat.core.data.db.PakatDatabaseFactory
import com.pakat.core.domain.DbHealth
import java.io.File
import java.security.SecureRandom
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1 spike proof (spec 04 M1 item 3): the Room+SQLCipher stack opens with a
 * Keystore-wrapped random key, round-trips data, leaves **no plaintext** in
 * the DB/WAL files on disk, and fails closed under a wrong key.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedDbSpikeTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun cleanSlate() {
        context.deleteDatabase(SPIKE_DB)
        File(context.noBackupFilesDir, DatabaseKeyManager.WRAPPED_KEY_FILE).delete()
    }

    @Test
    fun encryptedRoundTrip_noPlaintextOnDisk() = runBlocking {
        val monitor = DbHealthMonitor()
        val db = PakatDatabaseFactory.openVerified(
            context, DatabaseKeyManager(context), monitor, SPIKE_DB,
        )
        assertEquals(DbHealth.HEALTHY, monitor.health.value)
        db.appSettingsDao().put(AppSettingsEntity("probe", MARKER))
        // Flush WAL frames into the main file before scanning the bytes
        // (wal_checkpoint returns a row, so it must go through query()).
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
            it.moveToFirst()
        }
        db.close()

        val dbFile = context.getDatabasePath(SPIKE_DB)
        assertTrue("DB file must exist", dbFile.exists())
        val markerBytes = MARKER.toByteArray(Charsets.UTF_8)
        for (suffix in listOf("", "-wal", "-shm")) {
            val f = File(dbFile.path + suffix)
            if (f.exists()) {
                assertFalse(
                    "plaintext marker leaked into ${f.name}",
                    containsSubarray(f.readBytes(), markerBytes),
                )
            }
        }
        assertTrue(
            "wrapped key must be stored",
            File(context.noBackupFilesDir, DatabaseKeyManager.WRAPPED_KEY_FILE).exists(),
        )

        // A fresh key manager (same Keystore) reopens and reads the value back.
        val monitor2 = DbHealthMonitor()
        val reopened = PakatDatabaseFactory.openVerified(
            context, DatabaseKeyManager(context), monitor2, SPIKE_DB,
        )
        assertEquals(DbHealth.HEALTHY, monitor2.health.value)
        assertEquals(MARKER, reopened.appSettingsDao().get("probe"))
        reopened.close()
    }

    @Test
    fun wrongKey_failsClosed() = runBlocking {
        val db = PakatDatabaseFactory.openVerified(
            context, DatabaseKeyManager(context), DbHealthMonitor(), SPIKE_DB,
        )
        db.appSettingsDao().put(AppSettingsEntity("probe", MARKER))
        db.close()

        val wrongKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val badDb = PakatDatabaseFactory.create(context, wrongKey, SPIKE_DB)
        val monitor = DbHealthMonitor()
        try {
            badDb.appSettingsDao().get("probe")
            fail("opening with a wrong key must fail")
        } catch (e: Exception) {
            monitor.onOpenFailed(e)
        } finally {
            runCatching { badDb.close() }
        }
        assertFalse(
            "wrong key must never map to HEALTHY",
            monitor.health.value == DbHealth.HEALTHY,
        )

        // The failed attempt must not have damaged the real DB.
        val good = PakatDatabaseFactory.openVerified(
            context, DatabaseKeyManager(context), DbHealthMonitor(), SPIKE_DB,
        )
        assertEquals(MARKER, good.appSettingsDao().get("probe"))
        good.close()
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

    private companion object {
        const val SPIKE_DB = "pakat-spike-test.db"
        const val MARKER = "PAKAT_SPIKE_متن_آزمایشی_789"
    }
}
