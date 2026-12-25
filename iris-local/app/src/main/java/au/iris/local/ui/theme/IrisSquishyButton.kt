package au.iris.local.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import au.iris.local.theme.IrisThemeId
import kotlinx.coroutines.launch

internal fun kitButtonHorizontalPaddingDp(
    kit: String?,
    isIconOnly: Boolean = false,
    isTopBar: Boolean = false,
): Int = when {
    isIconOnly -> 8
    isTopBar && kit == "birch" -> 26
    isTopBar -> 22
    kit == "birch" -> 30
    kit == "wood" || kit == "frost" -> 22
    else -> 22
}

/**
 * Direct tactile pill button with immediate pointer-driven squash and spring physics.
 * Compresses to 0.88f on touch-down and springs back to 1.0f on release or tap.
 * On a full skin it takes its tint from the chosen look (see IrisLooks).
 */
@Composable
fun IrisSquishyPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    contentColor: Color? = null,
    minHeight: Dp = 48.dp,
    buttonRole: IrisButtonRole = IrisButtonRole.DEFAULT,
    kitAssetName: String = "button",
    isIconOnly: Boolean = false,
    isTopBar: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(24.dp)

    val skin = LocalIrisSkin.current
    val look = if (skin != null && skin.isFullSkin) {
        IrisLooks.lookFor(skin.id, IrisSkinState.backgroundLook(skin.id.name))
    } else {
        null
    }
    val lookFill: Color? = if (look != null && enabled) Color(look.fillFor(buttonRole, isPrimary)) else null
    val lookText: Color? = if (look != null && enabled) Color(look.textFor(buttonRole, isPrimary)) else null
    val kitName = if (enabled) look?.kit else null
    val baseKitImage = rememberKitNineImage(kitName, kitAssetName)
    val pressedKitImage = rememberKitNineImage(
        if (kitAssetName == "button") kitName else null,
        "button_pressed",
    )
    val activeKitImage = if (kitName != null && lookFill != null) {
        if (kitAssetName == "button" && isPressed) pressedKitImage ?: baseKitImage else baseKitImage
    } else {
        null
    }
    val usingKitImage = activeKitImage != null
    val studs = look != null && enabled && skin?.id == IrisThemeId.LITTLE_VIKING && look.kit == null

    val baseBg = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        lookFill != null -> lookFill
        buttonRole == IrisButtonRole.DANGER -> MaterialTheme.colorScheme.errorContainer
        isPrimary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    }

    val fillBrush = if (lookFill != null) {
        Brush.verticalGradient(
            listOf(
                lerp(lookFill, Color.White, 0.22f),
                lookFill,
                lerp(lookFill, Color.Black, 0.10f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(baseBg, baseBg))
    }

    val drawnColor = if (activeKitImage != null && lookFill != null) {
        val sample = activeKitImage.middleAvgColor ?: activeKitImage.centerColor
        if (sample != null) modulateColor(lookFill, sample) else lookFill
    } else {
        lookFill
    }

    val finalContentColor = contentColor ?: when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        usingKitImage && lookText != null && drawnColor != null -> ensureContrast(lookText, drawnColor)
        lookText != null -> lookText
        buttonRole == IrisButtonRole.DANGER -> MaterialTheme.colorScheme.onErrorContainer
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val borderStroke = when {
        usingKitImage -> null
        lookFill != null -> Modifier.border(
            width = 1.5.dp,
            color = lerp(lookFill, Color.Black, 0.28f),
            shape = shape,
        )
        isPrimary -> null
        else -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            shape = shape,
        )
    }

    val squishPointerModifier = if (enabled) {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    isPressed = true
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
                    isPressed = false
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
                onTap = {
                    onClick()
                },
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .defaultMinSize(minWidth = 48.dp, minHeight = minHeight)
            .then(borderStroke ?: Modifier)
            .then(if (usingKitImage) Modifier else Modifier.clip(shape).background(fillBrush))
            .drawBehind {
                if (activeKitImage != null && lookFill != null) {
                    drawKitNineImage(
                        kitImage = activeKitImage,
                        colorFilter = ColorFilter.tint(lookFill, BlendMode.Modulate),
                    )
                } else if (studs) {
                    val studRadius = 3.dp.toPx()
                    val centreY = size.height / 2f
                    val studColor = Color(0xFF8F949A)
                    drawCircle(studColor, studRadius, Offset(14.dp.toPx(), centreY))
                    drawCircle(studColor, studRadius, Offset(size.width - 14.dp.toPx(), centreY))
                }
            }
            .then(squishPointerModifier)
            .semantics { role = Role.Button }
            .padding(
                horizontal = when {
                    isIconOnly -> 8.dp
                    usingKitImage -> kitButtonHorizontalPaddingDp(
                        kit = kitName,
                        isIconOnly = false,
                        isTopBar = isTopBar,
                    ).dp
                    studs -> 22.dp
                    else -> 16.dp
                },
                vertical = 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled && !usingKitImage) {
            // Subtle top gloss sheen pill that follows the button size
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .wrapContentHeight(Alignment.Top)
                    .height(8.dp)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                        ),
                    )
                    .clip(RoundedCornerShape(50)),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides finalContentColor) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    content()
                }
            }
        }
    }
}