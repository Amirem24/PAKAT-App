package com.pakat.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Motion tokens — UI Override v2 §7.1, with the central reduced-motion
 * collapse of §7.4: when the system animator duration scale is 0,
 * every spring/tween below resolves (via the `reduced` overloads) to a
 * ≤40ms fade and the header crossfade keeps 80ms. Feature code never
 * branches on this itself — it reads [LocalPakatReducedMotion] and
 * passes it through.
 */
object PakatMotion {
    /** The one easing curve for tweens (§7.1): cubic-bezier(0.2, 0, 0, 1). */
    val easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> springStandard(): SpringSpec<T> =
        spring(dampingRatio = 0.90f, stiffness = 380f)

    fun <T> springSnappy(): SpringSpec<T> =
        spring(dampingRatio = 0.85f, stiffness = 500f)

    fun <T> springGentle(): SpringSpec<T> =
        spring(dampingRatio = 0.82f, stiffness = 240f)

    fun <T> tweenFast(): AnimationSpec<T> = tween(durationMillis = 150, easing = easing)

    fun <T> tweenStandard(): AnimationSpec<T> = tween(durationMillis = 240, easing = easing)

    fun <T> tweenSlow(): AnimationSpec<T> = tween(durationMillis = 320, easing = easing)

    fun <T> springStandard(reduced: Boolean): AnimationSpec<T> =
        if (reduced) tween(durationMillis = 40) else springStandard()

    fun <T> springSnappy(reduced: Boolean): AnimationSpec<T> =
        if (reduced) tween(durationMillis = 40) else springSnappy()

    fun <T> springGentle(reduced: Boolean): AnimationSpec<T> =
        if (reduced) tween(durationMillis = 40) else springGentle()

    fun <T> tweenFast(reduced: Boolean): AnimationSpec<T> =
        if (reduced) tween(durationMillis = 40) else tweenFast()

    /** Header-container crossfade: 150ms normally, kept at 80ms reduced (§7.4). */
    fun <T> headerCrossfade(reduced: Boolean): AnimationSpec<T> =
        tween(durationMillis = if (reduced) 80 else 150, easing = easing)
}

/** True when the system asks for reduced motion (§7.4). Provided by PAKATTheme. */
val LocalPakatReducedMotion = staticCompositionLocalOf { false }

/** Reads the animator duration scale once; 0 means reduced motion (§7.4). */
@Composable
fun pakatReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
