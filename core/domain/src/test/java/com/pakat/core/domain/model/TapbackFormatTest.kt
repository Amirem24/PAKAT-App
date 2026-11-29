package com.pakat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapbackFormatTest {

    @Test
    fun `format produces the known tapback shape`() {
        assertEquals(
            """Loved "سلام"""",
            TapbackFormat.format(TapbackVerb.LOVED, "سلام"),
        )
        assertEquals(
            """Laughed at "ok"""",
            TapbackFormat.format(TapbackVerb.LAUGHED, "ok"),
        )
    }

    @Test
    fun `parse round-trips every verb`() {
        TapbackVerb.entries.forEach { verb ->
            val text = TapbackFormat.format(verb, "متن پیام")
            assertEquals(verb to "متن پیام", TapbackFormat.parse(text))
        }
    }

    @Test
    fun `ordinary texts never parse as reactions`() {
        assertNull(TapbackFormat.parse("سلام خوبی؟"))
        assertNull(TapbackFormat.parse("Loved it!"))
        assertNull(TapbackFormat.parse("""Someone said "hi" """))
        assertNull(TapbackFormat.parse(""))
    }

    @Test
    fun `emoji maps to its verb and back`() {
        TapbackVerb.entries.forEach { verb ->
            assertEquals(verb, TapbackVerb.forEmoji(verb.emoji))
        }
        assertNull(TapbackVerb.forEmoji("🔥"))
    }
}
