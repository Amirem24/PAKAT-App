package com.pakat.core.domain.model

/** One Provider SMS row as the search indexer consumes it (§8). */
data class IndexableMessage(
    val providerId: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long,
)

/** One search result: the original (display) body, not the normalized one. */
data class SearchHit(
    val providerId: Long,
    val transport: String,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long,
)

/**
 * Issue #114: the filter set for global search (spec 01 §8). Every
 * field is optional; an all-default instance is an unfiltered search.
 * Filters the index cannot honestly support (SIM, media — the index
 * holds SMS text only) are deliberately absent rather than faked.
 */
data class SearchFilters(
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val hasLink: Boolean = false,
    val category: MessageCategory? = null,
    val pinnedOnly: Boolean = false,
)

/**
 * Persian-aware text normalization for search (spec 04 M2c exit:
 * search must pass with Persian/Arabic/Latin digits and ZWNJ). Applied
 * identically at index time and query time:
 *
 * - Arabic-Indic (٠-٩) and Persian (۰-۹) digits fold to Latin 0-9.
 * - Arabic ي / ك / ى / ة fold to Persian ی / ک / ی / ه.
 * - ZWNJ and ZWJ become spaces (token boundaries), tatweel is dropped.
 * - Latin letters lowercase; whitespace collapses.
 *
 * Pure and unit-tested.
 */
object SearchNormalizer {

    fun normalize(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '٠'..'٩' -> out.append('0' + (ch - '٠'))
                in '۰'..'۹' -> out.append('0' + (ch - '۰'))
                'ي' -> out.append('ی')
                'ك' -> out.append('ک')
                'ى' -> out.append('ی')
                'ة' -> out.append('ه')
                '‌', '‍' -> out.append(' ')
                'ـ' -> Unit
                else -> out.append(ch.lowercaseChar())
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Builds an FTS4 MATCH expression scoped to the normalized `body`
     * column: every query token becomes a prefix term, terms are ANDed
     * (FTS4 default for space-separated terms). Tokens are reduced to
     * letters/digits first, so user input can never inject FTS syntax.
     */
    fun toMatchQuery(rawQuery: String): String {
        val tokens = normalize(rawQuery)
            .split(' ')
            .map { token -> token.filter { it.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
        return tokens.joinToString(" ") { "body:$it*" }
    }
}
