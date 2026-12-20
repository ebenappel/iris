package au.iris.local.theme

import kotlin.math.roundToInt

enum class BackgroundDetail(val label: String, val decorationAlpha: Float) {
    OFF("Off", 0f),
    LOW("Low", 0.35f),
    MEDIUM("Medium", 0.65f),
    FULL("Full", 1f),
    ;

    companion object {
        fun fromName(name: String?): BackgroundDetail =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

data class IrisSkinTokens(
    val id: IrisThemeId,
    val isFullSkin: Boolean,
    val smallCornerDp: Int,
    val mediumCornerDp: Int,
    val largeCornerDp: Int,
    val bubbleCornerDp: Int,
    val borderWidthDp: Float,
    val backdropTop: Long,
    val backdropBottom: Long,
    val decorationColor: Long,
    val decorationMaxAlpha: Float,
    val scrimAlpha: Float,
    val scenery: IrisSceneryType,
)

fun blendArgb(base: Long, over: Long, alpha: Float): Long {
    val a = alpha.coerceIn(0f, 1f).toDouble()
    fun channel(shift: Int): Long {
        val b = ((base shr shift) and 0xFFL).toDouble()
        val o = ((over shr shift) and 0xFFL).toDouble()
        return (b * (1.0 - a) + o * a).roundToInt().coerceIn(0, 255).toLong()
    }
    return 0xFF000000L or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

object IrisSkinCatalog {

    private val fullSkinThemes = setOf(
        IrisThemeId.PIXAR_POP,
        IrisThemeId.LITTLE_VIKING,
        IrisThemeId.FANTASY_CREATURES,
    )

    fun tokensFor(spec: IrisThemeSpec): IrisSkinTokens {
        if (spec.id !in fullSkinThemes) return plain(spec)
        val top = blendArgb(spec.surface, spec.headerGradientStart, 0.35f)
        val bottom = blendArgb(spec.surface, spec.headerGradientEnd, 0.35f)
        return when (spec.id) {
            IrisThemeId.PIXAR_POP -> IrisSkinTokens(
                id = spec.id,
                isFullSkin = true,
                smallCornerDp = 14,
                mediumCornerDp = 22,
                largeCornerDp = 30,
                bubbleCornerDp = 24,
                borderWidthDp = 1.5f,
                backdropTop = top,
                backdropBottom = bottom,
                decorationColor = 0xFF9EE6DF,
                decorationMaxAlpha = 0.30f,
                scrimAlpha = 0.85f,
                scenery = IrisSceneryType.CANDY_PATH,
            )

            IrisThemeId.LITTLE_VIKING -> IrisSkinTokens(
                id = spec.id,
                isFullSkin = true,
                smallCornerDp = 8,
                mediumCornerDp = 14,
                largeCornerDp = 18,
                bubbleCornerDp = 14,
                borderWidthDp = 2f,
                backdropTop = top,
                backdropBottom = bottom,
                decorationColor = if (spec.isDark) 0xFF4FD1A5 else 0xFFB5D3E8,
                decorationMaxAlpha = 0.30f,
                scrimAlpha = 0.85f,
                scenery = IrisSceneryType.VIKING_FJORDS,
            )

            else -> IrisSkinTokens(
                id = spec.id,
                isFullSkin = true,
                smallCornerDp = 16,
                mediumCornerDp = 24,
                largeCornerDp = 32,
                bubbleCornerDp = 26,
                borderWidthDp = 1.5f,
                backdropTop = top,
                backdropBottom = bottom,
                decorationColor = 0xFFFFE599,
                decorationMaxAlpha = 0.30f,
                scrimAlpha = 0.85f,
                scenery = IrisSceneryType.ENCHANTED_GLADE,
            )
        }
    }

    private fun plain(spec: IrisThemeSpec) = IrisSkinTokens(
        id = spec.id,
        isFullSkin = false,
        smallCornerDp = 8,
        mediumCornerDp = 12,
        largeCornerDp = 16,
        bubbleCornerDp = 16,
        borderWidthDp = 0f,
        backdropTop = spec.surface,
        backdropBottom = spec.surface,
        decorationColor = spec.surface,
        decorationMaxAlpha = 0f,
        scrimAlpha = 0f,
        scenery = IrisSceneryType.NONE,
    )
}

/**
 * Body text must stay at 4.5:1 or better over the backdrop, including the worst case where
 * decoration at its maximum opacity sits behind the text.
 */
fun verifySkinBackdropContrast(spec: IrisThemeSpec, tokens: IrisSkinTokens): Boolean {
    val worstTop = blendArgb(tokens.backdropTop, tokens.decorationColor, tokens.decorationMaxAlpha)
    val worstBottom = blendArgb(tokens.backdropBottom, tokens.decorationColor, tokens.decorationMaxAlpha)
    return computeContrastRatio(spec.onSurface, tokens.backdropTop) >= 4.5 &&
        computeContrastRatio(spec.onSurface, tokens.backdropBottom) >= 4.5 &&
        computeContrastRatio(spec.onSurface, worstTop) >= 4.5 &&
        computeContrastRatio(spec.onSurface, worstBottom) >= 4.5
}

/** Chat bubble text (user bubble on primary, Iris bubble on surfaceVariant) must reach 4.5:1. */
fun verifySkinBubbleContrast(spec: IrisThemeSpec): Boolean =
    computeContrastRatio(spec.onPrimary, spec.primary) >= 4.5 &&
        computeContrastRatio(spec.onSurfaceVariant, spec.surfaceVariant) >= 4.5
