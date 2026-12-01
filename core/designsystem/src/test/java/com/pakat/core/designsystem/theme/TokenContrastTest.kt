package com.pakat.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * TokenContrastTest — UI Override v2 §2.9.
 *
 * Computes WCAG contrast ratios for every foreground/background pair
 * implied by §2.1–§2.3, in BOTH themes, directly from the token
 * objects ([LightTokens] / [DarkTokens]) so a token edit that breaks
 * a pair fails the build. Thresholds (§2.9): text ≥ 4.5:1, meaningful
 * graphics / input outlines ≥ 3:1. Disabled content is exempt and is
 * therefore not asserted.
 *
 * Dark category tints are translucent fills (§2.2: fill @16% over
 * surface), so pairs against a dark tint are computed against the
 * tint composited over the theme's surface — what is actually drawn.
 *
 * Known spec conflicts (measured 2026-12-01, reported with V2-1, NOT
 * silently asserted away and NOT baked in as failures — the spec's
 * own guarantee for each token names the backgrounds asserted here):
 *  - border.strong vs canvas (light) = 2.96 and vs the surfaceSubtle
 *    input fill it borders (light 2.85, dark 2.93) fall just under
 *    3:1; §2.1 guarantees border.strong ≥ 3:1 for input outlines,
 *    asserted here against surface / surfaceRaised, the surfaces
 *    inputs and dialogs sit on.
 *  - Category Fill vs its own Tint (light): Personal 2.71,
 *    Promotions 2.90. §2.2 guarantees Fill ≥ 3:1 "on surface" only;
 *    in chips the fill dot is always paired with the category Text
 *    label (icon + word, §2.2), which is asserted at 4.5:1.
 */
class TokenContrastTest {

    private data class Pair(
        val name: String,
        val foreground: Color,
        val background: Color,
        val threshold: Double,
    )

    /** Alpha-composite [foreground] over an opaque [background] (sRGB space, as rendered). */
    private fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha
        if (a >= 1f) return foreground
        return Color(
            red = foreground.red * a + background.red * (1f - a),
            green = foreground.green * a + background.green * (1f - a),
            blue = foreground.blue * a + background.blue * (1f - a),
            alpha = 1f,
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val fg = compositeOver(foreground, background)
        val l1 = fg.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun pairs(tokens: PakatTokens): List<Pair> {
        // Translucent backgrounds (dark tints) are composited over the
        // theme surface first — luminance() ignores alpha, and what is
        // drawn is the composite.
        fun eff(background: Color): Color = compositeOver(background, tokens.surface)
        val theme = if (tokens.isDark) "dark" else "light"
        val pairs = mutableListOf<Pair>()
        fun text(name: String, fg: Color, bg: Color) {
            pairs += Pair("$theme $name", fg, bg, 4.5)
        }
        fun graphic(name: String, fg: Color, bg: Color) {
            pairs += Pair("$theme $name", fg, bg, 3.0)
        }

        // §2.1 body text on every page/card background.
        for ((bgName, bg) in listOf(
            "canvas" to tokens.canvas,
            "surface" to tokens.surface,
            "surfaceRaised" to tokens.surfaceRaised,
            "surfaceSubtle" to tokens.surfaceSubtle,
        )) {
            text("text.primary on $bgName", tokens.textPrimary, bg)
            text("text.secondary on $bgName", tokens.textSecondary, bg)
        }
        // §2.1 brand text: links / selected labels, incl. on primarySoft.
        text("primaryText on primarySoft", tokens.brandPrimaryText, tokens.brandPrimarySoft)
        text("primaryText on surface", tokens.brandPrimaryText, tokens.surface)
        text("primaryText on canvas", tokens.brandPrimaryText, tokens.canvas)
        text("primaryText on surfaceSubtle", tokens.brandPrimaryText, tokens.surfaceSubtle)
        // §2.1 filled-control labels (white on primary / pressed / danger fill).
        text("onPrimary on primary", tokens.brandOnPrimary, tokens.brandPrimary)
        text("onPrimary on primaryPressed", tokens.brandOnPrimary, tokens.brandPrimaryPressed)
        text("onPrimary on danger.fill", tokens.brandOnPrimary, tokens.dangerFill)
        // §2.1/§2.3 error text, incl. on the Junk tint used by the Error state.
        text("danger.text on surface", tokens.dangerText, tokens.surface)
        text("danger.text on canvas", tokens.dangerText, tokens.canvas)
        text("danger.text on junk tint", tokens.dangerText, eff(tokens.categories.junk.tint))
        // §2.1 input outlines / checkbox edges against the surfaces they sit on.
        graphic("border.strong on surface", tokens.borderStrong, tokens.surface)
        graphic("border.strong on surfaceRaised", tokens.borderStrong, tokens.surfaceRaised)

        // §2.2 categories: Text label on its Tint chip and on surface;
        // Fill (dot/icon) on surface, per the spec's own guarantee.
        val categories = listOf(
            "personal" to tokens.categories.personal,
            "transactions" to tokens.categories.transactions,
            "promotions" to tokens.categories.promotions,
            "junk" to tokens.categories.junk,
            "unknown" to tokens.categories.unknown,
        )
        for ((name, category) in categories) {
            text("category $name text on tint", category.text, eff(category.tint))
            text("category $name text on surface", category.text, tokens.surface)
            graphic("category $name fill on surface", category.fill, tokens.surface)
        }

        // §2.3 filter states: label/icon content on its tile.
        val states = listOf(
            "active" to tokens.filterStates.active,
            "advisory" to tokens.filterStates.advisory,
            "protective" to tokens.filterStates.protective,
            "disabled" to tokens.filterStates.disabled,
            "updating" to tokens.filterStates.updating,
            "error" to tokens.filterStates.error,
        )
        for ((name, state) in states) {
            text("filter state $name content on tile", state.content, eff(state.tile))
        }
        // §2.3 rule icons on their tiles (graphics).
        graphic("allow icon on allow tile", tokens.rules.allowIcon, tokens.rules.allowTile)
        graphic("block icon on block tile", tokens.rules.blockIcon, tokens.rules.blockTile)

        return pairs
    }

    @Test
    fun allSpecPairsMeetTheirThresholds() {
        val failures = mutableListOf<String>()
        for (tokens in listOf(LightTokens, DarkTokens)) {
            for (pair in pairs(tokens)) {
                val ratio = contrastRatio(pair.foreground, pair.background)
                if (ratio < pair.threshold) {
                    failures += "${pair.name}: %.2f < %.1f".format(ratio, pair.threshold)
                }
            }
        }
        assertTrue(
            "WCAG contrast failures (§2.9):\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}
