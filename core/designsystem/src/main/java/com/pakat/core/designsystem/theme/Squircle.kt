package com.pakat.core.designsystem.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CornerSize as CornerSizeFactory
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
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
 * n ≈ 5, the iOS continuous-corner profile. Built on [CornerBasedShape]
 * so it can occupy the MaterialTheme shape slots. The outline is a
 * pure function of (size, radii, smoothing).
 */
class SquircleShape private constructor(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    val smoothing: Float,
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
) {

    constructor(
        topStart: Dp = 0.dp,
        topEnd: Dp = 0.dp,
        bottomEnd: Dp = 0.dp,
        bottomStart: Dp = 0.dp,
        smoothing: Float = 0.6f,
    ) : this(
        CornerSizeFactory(topStart),
        CornerSizeFactory(topEnd),
        CornerSizeFactory(bottomEnd),
        CornerSizeFactory(bottomStart),
        smoothing,
    )

    constructor(radius: Dp, smoothing: Float = 0.6f) :
        this(radius, radius, radius, radius, smoothing)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect.Zero)
        val maxR = minOf(w, h) / 2f
        fun clamp(r: Float): Float = r.coerceIn(0f, maxR)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val tl = clamp(if (rtl) topEnd else topStart)
        val tr = clamp(if (rtl) topStart else topEnd)
        val br = clamp(if (rtl) bottomStart else bottomEnd)
        val bl = clamp(if (rtl) bottomEnd else bottomStart)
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
                path.lineTo(
                    cx + r * spow(cos(theta).toFloat()),
                    cy + r * spow(sin(theta).toFloat()),
                )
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

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = SquircleShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
        smoothing = smoothing,
    )

    override fun toString(): String =
        "SquircleShape(topStart=$topStart, topEnd=$topEnd, bottomEnd=$bottomEnd, " +
            "bottomStart=$bottomStart, smoothing=$smoothing)"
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
