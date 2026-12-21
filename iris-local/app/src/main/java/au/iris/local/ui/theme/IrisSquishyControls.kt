package au.iris.local.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun currentIrisLook(): IrisLook? {
    val skin = LocalIrisSkin.current
    return if (skin != null && skin.isFullSkin) {
        IrisLooks.lookFor(skin.id, IrisSkinState.backgroundLook(skin.id.name))
    } else {
        null
    }
}

private fun glossBrush(fill: Color): Brush = Brush.verticalGradient(
    listOf(
        lerp(fill, Color.White, 0.22f),
        fill,
        lerp(fill, Color.Black, 0.10f),
    ),
)

/** Squishy replacement for the Material RadioButton. Tint follows the chosen look, like IrisSquishySwitch. */
@Composable
fun IrisSquishyRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val look = currentIrisLook()
    val onFill: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DEFAULT, true)) else MaterialTheme.colorScheme.primary
    val offFill: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DEFAULT, false)) else MaterialTheme.colorScheme.surfaceVariant
    val chosen = if (selected) onFill else offFill
    val fill = if (enabled) chosen else chosen.copy(alpha = 0.45f)
    val edge = lerp(fill, Color.Black, 0.28f)
    val dot by animateDpAsState(
        targetValue = if (selected) 12.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "squishyRadioDot",
    )
    val selectModifier = if (onClick != null) {
        Modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .then(selectModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(glossBrush(fill))
                .border(1.5.dp, edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(dot)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE8E8E8)))),
            )
        }
    }
}

/** Squishy round button for icon-only actions such as delete. Presses squash and spring back. */
@Composable
fun IrisSquishyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val look = currentIrisLook()
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val baseFill: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DANGER, false)) else MaterialTheme.colorScheme.errorContainer
    val fill = if (enabled) baseFill else baseFill.copy(alpha = 0.45f)
    val tint: Color = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        look != null -> Color(look.textFor(IrisButtonRole.DANGER, false))
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    val pressModifier = if (enabled) {
        Modifier.pointerInput(onClick) {
            detectTapGestures(
                onPress = {
                    scope.launch {
                        scale.animateTo(
                            targetValue = 0.88f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                    tryAwaitRelease()
                    scope.launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                },
                onTap = { onClick() },
            )
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(glossBrush(fill))
            .border(1.5.dp, lerp(fill, Color.Black, 0.28f), CircleShape)
            .then(pressModifier)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint) {
            content()
        }
    }
}

/** Squishy slider: glossy track and a round white thumb with a tinted ring. Tap or drag to set a value. */
@Composable
fun IrisSquishySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    val look = currentIrisLook()
    val activeColor: Color = if (look != null) Color(look.fillFor(IrisButtonRole.DEFAULT, true)) else MaterialTheme.colorScheme.primary
    val trackColor: Color = if (look != null) {
        Color(look.fillFor(IrisButtonRole.DEFAULT, false)).copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val density = LocalDensity.current
    val thumbSize = 28.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val currentOnChange by rememberUpdatedState(onValueChange)
    val start = valueRange.start
    val span = valueRange.endInclusive - start
    val fraction = if (span > 0f) ((value - start) / span).coerceIn(0f, 1f) else 0f
    val drawTravel = (widthPx - thumbPx).coerceAtLeast(1f)

    fun snapValue(raw: Float): Float {
        val clamped = raw.coerceIn(start, valueRange.endInclusive)
        if (steps <= 0 || span <= 0f) return clamped
        val parts = steps + 1
        val index = ((clamped - start) / span * parts).roundToInt()
        return start + index.toFloat() / parts * span
    }

    fun valueAt(x: Float): Float {
        val travel = (widthPx - thumbPx).coerceAtLeast(1f)
        val f = ((x - thumbPx / 2f) / travel).coerceIn(0f, 1f)
        return snapValue(start + f * span)
    }

    val activeWidth = with(density) { (thumbPx / 2f + fraction * drawTravel).toDp() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 8.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(enabled, start, span, steps) {
                if (enabled) {
                    detectTapGestures { offset -> currentOnChange(valueAt(offset.x)) }
                }
            }
            .pointerInput(enabled, start, span, steps) {
                if (enabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> currentOnChange(valueAt(offset.x)) },
                    ) { change, _ ->
                        change.consume()
                        currentOnChange(valueAt(change.position.x))
                    }
                }
            }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.coerceIn(start, valueRange.endInclusive),
                    valueRange,
                    steps,
                )
                setProgress { target ->
                    currentOnChange(snapValue(target))
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, lerp(trackColor, Color.Black, 0.2f), CircleShape),
        )
        Box(
            modifier = Modifier
                .width(activeWidth)
                .height(10.dp)
                .clip(CircleShape)
                .background(glossBrush(activeColor))
                .border(1.dp, lerp(activeColor, Color.Black, 0.28f), CircleShape),
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * drawTravel).roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE8E8E8))))
                .border(2.dp, lerp(activeColor, Color.Black, 0.28f), CircleShape),
        )
    }
}