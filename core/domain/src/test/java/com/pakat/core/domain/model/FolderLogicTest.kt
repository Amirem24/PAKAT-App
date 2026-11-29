package com.pakat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderLogicTest {

    private fun conversation(
        addresses: List<String>,
        snippet: String = "",
        hasUnread: Boolean = false,
        pinned: Boolean = false,
    ) = Conversation(
        summary = ConversationSummary(
            threadId = 1,
            addresses = addresses,
            snippet = snippet,
            timestampMillis = 0,
            messageCount = 1,
            hasUnread = hasUnread,
        ),
        pinned = pinned,
    )

    @Test
    fun `quarantine wins over every other category`() {
        val c = conversation(listOf("+989121234567"), snippet = "سلام")
        assertEquals(
            ConversationCategory.SPAM_QUARANTINE,
            ConversationCategorizer.categorize(c, hasQuarantinedMessages = true),
        )
    }

    @Test
    fun `a person number is personal even when the snippet sells something`() {
        val c = conversation(listOf("09121234567"), snippet = "تخفیف ویژه فقط امروز")
        assertEquals(
            ConversationCategory.PERSONAL,
            ConversationCategorizer.categorize(c, hasQuarantinedMessages = false),
        )
    }

    @Test
    fun `service sender with an OTP snippet is banking`() {
        val c = conversation(listOf("BankMelli"), snippet = "رمز یکبار مصرف شما 1234 است")
        assertEquals(
            ConversationCategory.BANKING_OTP,
            ConversationCategorizer.categorize(c, hasQuarantinedMessages = false),
        )
    }

    @Test
    fun `service sender with a promo snippet is promotions`() {
        val c = conversation(listOf("Irancell"), snippet = "جشنواره فروش با 50% تخفیف")
        assertEquals(
            ConversationCategory.PROMOTIONS,
            ConversationCategorizer.categorize(c, hasQuarantinedMessages = false),
        )
    }

    @Test
    fun `service sender without keywords is service`() {
        val c = conversation(listOf("9890001234"), snippet = "بسته شما فعال شد")
        assertEquals(
            ConversationCategory.SERVICE,
            ConversationCategorizer.categorize(c, hasQuarantinedMessages = false),
        )
    }

    @Test
    fun `smart sender rule matches any address case-insensitively`() {
        val folder = Folder(1, "Bank", SmartRule.SenderContains("bank"))
        assertTrue(SmartFolderMatcher.matches(folder, conversation(listOf("BankMelli"))))
        assertFalse(SmartFolderMatcher.matches(folder, conversation(listOf("Irancell"))))
    }

    @Test
    fun `smart snippet rule matches the latest snippet`() {
        val folder = Folder(2, "Codes", SmartRule.SnippetContains("کد"))
        assertTrue(SmartFolderMatcher.matches(folder, conversation(listOf("X"), snippet = "کد شما 42")))
        assertFalse(SmartFolderMatcher.matches(folder, conversation(listOf("X"), snippet = "سلام")))
    }

    @Test
    fun `custom folders never match by rule`() {
        val folder = Folder(3, "Manual")
        assertFalse(SmartFolderMatcher.matches(folder, conversation(listOf("X"))))
    }

    @Test
    fun `combined filters keep only what they name`() {
        val unread = conversation(listOf("a"), hasUnread = true)
        val pinned = conversation(listOf("b"), pinned = true)
        val plain = conversation(listOf("c"))
        val all = listOf(unread, pinned, plain)
        assertEquals(all, CombinedFilter.apply(CombinedFilter.ALL, all))
        assertEquals(listOf(unread), CombinedFilter.apply(CombinedFilter.UNREAD, all))
        assertEquals(listOf(pinned), CombinedFilter.apply(CombinedFilter.PINNED, all))
    }

    @Test
    fun `inbox mode parses stored values and defaults to classic`() {
        assertEquals(InboxMode.CATEGORIZED, InboxMode.fromStored("CATEGORIZED"))
        assertEquals(InboxMode.CLASSIC, InboxMode.fromStored(null))
        assertEquals(InboxMode.CLASSIC, InboxMode.fromStored("nonsense"))
    }
}
