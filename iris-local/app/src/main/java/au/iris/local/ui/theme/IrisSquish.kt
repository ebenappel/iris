package au.iris.local.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Scale for one axis when fully pressed: the item shrinks by [depth] of its size,
 * but never by more than [maxInsetPx] pixels, so wide cards stay gentle.
 */
fun squishScale(sizePx: Float, depth: Float, maxInsetPx: Float): Float {
    if (sizePx <= 0f) return 1f
    val inset = minOf(sizePx * depth, maxInsetPx)
    return 1f - inset / sizePx
}

/** Gentle squash-and-spring press effect, used instead of the ripple on full skins. */
class IrisSquishIndication(private val depth: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        SquishNode(interactionSource, depth)

    override fun equals(other: Any?): Boolean = other is IrisSquishIndication && other.depth == depth

    override fun hashCode(): Int = depth.hashCode()
}

private class SquishNode(
    private val source: InteractionSource,
    private val depth: Float,
) : Modifier.Node(), DrawModifierNode {

    private val pressAmount = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            val presses = mutableListOf<PressInteraction.Press>()
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses.add(interaction)
                    is PressInteraction.Release -> presses.remove(interaction.press)
                    is PressInteraction.Cancel -> presses.remove(interaction.press)
                }
                val target = if (presses.isNotEmpty()) 1f else 0f
                launch {
                    pressAmount.animateTo(
                        target,
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) { invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val amount = pressAmount.value
        if (amount == 0f) {
            drawContent()
            return
        }
        val maxInset = 6.dp.toPx()
        val sx = 1f - (1f - squishScale(size.width, depth, maxInset)) * amount
        val sy = 1f - (1f - squishScale(size.height, depth, maxInset)) * amount
        scale(sx, sy, pivot = center) {
            this@draw.drawContent()
        }
    }
}
