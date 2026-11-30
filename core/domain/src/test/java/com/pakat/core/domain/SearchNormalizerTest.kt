package com.pakat.core.domain

import com.pakat.core.domain.model.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Test

/** M2c step 1: normalization + MATCH construction (spec 04 M2c exit). */
class SearchNormalizerTest {

    @Test
    fun persianDigitsFoldToLatin() {
        assertEquals("123", SearchNormalizer.normalize("۱۲۳"))
    }

    @Test
    fun arabicDigitsFoldToLatin() {
        assertEquals("456", SearchNormalizer.normalize("٤٥٦"))
    }

    @Test
    fun arabicLettersFoldToPersian() {
        assertEquals("یکی", SearchNormalizer.normalize("يكى"))
        assertEquals("مه", SearchNormalizer.normalize("مة"))
    }

    @Test
    fun zwnjBecomesTokenBoundary() {
        assertEquals("می روم", SearchNormalizer.normalize("می‌روم"))
    }

    @Test
    fun matchQueryIsColumnScopedPrefixAnd() {
        assertEquals(
            "body:سلام* body:123*",
            SearchNormalizer.toMatchQuery("سلام ۱۲۳"),
        )
    }

    @Test
    fun matchQueryStripsFtsSyntax() {
        assertEquals("body:ab* body:x*", SearchNormalizer.toMatchQuery("a\"b* (x)"))
    }

    @Test
    fun blankQueryBuildsBlankMatch() {
        assertEquals("", SearchNormalizer.toMatchQuery("   "))
    }
}
