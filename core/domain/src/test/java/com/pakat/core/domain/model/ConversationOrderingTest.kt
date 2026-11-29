package com.pakat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationOrderingTest {

    private fun conversation(
        threadId: Long,
        timestamp: Long,
        pinned: Boolean = false,
        archived: Boolean = false,
    ) = Conversation(
        summary = ConversationSummary(
            threadId = threadId,
            addresses = listOf("addr$threadId"),
            snippet = "",
            timestampMillis = timestamp,
            messageCount = 1,
            hasUnread = false,
        ),
        pinned = pinned,
        archived = archived,
    )

    @Test
    fun `inbox puts pinned first, newest first inside groups, archived excluded`() {
        val result = ConversationOrdering.inbox(
            listOf(
                conversation(1, timestamp = 100),
                conversation(2, timestamp = 50, pinned = true),
                conversation(3, timestamp = 300),
                conversation(4, timestamp = 400, pinned = true),
                conversation(5, timestamp = 500, archived = true),
            ),
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), result.map { it.threadId })
    }

    @Test
    fun `archived view holds only archived, newest first`() {
        val result = ConversationOrdering.archived(
            listOf(
                conversation(1, timestamp = 100),
                conversation(2, timestamp = 500, archived = true),
                conversation(3, timestamp = 300, archived = true),
            ),
        )
        assertEquals(listOf(2L, 3L), result.map { it.threadId })
    }

    @Test
    fun `display title prefers the custom title`() {
        val titled = conversation(1, 1).copy(customTitle = "بانک")
        assertEquals("بانک", titled.displayTitle)
        assertEquals("addr1", conversation(1, 1).displayTitle)
    }
}
