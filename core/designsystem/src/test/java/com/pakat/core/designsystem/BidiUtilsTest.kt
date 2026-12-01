package com.pakat.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** §2.5 digit + isolate rules. */
class BidiUtilsTest {
    @Test
    fun `ascii digits become persian`() {
        assertEquals("۰۹۱۲ ۳۴۵", BidiUtils.toPersianDigits("0912 345"))
    }

    @Test
    fun `non digits untouched`() {
        assertEquals("بانک ملت", BidiUtils.toPersianDigits("بانک ملت"))
    }

    @Test
    fun `persian digits parse back to latin`() {
        assertEquals("482916", BidiUtils.toLatinDigits("۴۸۲۹۱۶"))
    }

    @Test
    fun `ui number respects the persian flag`() {
        assertEquals("۱۲", BidiUtils.uiNumber("12", persian = true))
        assertEquals("12", BidiUtils.uiNumber("12", persian = false))
    }

    @Test
    fun `ltr isolate wraps received data`() {
        val wrapped = BidiUtils.isolateLtr("+989120000000")
        assertTrue(wrapped.startsWith("⁦"))
        assertTrue(wrapped.endsWith("⁩"))
        assertTrue(wrapped.contains("+989120000000"))
    }
}
