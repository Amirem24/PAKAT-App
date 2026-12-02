package com.pakat.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.db.DatabaseKeyManager
import com.pakat.core.data.db.DbHealthMonitor
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageMetadataEntity
import com.pakat.core.data.db.ThreadMetadataEntity
import com.pakat.core.data.repository.SearchIndexRepositoryImpl
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.SearchFilters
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

    /**
     * Issue #114: the §8 filters run inside the index query — date
     * bounds, link presence, AI category (verdict-store join) and
     * pinned threads (thread-overlay join).
     */
    @Test
    fun filteredSearchAppliesDateLinkCategoryAndPinned() = runBlocking {
        val session = DbSession(context, DatabaseKeyManager(context), DbHealthMonitor(), FTS_DB)
        assertEquals(DbHealth.HEALTHY, session.ensureOpen())
        val database = session.awaitDatabase()!!

        val telephony = TelephonyRepositoryImpl(context)
        val now = System.currentTimeMillis()
        telephony.insertReceivedSms(
            IncomingSms(SENDER, "جستجو لینک http://example.com", now, null),
        )
        // A different sender => a different thread, so the pinned
        // filter (a per-thread overlay) can tell the two apart.
        telephony.insertReceivedSms(
            IncomingSms("+989120000088", "جستجو ساده بدون لینک", now, null),
        )
        val index = SearchIndexRepositoryImpl(session, telephony)
        index.syncNewMessages()
        val all = index.search("جستجو", SearchFilters(), limit = 10)
        assertEquals(2, all.size)
        val linkHit = all.first { it.body.contains("http") }
        val plainHit = all.first { !it.body.contains("http") }

        // Link filter keeps only the message carrying a URL.
        val linked = index.search("جستجو", SearchFilters(hasLink = true), limit = 10)
        assertEquals(listOf(linkHit.providerId), linked.map { it.providerId })

        // A future lower bound excludes everything; a past one keeps both.
        val future = index.search(
            "جستجو", SearchFilters(fromMillis = now + 60_000), limit = 10,
        )
        assertTrue(future.isEmpty())
        val past = index.search(
            "جستجو", SearchFilters(fromMillis = now - 60_000), limit = 10,
        )
        assertEquals(2, past.size)

        // Category filter via the verdict store.
        database.messageMetadataDao().insertIfAbsent(
            MessageMetadataEntity(
                providerId = plainHit.providerId,
                transportType = "SMS",
                aiCategory = MessageCategory.PROMOTION.name,
                discoveredAtMillis = now,
                threadId = plainHit.threadId,
            ),
        )
        val promoted = index.search(
            "جستجو", SearchFilters(category = MessageCategory.PROMOTION), limit = 10,
        )
        assertEquals(listOf(plainHit.providerId), promoted.map { it.providerId })

        // Pinned filter via the thread overlay.
        database.threadMetadataDao().insertIfAbsent(
            ThreadMetadataEntity(threadId = linkHit.threadId, pinned = true),
        )
        val pinned = index.search(
            "جستجو", SearchFilters(pinnedOnly = true), limit = 10,
        )
        assertEquals(listOf(linkHit.providerId), pinned.map { it.providerId })
    }
}
