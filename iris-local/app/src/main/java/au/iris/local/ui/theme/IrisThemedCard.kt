package au.iris.local.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import au.iris.local.theme.IrisThemeId

/**
 * Drop-in replacement for the Material Card. On the three full skins it adds a light edge trim:
 * stitched edge (Pixar Pop), gold edge and corner sparkles (Fantasy Creatures),
 * plank seam ticks and corner rivets (Little Viking). Other themes draw nothing extra.
 */
@Composable
fun IrisThemedCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val kit = rememberVikingPanelKit()
    val panelImage = rememberKitNineImage(kit, "panel")
    val effectiveColors = resolveCardColors(colors, panelImage)
    val effectiveElevation = if (panelImage != null) {
        CardDefaults.cardElevation(defaultElevation = 0.dp)
    } else {
        elevation
    }
    val insets = if (panelImage != null) kitContentInsets(kit) else null
    Card(
        modifier = modifier.irisCardTrim(panelImage = panelImage, fallbackContainerColor = colors.containerColor),
        shape = shape,
        colors = effectiveColors,
        elevation = effectiveElevation,
        border = border,
        content = { KitInsetCardContent(insets = insets, content = content) },
    )
}

@Composable
fun IrisThemedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val kit = rememberVikingPanelKit()
    val panelImage = rememberKitNineImage(kit, "panel")
    val effectiveColors = resolveCardColors(colors, panelImage)
    val effectiveElevation = if (panelImage != null) {
        CardDefaults.cardElevation(defaultElevation = 0.dp)
    } else {
        elevation
    }
    val insets = if (panelImage != null) kitContentInsets(kit) else null
    Card(
        onClick = onClick,
        modifier = modifier.irisCardTrim(panelImage = panelImage, fallbackContainerColor = colors.containerColor),
        enabled = enabled,
        shape = shape,
        colors = effectiveColors,
        elevation = effectiveElevation,
        border = border,
        interactionSource = interactionSource,
        content = { KitInsetCardContent(insets = insets, content = content) },
    )
}

internal data class KitContentInsets(
    val start: Int,
    val end: Int,
    val top: Int,
    val bottom: Int,
)

internal fun kitContentInsets(kit: String?): KitContentInsets? = when (kit) {
    "wood" -> KitContentInsets(start = 20, end = 20, top = 20, bottom = 18)
    "birch" -> KitContentInsets(start = 26, end = 26, top = 28, bottom = 24)
    "frost" -> KitContentInsets(start = 22, end = 22, top = 22, bottom = 20)
    else -> null
}

@Composable
private fun ColumnScope.KitInsetCardContent(
    insets: KitContentInsets?,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (insets == null) {
        content()
        return
    }
    BoxWithConstraints(propagateMinConstraints = true) {
        val applyInsets = maxWidth >= 60.dp && maxHeight >= 60.dp
        Column(
            modifier = if (applyInsets) {
                Modifier.padding(
                    start = insets.start.dp,
                    top = insets.top.dp,
                    end = insets.end.dp,
                    bottom = insets.bottom.dp,
                )
            } else {
                Modifier
            },
            content = content,
        )
    }
}

@Composable
private fun rememberVikingPanelKit(): String? {
    val skin = LocalIrisSkin.current
    return if (skin != null && skin.isFullSkin && skin.id == IrisThemeId.LITTLE_VIKING) {
        IrisLooks.lookFor(skin.id, IrisSkinState.backgroundLook(skin.id.name))?.kit
    } else {
        null
    }
}

@Composable
private fun rememberVikingPanelImage(): KitNineImage? =
    rememberKitNineImage(rememberVikingPanelKit(), "panel")

@Composable
private fun resolveCardColors(colors: CardColors, panelImage: KitNineImage?): CardColors {
    if (panelImage == null) return colors
    val bg = panelImage.centerColor ?: return colors.copy(
        containerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
    )
    val baseContent = if (colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val safeContent = ensureContrast(baseContent, bg)
    return colors.copy(
        containerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        contentColor = safeContent,
        disabledContentColor = safeContent.copy(alpha = 0.6f),
    )
}

@Composable
fun Modifier.irisCardTrim(): Modifier = irisCardTrim(
    panelImage = rememberVikingPanelImage(),
    fallbackContainerColor = Color.Unspecified,
)

@Composable
private fun Modifier.irisCardTrim(
    panelImage: KitNineImage?,
    fallbackContainerColor: Color,
): Modifier {
    val skin = LocalIrisSkin.current
    if (skin == null || !skin.isFullSkin) return this
    val id = skin.id
    return when (id) {
        IrisThemeId.LITTLE_VIKING -> if (panelImage != null) {
            this.drawWithContent {
                val w = size.width
                val h = size.height
                if (w < 60.dp.toPx() || h < 60.dp.toPx()) {
                    if (fallbackContainerColor != Color.Unspecified) {
                        drawRoundRect(
                            color = fallbackContainerColor,
                            cornerRadius = CornerRadius(12.dp.toPx()),
                        )
                    }
                    drawContent()
                } else {
                    drawKitNineImage(panelImage)
                    drawContent()
                }
            }
        } else {
            this.drawWithContent {
                drawContent()
                drawCardTrim(id)
            }
        }

        IrisThemeId.PIXAR_POP,
        IrisThemeId.FANTASY_CREATURES,
        -> this.drawWithContent {
            drawContent()
            drawCardTrim(id)
        }

        else -> this
    }
}

internal fun DrawScope.drawCardTrim(id: IrisThemeId) {
    val w = size.width
    val h = size.height
    if (w < 60.dp.toPx() || h < 60.dp.toPx()) return
    drawCardOrnaments(id)
    when (id) {
        IrisThemeId.PIXAR_POP -> {
            val inset = 6.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.75f),
                topLeft = Offset(inset, inset),
                size = Size(w - 2f * inset, h - 2f * inset),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = Stroke(
                    width = 1.5f.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx())),
                ),
            )
        }

        IrisThemeId.FANTASY_CREATURES -> {
            val gold = Color(0xFFF2B93B)
            val inset = 5.dp.toPx()
            drawRoundRect(
                color = gold.copy(alpha = 0.55f),
                topLeft = Offset(inset, inset),
                size = Size(w - 2f * inset, h - 2f * inset),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = Stroke(width = 1.5f.dp.toPx()),
            )
            val pad = 12.dp.toPx()
            val spots = listOf(
                Offset(pad, pad),
                Offset(w - pad, pad),
                Offset(pad, h - pad),
                Offset(w - pad, h - pad),
            )
            spots.forEach { spot ->
                drawCircle(gold.copy(alpha = 0.85f), 3.dp.toPx(), spot)
                drawCircle(Color.White.copy(alpha = 0.9f), 1.2f.dp.toPx(), spot)
            }
        }

        IrisThemeId.LITTLE_VIKING -> {
            val seam = Color(0xFF5A3A1A).copy(alpha = 0.30f)
            val rows = (h / 64.dp.toPx()).toInt().coerceAtLeast(1)
            val tick = 10.dp.toPx()
            for (i in 1 until rows) {
                val y = h * i / rows
                drawLine(seam, Offset(0f, y), Offset(tick, y), 2.dp.toPx())
                drawLine(seam, Offset(w - tick, y), Offset(w, y), 2.dp.toPx())
            }
            val pad = 10.dp.toPx()
            val rivets = listOf(
                Offset(pad, pad),
                Offset(w - pad, pad),
                Offset(pad, h - pad),
                Offset(w - pad, h - pad),
            )
            rivets.forEach { spot ->
                drawCircle(Color(0xFF8F949A), 4.dp.toPx(), spot)
                drawCircle(Color.White.copy(alpha = 0.6f), 1.5f.dp.toPx(), spot - Offset(1.dp.toPx(), 1.dp.toPx()))
            }
        }

        else -> Unit
    }
}