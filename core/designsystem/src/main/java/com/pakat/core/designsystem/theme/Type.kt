package com.pakat.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pakat.core.designsystem.R
import java.util.Locale

/**
 * Typography — UI Override v2 §2.5.
 *
 * Vazirmatn (variable, SIL OFL 1.1 — license text bundled at
 * assets/licenses/vazirmatn-OFL.txt, surfaced under About →
 * Open-source licenses) for Persian and Latin. Coverage verified at
 * integration: Latin + Persian digits, ZWNJ, گ/پ/چ/ژ all present;
 * the wght axis spans 100–900, so each scale weight below is a real
 * variation setting, not a synthesis.
 *
 * Script rules (§2.5): letter-spacing is 0 everywhere (negative
 * tracking breaks Persian cursive joining; Title.Large's Latin-only
 * −0.3sp is not applied — a static style cannot be script-aware).
 * Persian body lines add +2sp line height, applied when the default
 * locale is fa. Font scaling follows the system to 200%; the
 * Title.Large 1.5× clamp is applied by the large-title header
 * component (V2-4), not here.
 */
@OptIn(ExperimentalTextApi::class)
private fun vazirmatn(weight: Int) = Font(
    resId = R.font.vazirmatn,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val VazirmatnFamily = FontFamily(
    vazirmatn(400),
    vazirmatn(500),
    vazirmatn(600),
    vazirmatn(700),
    vazirmatn(800),
)

private val faBoostSp =
    if (Locale.getDefault().language == "fa") 2f else 0f

/** The exact 12-style scale (§2.5 table), named as the spec names them,
 * built on a caller-chosen family (the Appearance font setting). */
class PakatTypeScale(family: FontFamily) {
    val TitleLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(800),
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp,
    )
    val TitleMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(700),
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    )
    val TitleSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(700),
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    )
    val Heading = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(600),
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    )
    val RowTitle = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(500),
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )
    val BodyLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(400),
        fontSize = 16.sp,
        lineHeight = (24f + faBoostSp).sp,
        letterSpacing = 0.sp,
    )
    val Body = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(400),
        fontSize = 15.sp,
        lineHeight = (22f + faBoostSp).sp,
        letterSpacing = 0.sp,
    )
    val BodySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(400),
        fontSize = 14.sp,
        lineHeight = (20f + faBoostSp).sp,
        letterSpacing = 0.sp,
    )
    val Button = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(600),
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    val Chip = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(500),
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )
    val GroupLabel = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(600),
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )
    val Caption = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(500),
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    )
}

/**
 * Material 3 slots mapped onto the §2.5 scale so existing screens
 * pick the new type up before their V2-8/V2-9 reworks:
 * headline* = page/sheet titles, titleLarge = card headings,
 * titleMedium = row titles, titleSmall = group labels,
 * body* = body ramp, labelLarge = buttons, labelMedium = chips,
 * labelSmall = captions (12sp is the app minimum, §2.5).
 */
/** The default scale instance (Vazirmatn) — kept for call sites that
 * reference PakatType.* directly. */
val PakatType = PakatTypeScale(VazirmatnFamily)

/** Builds the Material 3 typography mapping on [family]. */
fun pakatTypography(family: FontFamily): Typography {
    val type = PakatTypeScale(family)
    return Typography(
        headlineLarge = type.TitleLarge,
        headlineMedium = type.TitleMedium,
        headlineSmall = type.TitleSmall,
        titleLarge = type.Heading,
        titleMedium = type.RowTitle,
        titleSmall = type.GroupLabel,
        bodyLarge = type.BodyLarge,
        bodyMedium = type.Body,
        bodySmall = type.BodySmall,
        labelLarge = type.Button,
        labelMedium = type.Chip,
        labelSmall = type.Caption,
    )
}

val Typography = pakatTypography(VazirmatnFamily)
