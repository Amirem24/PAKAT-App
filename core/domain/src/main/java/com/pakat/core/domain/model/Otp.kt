package com.pakat.core.domain.model

/**
 * Conservative one-time-code extraction (spec 04 M2c item 6) — a text
 * feature only: it powers a copy affordance, never a verdict (the AI
 * advisory layer is M3a). A false negative costs the user nothing; a
 * false positive puts a wrong "copy code" button on a message, so the
 * rules err towards silence:
 *
 * - the body is normalised first (Persian/Arabic digits fold to Latin,
 *   ي/ك fold, ZWNJ becomes a space — via [SearchNormalizer]);
 * - a code candidate is a standalone run of 4–8 digits, not glued to
 *   other digits or to date/amount separators (`/`, `.`, `,`);
 * - a strong OTP keyword ("کد تایید", "رمز یکبار مصرف", "verification
 *   code", "otp", …) must appear, and the returned candidate is the
 *   one nearest to it (within [MAX_KEYWORD_DISTANCE] chars, uniquely);
 * - with only a weak keyword ("کد", "رمز", "code") there must be
 *   exactly one candidate in the whole body;
 * - with no keyword at all, there is no code.
 */
object OtpDetector {

    // A separator only disqualifies when it sits BETWEEN digits
    // (dates 1403/09/15, amounts 50,000) — a code ending a sentence
    // ("...is 483920.") is the most normal shape there is.
    private val CANDIDATE =
        Regex("""(?<![0-9])(?<![0-9][,./])(\d{4,8})(?![0-9])(?![,./][0-9])""")

    private val STRONG_KEYWORDS = listOf(
        "کد تایید",
        "کد ورود",
        "کد امنیتی",
        "کد فعال سازی",
        "رمز یکبار مصرف",
        "رمز یکبارمصرف",
        "رمز پویا",
        "verification code",
        "security code",
        "one-time",
        "one time password",
        "passcode",
        "otp",
    )

    private val WEAK_KEYWORDS = listOf("کد", "رمز", "code")

    private const val MAX_KEYWORD_DISTANCE = 40

    fun extractCode(body: String): String? {
        val normalized = SearchNormalizer.normalize(body)
        val candidates = CANDIDATE.findAll(normalized)
            .map { it.groupValues[1] to it.range.first }
            .distinctBy { it.first }
            .toList()
        if (candidates.isEmpty()) return null

        val strongPositions = STRONG_KEYWORDS.flatMap { keyword ->
            generateSequence(normalized.indexOf(keyword)) { previous ->
                if (previous < 0) null else normalized.indexOf(keyword, previous + 1)
            }.takeWhile { it >= 0 }.toList()
        }
        if (strongPositions.isNotEmpty()) {
            val near = candidates.mapNotNull { (code, position) ->
                val distance = strongPositions.minOf { kotlin.math.abs(it - position) }
                if (distance <= MAX_KEYWORD_DISTANCE) code to distance else null
            }
            if (near.isEmpty()) return null
            val best = near.minOf { it.second }
            val winners = near.filter { it.second == best }
            return if (winners.size == 1) winners.single().first else null
        }

        val hasWeakKeyword = WEAK_KEYWORDS.any { normalized.contains(it) }
        if (hasWeakKeyword && candidates.size == 1) return candidates.single().first
        return null
    }

    /**
     * True when a strong OTP keyword is present (the §4.3
     * HIGH_CONFIDENCE context half; the code half is [extractCode]).
     */
    fun hasStrongContext(body: String): Boolean {
        val normalized = SearchNormalizer.normalize(body)
        return STRONG_KEYWORDS.any { normalized.contains(it) }
    }
}
