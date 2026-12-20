package au.iris.local.ui.theme

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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

/** Shared state: which spot of the screen is pressed right now, and how squashed it is. */
object IrisSquishHost {
    var bounds by mutableStateOf<Rect?>(null)
    var amount by mutableFloatStateOf(0f)
    var depth by mutableFloatStateOf(0f)
}

private const val MIN_HOLD_MS = 150L

/** Squash-and-spring press effect, used instead of the ripple on full skins. */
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
    private var pressedAt = 0L

    private suspend fun moveTo(target: Float) {
        pressAmount.animateTo(
            target,
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) { IrisSquishHost.amount = value }
    }

    private suspend fun settle(presses: List<PressInteraction.Press>) {
        val held = SystemClock.uptimeMillis() - pressedAt
        if (held < MIN_HOLD_MS) delay(MIN_HOLD_MS - held)
        if (presses.isEmpty()) {
            moveTo(0f)
            IrisSquishHost.amount = 0f
            IrisSquishHost.bounds = null
        }
    }

    override fun onAttach() {
        coroutineScope.launch {
            val presses = mutableListOf<PressInteraction.Press>()
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        presses.add(interaction)
                        pressedAt = SystemClock.uptimeMillis()
                        if (isAttached) {
                            IrisSquishHost.bounds = requireLayoutCoordinates().boundsInRoot()
                            IrisSquishHost.depth = depth
                        }
                        launch { moveTo(1f) }
                    }

                    is PressInteraction.Release -> {
                        presses.remove(interaction.press)
                        launch { settle(presses) }
                    }

                    is PressInteraction.Cancel -> {
                        presses.remove(interaction.press)
                        launch { settle(presses) }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
    }
}

/**
 * Draws the screen normally, except the pressed spot, which is redrawn slightly smaller.
 * That squashes the whole button (shape and label together), not just its text.
 */
fun Modifier.irisSquishLayer(): Modifier = drawWithContent {
    val box = IrisSquishHost.bounds
    val amount = IrisSquishHost.amount
    if (box == null || amount == 0f) {
        drawContent()
        return@drawWithContent
    }
    val maxInset = 8.dp.toPx()
    val depth = IrisSquishHost.depth
    val sx = 1f - (1f - squishScale(box.width, depth, maxInset)) * amount
    val sy = 1f - (1f - squishScale(box.height, depth, maxInset)) * amount
    val self = this
    clipRect(box.left, box.top, box.right, box.bottom, ClipOp.Difference) {
        self.drawContent()
    }
    clipRect(box.left, box.top, box.right, box.bottom) {
        scale(sx, sy, pivot = box.center) {
            self.drawContent()
        }
    }
}

/** Wraps a full-skin screen so pressed buttons can squash. */
@Composable
fun IrisSquishRoot(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().irisSquishLayer()) {
        content()
    }
}
