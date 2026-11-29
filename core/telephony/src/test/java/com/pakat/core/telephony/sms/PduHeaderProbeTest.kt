package com.pakat.core.telephony.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PduHeaderProbeTest {

    private fun pdu(smscLength: Int, firstOctet: Int): ByteArray {
        val bytes = ByteArray(1 + smscLength + 3)
        bytes[0] = smscLength.toByte()
        bytes[1 + smscLength] = firstOctet.toByte()
        return bytes
    }

    @Test
    fun `UDHI set is detected`() {
        assertEquals(true, PduHeaderProbe.hasUserDataHeader(pdu(0, 0x44), "3gpp"))
        assertEquals(true, PduHeaderProbe.hasUserDataHeader(pdu(7, 0x40), "3gpp"))
    }

    @Test
    fun `UDHI clear is detected`() {
        assertEquals(false, PduHeaderProbe.hasUserDataHeader(pdu(0, 0x04), "3gpp"))
        assertEquals(false, PduHeaderProbe.hasUserDataHeader(pdu(3, 0x00), "3gpp"))
    }

    @Test
    fun `non-3gpp and malformed inputs return null`() {
        assertNull(PduHeaderProbe.hasUserDataHeader(pdu(0, 0x44), "3gpp2"))
        assertNull(PduHeaderProbe.hasUserDataHeader(null, "3gpp"))
        assertNull(PduHeaderProbe.hasUserDataHeader(byteArrayOf(0x05), "3gpp"))
        assertNull(PduHeaderProbe.hasUserDataHeader(ByteArray(0), "3gpp"))
    }
}
