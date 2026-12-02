package com.pakat.core.data

import com.pakat.core.data.repository.SearchQueryBuilder
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #114: the filtered-search SQL shape and argument binding. */
class SearchQueryBuilderTest {

    @Test
    fun `unfiltered search is match plus limit only`() {
        val query = SearchQueryBuilder.build("body:سلام*", SearchFilters(), 50)
        assertTrue(query.sql.contains("message_fts MATCH ?"))
        assertFalse(query.sql.contains("aiCategory"))
        assertFalse(query.sql.contains("pinned"))
        assertEquals(2, query.argCount)
    }

    @Test
    fun `every filter lands in sql and args in order`() {
        val filters = SearchFilters(
            fromMillis = 1000L,
            toMillis = 2000L,
            hasLink = true,
            category = MessageCategory.PROMOTION,
            pinnedOnly = true,
        )
        val query = SearchQueryBuilder.build("body:x*", filters, 25)
        assertTrue(query.sql.contains("CAST(message_fts.timestampMillis AS INTEGER) >= ?"))
        assertTrue(query.sql.contains("CAST(message_fts.timestampMillis AS INTEGER) <= ?"))
        assertTrue(query.sql.contains("bodyOriginal LIKE '%http%'"))
        assertTrue(query.sql.contains("m.aiCategory = ?"))
        assertTrue(query.sql.contains("t.pinned = 1"))
        // match, from, to, category, limit
        assertEquals(5, query.argCount)
    }
}
