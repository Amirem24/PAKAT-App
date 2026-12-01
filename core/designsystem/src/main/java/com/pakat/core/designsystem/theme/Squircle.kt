package com.pakat.core.designsystem.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Continuous-corner (squircle) shape — UI Override v2 §9.3.
 *
 * Each corner is a superellipse arc; [smoothing] 0.6 maps to exponent
 * n ≈ 5, the iOS continuous-corner profile. The outline is a pure
 * function of (size, radii, smoothing), and this is a data class, so
 * Compose's outline cache is shared across equal instances.
 */
data class SquircleShape(
    val topStart: Dp = 0.dp,
    val topEnd: Dp = 0.dp,
    val bottomEnd: Dp = 0.dp,
    val bottomStart: Dp = 0.dp,
    val smoothing: Float = 0.6f,
) : androidx.compose.ui.graphics.Shape {

    constructor(radius: Dp, smoothing: Float = 0.6f) :
        this(radius, radius, radius, radius, smoothing)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect.Zero)
        val maxR = minOf(w, h) / 2f
        fun radius(dp: Dp): Float = minOf(with(density) { dp.toPx() }, maxR).coerceAtLeast(0f)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val tl = radius(if (rtl) topEnd else topStart)
        val tr = radius(if (rtl) topStart else topEnd)
        val br = radius(if (rtl) bottomStart else bottomEnd)
        val bl = radius(if (rtl) bottomEnd else bottomStart)
        // Superellipse exponent: smoothing 0 → 2 (ellipse), 0.6 → 5.
        val power = 2f / (2f + smoothing * 5f)
        fun spow(v: Float): Float {
            val a = abs(v)
            return if (a == 0f) 0f else sign(v) * a.pow(power)
        }
        val path = Path()
        fun arc(cx: Float, cy: Float, r: Float, fromDeg: Float, toDeg: Float) {
            val steps = 12
            for (i in 0..steps) {
                val theta = Math.toRadians((fromDeg + (toDeg - fromDeg) * i / steps).toDouble())
                val x = cx + r * spow(cos(theta).toFloat())
                val y = cy + r * spow(sin(theta).toFloat())
                if (i == 0) path.lineTo(x, y) else path.lineTo(x, y)
            }
        }
        path.moveTo(tl, 0f)
        path.lineTo(w - tr, 0f)
        arc(w - tr, tr, tr, -90f, 0f)
        path.lineTo(w, h - br)
        arc(w - br, h - br, br, 0f, 90f)
        path.lineTo(bl, h)
        arc(bl, h - bl, bl, 90f, 180f)
        path.lineTo(0f, tl)
        arc(tl, tl, tl, 180f, 270f)
        path.close()
        return Outline.Generic(path)
    }
}

/** All-corners squircle at [radius] (§9.3). */
fun squircle(radius: Dp, smoothing: Float = 0.6f): SquircleShape =
    SquircleShape(radius, smoothing)

/** The §9.3 named shape tokens, built on the §2.7 radii. */
object PakatSquircleShapes {
    val hero: SquircleShape = squircle(PakatShapeTokens.heroCard)
    val card: SquircleShape = squircle(PakatShapeTokens.standardCard)
    val button: SquircleShape = squircle(PakatShapeTokens.button)
    val input: SquircleShape = squircle(PakatShapeTokens.input)
    val dialog: SquircleShape = squircle(PakatShapeTokens.dialog)
    val sheetTop: SquircleShape = SquircleShape(
        topStart = PakatShapeTokens.sheetTop,
        topEnd = PakatShapeTokens.sheetTop,
    )
    val snackbar: SquircleShape = squircle(PakatShapeTokens.snackbar)
    val fab: SquircleShape = squircle(PakatShapeTokens.fab)
}
