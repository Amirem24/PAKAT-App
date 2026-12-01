package com.pakat.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Canvas gradient levels — UI Override v2 §2.4.
 *
 * Gradients live only on the canvas layer behind content. They are
 * built once inside [drawWithCache] (rebuilt only when the size or the
 * tokens change), never animated, and are fixed to the top of the
 * screen: apply this modifier OUTSIDE (before) any scroll modifier so
 * the drawing does not scroll with the content.
 *
 * Level assignment (§2.4 table): Inbox/Contacts/category lists =
 * [Header] over solid canvas, Conversation = [None], Settings =
 * [Soft], Smart Filter / Rules / Test / Privacy / Onboarding =
 * [Aurora]. The Header level also covers the "None" screens' solid
 * canvas outside its 120dp band.
 */
enum class PakatGradientLevel {
    None,
    Header,
    Soft,
    Aurora,
}

@Composable
fun Modifier.pakatCanvas(level: PakatGradientLevel): Modifier {
    val tokens = LocalPakatTokens.current
    return drawWithCache {
        val canvasColor = tokens.canvas
        val headerHeightPx = 120.dp.toPx()
        val softHeightPx = 240.dp.toPx()
        val auroraHeightPx = minOf(size.height * 0.55f, 480.dp.toPx())
        val glowRadiusPx = 360.dp.toPx()
        val headerBrush = Brush.verticalGradient(
            colors = listOf(GradientLilac.copy(alpha = 0.45f), Color.Transparent),
            startY = 0f,
            endY = headerHeightPx,
        )
        val softBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to GradientPink.copy(alpha = 0.55f),
                0.5f to GradientLilac.copy(alpha = 0.45f),
                1f to Color.Transparent,
            ),
            startY = 0f,
            endY = softHeightPx,
        )
        val auroraBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to GradientPink,
                0.40f to GradientLilac,
                0.75f to GradientBlue,
                1f to CanvasLight,
            ),
            startY = 0f,
            endY = auroraHeightPx,
        )
        val glowBrush = Brush.radialGradient(
            colors = listOf(GradientGlowDark.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(size.width / 2f, 0f),
            radius = glowRadiusPx,
        )
        onDrawBehind {
            drawRect(canvasColor)
            when (level) {
                PakatGradientLevel.None -> Unit
                PakatGradientLevel.Header -> if (!tokens.isDark) {
                    drawRect(
                        brush = headerBrush,
                        size = Size(size.width, headerHeightPx),
                    )
                }
                PakatGradientLevel.Soft -> if (!tokens.isDark) {
                    drawRect(
                        brush = softBrush,
                        size = Size(size.width, softHeightPx),
                    )
                }
                PakatGradientLevel.Aurora -> if (tokens.isDark) {
                    drawRect(brush = glowBrush)
                } else {
                    drawRect(
                        brush = auroraBrush,
                        size = Size(size.width, auroraHeightPx),
                    )
                }
            }
        }
    }
}
