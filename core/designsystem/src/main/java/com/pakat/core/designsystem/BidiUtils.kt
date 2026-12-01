package com.pakat.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Bidirectional-text and digit helpers — UI Override v2 §2.5/§10.3.
 *
 * One shared place for the two rules the spec repeats everywhere:
 * UI numbers render in Persian digits under the fa locale, while
 * received data (sender numbers, OTP codes, rule values) renders
 * exactly as received — Latin digits inside an LTR isolate so the
 * surrounding RTL text cannot reorder it.
 */
object BidiUtils {
    private const val LRI = "⁦" // LEFT-TO-RIGHT ISOLATE
    private const val PDI = "⁩" // POP DIRECTIONAL ISOLATE

    private val persianDigits = charArrayOf(
        '۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹',
    )

    /** ASCII digits → Persian digits; every other char untouched. */
    fun toPersianDigits(text: String): String {
        if (text.none { it in '0'..'9' }) return text
        val out = StringBuilder(text.length)
        for (c in text) {
            out.append(if (c in '0'..'9') persianDigits[c - '0'] else c)
        }
        return out.toString()
    }

    /** Persian digits → ASCII digits (for parsing, never display). */
    fun toLatinDigits(text: String): String {
        val out = StringBuilder(text.length)
        for (c in text) {
            val idx = persianDigits.indexOf(c)
            out.append(if (idx >= 0) ('0' + idx) else c)
        }
        return out.toString()
    }

    /** UI number: Persian digits iff [persian], else unchanged. */
    fun uiNumber(text: String, persian: Boolean): String =
        if (persian) toPersianDigits(text) else text

    /** Wrap received data so RTL context cannot reorder it. */
    fun isolateLtr(text: String): String = "$LRI$text$PDI"
}

/** True when the current configuration's first locale is Persian. */
@Composable
fun isPersianLocale(): Boolean =
    LocalConfiguration.current.locales.get(0)?.language == "fa"

/** A UI number rendered per §2.5 for the current locale. */
@Composable
fun uiNumber(text: String): String =
    BidiUtils.uiNumber(text, persian = isPersianLocale())
