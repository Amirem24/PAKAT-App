package com.pakat.core.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressMatchTest {

    @Test
    fun `international and national formats of the same number match`() {
        assertTrue(AddressMatch.matches("+989121234567", "09121234567"))
        assertTrue(AddressMatch.matches("989121234567", "+98 912 123 4567"))
        assertTrue(AddressMatch.matches("09121234567", "09121234567"))
    }

    @Test
    fun `different numbers do not match`() {
        assertFalse(AddressMatch.matches("+989121234567", "09127654321"))
        assertFalse(AddressMatch.matches("09121234567", "+989351234567"))
    }

    @Test
    fun `short codes match exactly only`() {
        assertTrue(AddressMatch.matches("983770700000", "983770700000"))
        assertFalse(AddressMatch.matches("700000", "700001"))
        assertFalse(AddressMatch.matches("12345", "9812345"))
    }

    @Test
    fun `non numeric senders fall back to exact text`() {
        assertTrue(AddressMatch.matches("Irancell", "Irancell"))
        assertFalse(AddressMatch.matches("Irancell", "MCI"))
    }
}
