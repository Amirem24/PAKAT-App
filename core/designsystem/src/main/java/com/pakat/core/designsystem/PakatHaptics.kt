package com.pakat.core.designsystem

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/**
 * The one haptics facade — UI Override v2 §7.5–§7.7. Feature code
 * never touches Vibrator or LocalHapticFeedback; it calls the fixed
 * vocabulary here (tick / light / medium / confirm, §7.5) for the
 * events in the §7.6 map, and only for direct user actions.
 *
 * API 31+ fires VibratorManager predefined effects; below 31 the
 * legacy view constants are used (H.confirm does not exist there and
 * is skipped silently). The system haptic-feedback setting is checked
 * before every call, and effects re-arm after 250ms (ticks: 60ms, the
 * slider-step exception of §7.7).
 */
class PakatHaptics internal constructor(
    private val appContext: Context?,
    private val view: View?,
) {
    private var lastFiredAt: Long = 0L

    private fun fire(predefined: Int, legacy: Int, minIntervalMs: Long, api31Only: Boolean = false) {
        val context = appContext ?: return
        if (Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1,
            ) == 0
        ) {
            return
        }
        val now = SystemClock.uptimeMillis()
        if (now - lastFiredAt < minIntervalMs) return
        lastFiredAt = now
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java) ?: return
            manager.defaultVibrator.vibrate(VibrationEffect.createPredefined(predefined))
        } else {
            if (api31Only) return
            view?.performHapticFeedback(legacy)
        }
    }

    /** H.tick — segmented changes, chip selects, slider steps (§7.6). */
    fun tick() = fire(VibrationEffect.EFFECT_TICK, HapticFeedbackConstants.CLOCK_TICK, TICK_REARM_MS)

    /** H.light — switch toggles, swipe threshold, sheet detent snaps (§7.6). */
    fun light() = fire(VibrationEffect.EFFECT_CLICK, HapticFeedbackConstants.VIRTUAL_KEY, REARM_MS)

    /** H.medium — swipe commits, long-press, danger confirmations (§7.6). */
    fun medium() = fire(VibrationEffect.EFFECT_HEAVY_CLICK, HapticFeedbackConstants.LONG_PRESS, REARM_MS)

    /** H.confirm — message sent (§7.6). API 31+ only (§7.5). */
    fun confirm() = fire(VibrationEffect.EFFECT_DOUBLE_CLICK, -1, REARM_MS, api31Only = true)

    companion object {
        private const val REARM_MS = 250L
        private const val TICK_REARM_MS = 60L

        /** Inert facade for previews and tests. */
        val NO_OP = PakatHaptics(null, null)

        fun create(context: Context, view: View?): PakatHaptics =
            PakatHaptics(context.applicationContext, view)
    }
}

/** Provided by PAKATTheme; defaults to the inert facade. */
val LocalPakatHaptics = staticCompositionLocalOf { PakatHaptics.NO_OP }

@Composable
fun rememberPakatHaptics(): PakatHaptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { PakatHaptics.create(context, view) }
}
