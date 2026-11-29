package com.pakat.core.telephony.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UdhParserTest {

    @Test
    fun `8-bit reference header parses`() {
        // UDHL=5, IEI 0x00 len 3: ref=0xAB, total=2, seq=1, then body bytes.
        val ud = byteArrayOf(0x05, 0x00, 0x03, 0xAB.toByte(), 0x02, 0x01, 0x48, 0x65)
        val info = UdhParser.parseConcat(ud)
        assertEquals(0xAB, info?.refNumber)
        assertEquals(2, info?.totalParts)
        assertEquals(1, info?.sequenceNumber)
    }

    @Test
    fun `16-bit reference header parses`() {
        // UDHL=6, IEI 0x08 len 4: ref=0x1234, total=3, seq=2.
        val ud = byteArrayOf(0x06, 0x08, 0x04, 0x12, 0x34, 0x03, 0x02, 0x41)
        val info = UdhParser.parseConcat(ud)
        assertEquals(0x1234, info?.refNumber)
        assertEquals(3, info?.totalParts)
        assertEquals(2, info?.sequenceNumber)
    }

    @Test
    fun `plain body bytes are not a header`() {
        // "Hello" in GSM septets packed loosely — first byte is not a sane UDHL walk.
        val ud = "Hello".toByteArray(Charsets.US_ASCII)
        assertNull(UdhParser.parseConcat(ud))
    }

    @Test
    fun `truncated header rejected`() {
        val ud = byteArrayOf(0x05, 0x00, 0x03, 0x01) // UDHL=5 but only 3 header bytes present
        assertNull(UdhParser.parseConcat(ud))
    }

    @Test
    fun `sequence beyond total rejected`() {
        val ud = byteArrayOf(0x05, 0x00, 0x03, 0x01, 0x02, 0x05) // seq=5 of total=2
        assertNull(UdhParser.parseConcat(ud))
    }

    @Test
    fun `null and empty rejected`() {
        assertNull(UdhParser.parseConcat(null))
        assertNull(UdhParser.parseConcat(ByteArray(0)))
    }
}
