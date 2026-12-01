package com.pakat.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Spacing, shape and elevation tokens — UI Override v2 §2.6–§2.8.
 * (Squircle shapes themselves land with the designsystem module in
 * V2-3; until then PakatShapes carries the same radii as
 * RoundedCornerShape, the §2.7-sanctioned fallback.)
 */

/** Base unit 4dp; the full scale (§2.6). */
object PakatSpacing {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s10 = 40.dp
    val s12 = 48.dp
    val s16 = 64.dp

    /** Gap between groups (§2.6). */
    val groupGap = 24.dp

    /** Group label to its container (§2.6). */
    val labelToContainer = 8.dp

    /** Row-card padding (§2.6). */
    val cardPadding = 16.dp

    /** Hero / form-card padding (§2.6). */
    val heroPadding = 20.dp
}

/** Tier A pages and Settings centre at this max width (§2.6). */
val PakatContentMaxWidth = 640.dp

/** Page horizontal padding by window width (§2.6). */
@Composable
fun pakatPagePadding(): Dp {
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        width < 600 -> 20.dp
        width < 840 -> 24.dp
        else -> 32.dp
    }
}

/** Exact radius table (§2.7). Nested radius = outer − padding, min 8dp. */
object PakatShapeTokens {
    val heroCard = 24.dp
    val formCard = 24.dp
    val standardCard = 20.dp
    val listBandTop = 20.dp
    val input = 16.dp
    val selectableRow = 16.dp
    val button = 16.dp
    val segmentedTrack = 14.dp
    val segmentedIndicator = 11.dp
    val iconTile = 10.dp
    val iconTileLarge = 14.dp
    val fab = 18.dp
    val bubble = 20.dp
    val bubbleGrouped = 6.dp
    val sheetTop = 24.dp
    val dialog = 28.dp
    val snackbar = 14.dp

    fun nested(outer: Dp, padding: Dp): Dp =
        maxOf(8.dp, outer - padding)
}

/**
 * Elevation tokens (§2.8). Light: e1 2dp / e2 4dp / e3 8dp shadows
 * in #20212A. Dark: no shadows at all — surfaces step up via
 * `surface`/`surfaceRaised` plus a 1dp border.subtle; components
 * read [PakatTokens.isDark] and use 0.dp + border there. On API < 28
 * the same border fallback replaces the shadow.
 */
object PakatElevation {
    val e0 = 0.dp
    val e1 = 2.dp
    val e2 = 4.dp
    val e3 = 8.dp
}
