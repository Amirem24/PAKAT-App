package com.pakat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The §4.2 membership matrix, as the baseline implements it:
 * mode (via the upstream auto-quarantine decision) × sender rule ×
 * manual state → effective location, plus list membership and the
 * badge rules.
 */
class MessageStateModelTest {

    private fun location(
        rule: SenderRule = SenderRule.NONE,
        manual: Boolean = false,
        auto: Boolean = false,
        archived: Boolean = false,
        trash: Boolean = false,
    ): MessageLocation = MessageStateModel.effectiveLocation(
        MessageStateFacts(
            senderRule = rule,
            manuallyQuarantined = manual,
            autoQuarantined = auto,
            threadArchived = archived,
            inTrash = trash,
        ),
    )

    @Test
    fun `default is the inbox in every mode`() {
        assertEquals(MessageLocation.INBOX, location())
        // Advisory never auto-quarantines; the fact simply stays false.
        assertEquals(MessageLocation.INBOX, location(auto = false))
    }

    @Test
    fun `protective auto-quarantine lands in quarantine`() {
        assertEquals(MessageLocation.QUARANTINE, location(auto = true))
    }

    @Test
    fun `manual quarantine holds in every mode`() {
        assertEquals(MessageLocation.QUARANTINE, location(manual = true))
        assertEquals(MessageLocation.QUARANTINE, location(manual = true, auto = true))
    }

    @Test
    fun `block beats manual and auto quarantine`() {
        assertEquals(
            MessageLocation.BLOCKED,
            location(rule = SenderRule.BLOCK, manual = true, auto = true),
        )
    }

    @Test
    fun `allow exempts from auto-quarantine but not from a manual quarantine`() {
        assertEquals(MessageLocation.INBOX, location(rule = SenderRule.ALLOW, auto = true))
        assertEquals(
            MessageLocation.QUARANTINE,
            location(rule = SenderRule.ALLOW, manual = true),
        )
    }

    @Test
    fun `trash beats everything`() {
        assertEquals(
            MessageLocation.TRASH,
            location(rule = SenderRule.BLOCK, manual = true, auto = true, trash = true),
        )
        assertEquals(MessageLocation.TRASH, location(trash = true))
    }

    @Test
    fun `archive hides the thread but quarantine outranks it`() {
        assertEquals(MessageLocation.ARCHIVE, location(archived = true))
        assertEquals(
            MessageLocation.QUARANTINE,
            location(archived = true, manual = true),
        )
        assertEquals(
            MessageLocation.QUARANTINE,
            location(archived = true, auto = true),
        )
    }

    @Test
    fun `All shows exactly the inbox`() {
        assertTrue(MessageStateModel.showsInAll(MessageLocation.INBOX))
        assertFalse(MessageStateModel.showsInAll(MessageLocation.QUARANTINE))
        assertFalse(MessageStateModel.showsInAll(MessageLocation.BLOCKED))
        assertFalse(MessageStateModel.showsInAll(MessageLocation.ARCHIVE))
        assertFalse(MessageStateModel.showsInAll(MessageLocation.TRASH))
    }

    @Test
    fun `category lists draw from the inbox only`() {
        assertTrue(MessageStateModel.showsInCategoryList(MessageLocation.INBOX))
        assertFalse(MessageStateModel.showsInCategoryList(MessageLocation.QUARANTINE))
    }

    @Test
    fun `search covers inbox and quarantine, never blocked or trash`() {
        assertTrue(MessageStateModel.showsInSearch(MessageLocation.INBOX))
        assertTrue(MessageStateModel.showsInSearch(MessageLocation.QUARANTINE))
        assertFalse(MessageStateModel.showsInSearch(MessageLocation.BLOCKED))
        assertFalse(MessageStateModel.showsInSearch(MessageLocation.TRASH))
    }

    @Test
    fun `badge rules - inbox counts unread, quarantine counts pending`() {
        assertEquals(3, MessageStateModel.inboxBadge(3))
        assertEquals(0, MessageStateModel.inboxBadge(-1))
        assertEquals(5, MessageStateModel.quarantineBadge(5))
        assertEquals(0, MessageStateModel.quarantineBadge(-2))
    }

    @Test
    fun `verdict categories map onto the spec category set`() {
        assertEquals(SpecCategory.PERSONAL, MessageCategory.PERSONAL.toSpecCategory())
        assertEquals(SpecCategory.TRANSACTIONS, MessageCategory.BANKING_OTP.toSpecCategory())
        assertEquals(SpecCategory.TRANSACTIONS, MessageCategory.SERVICE.toSpecCategory())
        assertEquals(SpecCategory.PROMOTIONS, MessageCategory.PROMOTION.toSpecCategory())
        assertEquals(SpecCategory.JUNK, MessageCategory.SCAM.toSpecCategory())
        assertEquals(SpecCategory.JUNK, MessageCategory.PHISHING.toSpecCategory())
        assertEquals(SpecCategory.UNKNOWN, MessageCategory.UNKNOWN.toSpecCategory())
    }
}
