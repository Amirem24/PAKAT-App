package com.pakat.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.db.DatabaseKeyManager
import com.pakat.core.data.db.DbHealthMonitor
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.repository.SearchIndexRepositoryImpl
import com.pakat.core.domain.DbHealth
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.telephony.data.TelephonyRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M2c step 1 spike + proof: FTS4 works inside the SQLCipher database
 * (the sqlcipher-android SQLite build must carry FTS), the incremental
 * sync indexes Provider rows exactly once, and Persian text is found
 * by a Latin-digit query after normalization. Runs before
 * DbFailureMatrixTest (which destroys the wrapping key last).
 */
@RunWith(AndroidJUnit4::class)
class FtsIndexTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    companion object {
        const val FTS_DB = "pakat-fts-test.db"
        const val SENDER = "+989120000099"
        const val BODY = "سلام ۱۲۳ تست جستجو پاکت"

        @JvmStatic
        @org.junit.BeforeClass
        fun grantRole() {
            RoleShell.grantSmsRole()
        }
    }

    @Before
    fun cleanDb() {
        context.deleteDatabase(FTS_DB)
    }

    @Test
    fun ftsSyncAndSearchInsideEncryptedDb() = runBlocking {
        val session = DbSession(context, DatabaseKeyManager(context), DbHealthMonitor(), FTS_DB)
        assertEquals(DbHealth.HEALTHY, session.ensureOpen())

        val telephony = TelephonyRepositoryImpl(context)
        telephony.insertReceivedSms(
            IncomingSms(
                sender = SENDER,
                body = BODY,
                timestampMillis = System.currentTimeMillis(),
                subscriptionId = null,
            ),
        )

        val index = SearchIndexRepositoryImpl(session, telephony)
        val added = index.syncNewMessages()
        assertTrue("first sync must index the inserted message", added >= 1)

        // Persian digits in the body are found by a Latin-digit query.
        val byDigits = index.search("123", limit = 10)
        assertTrue(byDigits.any { it.body == BODY })

        // And by a Persian word.
        val byWord = index.search("جستجو", limit = 10)
        assertEquals(1, byWord.count { it.body == BODY })

        // Incremental: a second pass adds nothing and duplicates nothing.
        assertEquals(0, index.syncNewMessages())
        assertEquals(1, index.search("جستجو", limit = 10).count { it.body == BODY })
    }
}
