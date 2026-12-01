package com.pakat.core.designsystem.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Press feedback — UI Override v2 §3.1 + §9.1. Material ripple is
 * disabled app-wide: PAKATTheme provides [PakatIndication] as the
 * LocalIndication, a plain state layer (`text.primary` @ 6%, the row
 * row of the §3.1 table) that fades with M.t.fast. Per-element scale
 * comes from [pakatPressScale] with the §3.1 factors (buttons 0.97,
 * cards 0.98, chips 0.96, icon buttons 0.94; rows never scale).
 */
object PakatIndication : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): PakatIndicationNode =
        PakatIndicationNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private const val STATE_LAYER_ALPHA = 0.06f

class PakatIndicationNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val alpha = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            var pressed = false
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressCount--
                }
                val nowPressed = pressCount > 0
                if (nowPressed != pressed) {
                    pressed = nowPressed
                    alpha.animateTo(
                        targetValue = if (pressed) STATE_LAYER_ALPHA else 0f,
                        animationSpec = PakatMotion.tweenFast(),
                    )
                }
            }
        }
        coroutineScope.launch {
            snapshotFlow { alpha.value }.collectLatest { invalidateDraw() }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val current = alpha.value
        if (current > 0f) {
            drawRect(
                color = currentValueOf(LocalPakatTokens).textPrimary,
                alpha = current,
            )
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
