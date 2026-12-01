package com.pakat.core.designsystem.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationInstance
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Press feedback — UI Override v2 §3.1 + §9.1. Material ripple is
 * disabled app-wide: PAKATTheme provides [PakatIndication] as the
 * LocalIndication, a plain state layer (`text.primary` @ 6%, the row
 * row of the §3.1 table) that fades with M.t.fast. Per-element scale
 * comes from [pakatPressScale] with the §3.1 factors (buttons 0.97,
 * cards 0.98, chips 0.96, icon buttons 0.94; rows never scale).
 */
object PakatIndication : Indication {

    @Composable
    override fun rememberUpdatedInstance(interactionSource: InteractionSource): IndicationInstance {
        val isPressed by interactionSource.collectIsPressedAsState()
        val overlay = MaterialTheme.pakatTokens.textPrimary
        val alpha by animateFloatAsState(
            targetValue = if (isPressed) STATE_LAYER_ALPHA else 0f,
            animationSpec = PakatMotion.tweenFast(),
            label = "pakatIndication",
        )
        val instance = remember { PakatIndicationInstance() }
        instance.overlay = overlay
        instance.alpha = alpha
        return instance
    }

    private const val STATE_LAYER_ALPHA = 0.06f

    private class PakatIndicationInstance : IndicationInstance {
        var overlay: Color = Color.Black
        var alpha: Float = 0f

        override fun ContentDrawScope.drawIndication() {
            drawContent()
            if (alpha > 0f) drawRect(color = overlay, alpha = alpha)
        }
    }
}

/**
 * §3.1 press scale on [interactionSource]'s pressed state, settling
 * with M.spring.snappy. The caller owns the interaction source and
 * passes the same instance to its clickable.
 */
fun Modifier.pakatPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reduced = LocalPakatReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = PakatMotion.springSnappy(reduced),
        label = "pakatPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
