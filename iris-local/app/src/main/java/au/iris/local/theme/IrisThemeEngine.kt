package au.iris.local.theme

import au.iris.local.companion.ActiveMoodReaction
import au.iris.local.companion.guide.GuidePresentDirection
import au.iris.local.companion.Companion3dConfig
import au.iris.local.companion.CompanionRenderer
import au.iris.local.companion.ComposeLayeredCompanionRenderer
import au.iris.local.companion.Filament3dCompanionRenderer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class IrisThemeId(
    val displayName: String,
    val subtitle: String,
    val isOptionalPack: Boolean,
    val estimatedPackSizeMb: Double,
) {
    CALM(
        displayName = "Calm",
        subtitle = "Minimal, low-glare everyday default",
        isOptionalPack = false,
        estimatedPackSizeMb = 0.0,
    ),
    PIXAR_POP(
        displayName = "Pixar Pop",
        subtitle = "Peach, soft pink, teal & lilac toy gloss",
        isOptionalPack = false,
        estimatedPackSizeMb = 0.4,
    ),
    LITTLE_VIKING(
        displayName = "Little Viking",
        subtitle = "Warm amber, wood brown, frost blue & aurora night",
        isOptionalPack = false,
        estimatedPackSizeMb = 0.4,
    ),
    FANTASY_CREATURES(
        displayName = "Fantasy Creatures",
        subtitle = "Soft mint, peach, lilac & sunlit glade sparkles",
        isOptionalPack = false,
        estimatedPackSizeMb = 0.4,
    ),
    STORYBOOK(
        displayName = "Storybook",
        subtitle = "Warm cream paper, watercolour pastels & sepia ink",
        isOptionalPack = true,
        estimatedPackSizeMb = 1.8,
    ),
    COMIC_POP(
        displayName = "Comic Pop",
        subtitle = "Cheerful comic tones, crisp outlines & speech cards",
        isOptionalPack = true,
        estimatedPackSizeMb = 1.6,
    ),
    NIGHT_SKY(
        displayName = "Night Sky",
        subtitle = "Deep navy, twilight purple & sleep wind-down friendly",
        isOptionalPack = true,
        estimatedPackSizeMb = 1.5,
    ),
    NATURE(
        displayName = "Nature",
        subtitle = "Woodland greens, soft ocean blues & warm sand",
        isOptionalPack = true,
        estimatedPackSizeMb = 1.9,
    ),
}

enum class AnimationLevel(val label: String) {
    OFF("Off"),
    GENTLE("Gentle"),
    FULL("Full"),
}

enum class IrisButtonStyle {
    FLAT_CALM,
    GLOSSY_TOY,
    WOODEN_SHIELD,
    ENCHANTED_GEM,
    STORYBOOK_PAPER,
    COMIC_OUTLINE,
    TWILIGHT_SOFT,
    NATURE_PEBBLE,
}

enum class IrisSceneryType {
    NONE,
    CANDY_PATH,
    VIKING_FJORDS,
    ENCHANTED_GLADE,
    STORYBOOK_COTTAGE,
    COMIC_HALFTONE,
    NIGHT_SKY_STARS,
    WOODLAND_COAST,
}

data class IrisThemeSpec(
    val id: IrisThemeId,
    val displayName: String,
    val description: String,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val primary: Long,
    val onPrimary: Long,
    val buttonContainer: Long,
    val onButtonContainer: Long,
    val outline: Long,
    val headerGradientStart: Long,
    val headerGradientEnd: Long,
    val buttonStyle: IrisButtonStyle,
    val sceneryType: IrisSceneryType,
    val isOptionalPack: Boolean,
    val estimatedPackSizeMb: Double,
    val isDark: Boolean = false,
    val defaultCartoonGloss: Float = 0f,
)

data class IrisThemeComfortSettings(
    val activeTheme: IrisThemeId = IrisThemeId.CALM,
    val animationLevel: AnimationLevel = AnimationLevel.GENTLE,
    val cartoonIntensity: Float = 0.7f,
    val companionVisible: Boolean = true,
    val companionSilenced: Boolean = false,
    val littleVikingAuroraNight: Boolean = false,
    val natureAmbientSoundEnabled: Boolean = false,
    val companion3dConfig: Companion3dConfig = Companion3dConfig(),
) {
    fun normalized(): IrisThemeComfortSettings = copy(
        cartoonIntensity = cartoonIntensity.coerceIn(0f, 1f),
    )
}

object IrisThemeCatalog {

    val mainThemes: List<IrisThemeId> = listOf(
        IrisThemeId.CALM,
        IrisThemeId.PIXAR_POP,
        IrisThemeId.LITTLE_VIKING,
        IrisThemeId.FANTASY_CREATURES,
    )

    val optionalPacks: List<IrisThemeId> = listOf(
        IrisThemeId.STORYBOOK,
        IrisThemeId.COMIC_POP,
        IrisThemeId.NIGHT_SKY,
        IrisThemeId.NATURE,
    )

    fun specFor(
        id: IrisThemeId,
        littleVikingAuroraNight: Boolean = false,
    ): IrisThemeSpec = when (id) {
        IrisThemeId.CALM -> IrisThemeSpec(
            id = IrisThemeId.CALM,
            displayName = "Calm",
            description = "Minimal, low-glare everyday default with zero cartoon gloss.",
            surface = 0xFFF4F1EA,
            onSurface = 0xFF232925,
            surfaceVariant = 0xFFE8E3D9,
            onSurfaceVariant = 0xFF454D48,
            primary = 0xFF4E6B5C,
            onPrimary = 0xFFF7F6F2,
            buttonContainer = 0xFFD8E2DA,
            onButtonContainer = 0xFF1F3027,
            outline = 0xFF848078,
            headerGradientStart = 0xFFF4F1EA,
            headerGradientEnd = 0xFFE8E3D9,
            buttonStyle = IrisButtonStyle.FLAT_CALM,
            sceneryType = IrisSceneryType.NONE,
            isOptionalPack = false,
            estimatedPackSizeMb = 0.0,
            isDark = false,
            defaultCartoonGloss = 0f,
        )

        IrisThemeId.PIXAR_POP -> IrisThemeSpec(
            id = IrisThemeId.PIXAR_POP,
            displayName = "Pixar Pop",
            description = "Peach, soft pink, teal & lilac gradients with chunky toy buttons.",
            surface = 0xFFFFF6F2,
            onSurface = 0xFF2A1E30,
            surfaceVariant = 0xFFFCE8EE,
            onSurfaceVariant = 0xFF4D3856,
            primary = 0xFF0E7C7B,
            onPrimary = 0xFFFFFFFF,
            buttonContainer = 0xFFFFD8C8,
            onButtonContainer = 0xFF3A1B14,
            outline = 0xFF998191,
            headerGradientStart = 0xFFFFD6C9,
            headerGradientEnd = 0xFFE8D7F7,
            buttonStyle = IrisButtonStyle.GLOSSY_TOY,
            sceneryType = IrisSceneryType.CANDY_PATH,
            isOptionalPack = false,
            estimatedPackSizeMb = 0.4,
            isDark = false,
            defaultCartoonGloss = 0.85f,
        )

        IrisThemeId.LITTLE_VIKING -> if (littleVikingAuroraNight) {
            IrisThemeSpec(
                id = IrisThemeId.LITTLE_VIKING,
                displayName = "Little Viking (Aurora Night)",
                description = "Cosy Nordic night with aurora mint, frost blue & warm lantern glow.",
                surface = 0xFF131B26,
                onSurface = 0xFFEDF2F7,
                surfaceVariant = 0xFF1D2838,
                onSurfaceVariant = 0xFFC4D1E0,
                primary = 0xFF4FD1A5,
                onPrimary = 0xFF0B241B,
                buttonContainer = 0xFF29384D,
                onButtonContainer = 0xFFEAF2FA,
                outline = 0xFF5F738B,
                headerGradientStart = 0xFF162436,
                headerGradientEnd = 0xFF1C3B3A,
                buttonStyle = IrisButtonStyle.WOODEN_SHIELD,
                sceneryType = IrisSceneryType.VIKING_FJORDS,
                isOptionalPack = false,
                estimatedPackSizeMb = 0.4,
                isDark = true,
                defaultCartoonGloss = 0.7f,
            )
        } else {
            IrisThemeSpec(
                id = IrisThemeId.LITTLE_VIKING,
                displayName = "Little Viking",
                description = "Warm amber, wood brown, frost blue & cream with rune-stone buttons.",
                surface = 0xFFFAF4EA,
                onSurface = 0xFF2D2118,
                surfaceVariant = 0xFFEFE3D0,
                onSurfaceVariant = 0xFF523E2D,
                primary = 0xFF7A4B2A,
                onPrimary = 0xFFFFF9F0,
                buttonContainer = 0xFFD9E9F4,
                onButtonContainer = 0xFF193042,
                outline = 0xFF957D67,
                headerGradientStart = 0xFFF5DFC2,
                headerGradientEnd = 0xFFD3E4F0,
                buttonStyle = IrisButtonStyle.WOODEN_SHIELD,
                sceneryType = IrisSceneryType.VIKING_FJORDS,
                isOptionalPack = false,
                estimatedPackSizeMb = 0.4,
                isDark = false,
                defaultCartoonGloss = 0.7f,
            )
        }

        IrisThemeId.FANTASY_CREATURES -> IrisThemeSpec(
            id = IrisThemeId.FANTASY_CREATURES,
            displayName = "Fantasy Creatures",
            description = "Soft mint, peach, lilac & warm gold with enchanted gem buttons.",
            surface = 0xFFF3FBF7,
            onSurface = 0xFF1E2D28,
            surfaceVariant = 0xFFE5F4EC,
            onSurfaceVariant = 0xFF395047,
            primary = 0xFF2B7A69,
            onPrimary = 0xFFFFFFFF,
            buttonContainer = 0xFFEADDF8,
            onButtonContainer = 0xFF2E1D47,
            outline = 0xFF729085,
            headerGradientStart = 0xFFD3F3E4,
            headerGradientEnd = 0xFFEADCF8,
            buttonStyle = IrisButtonStyle.ENCHANTED_GEM,
            sceneryType = IrisSceneryType.ENCHANTED_GLADE,
            isOptionalPack = false,
            estimatedPackSizeMb = 0.4,
            isDark = false,
            defaultCartoonGloss = 0.8f,
        )

        IrisThemeId.STORYBOOK -> IrisThemeSpec(
            id = IrisThemeId.STORYBOOK,
            displayName = "Storybook",
            description = "Warm cream paper, soft watercolour pastels & sepia ink.",
            surface = 0xFFFBF6EC,
            onSurface = 0xFF33261B,
            surfaceVariant = 0xFFF2E7D3,
            onSurfaceVariant = 0xFF594433,
            primary = 0xFF8C4E32,
            onPrimary = 0xFFFFFBF4,
            buttonContainer = 0xFFE8D9C0,
            onButtonContainer = 0xFF332415,
            outline = 0xFF93826B,
            headerGradientStart = 0xFFF7EBD6,
            headerGradientEnd = 0xFFEADBC4,
            buttonStyle = IrisButtonStyle.STORYBOOK_PAPER,
            sceneryType = IrisSceneryType.STORYBOOK_COTTAGE,
            isOptionalPack = true,
            estimatedPackSizeMb = 1.8,
            isDark = false,
            defaultCartoonGloss = 0.45f,
        )

        IrisThemeId.COMIC_POP -> IrisThemeSpec(
            id = IrisThemeId.COMIC_POP,
            displayName = "Comic Pop",
            description = "Balanced cheerful comic tones, crisp outlines & speech cards.",
            surface = 0xFFFFFDF5,
            onSurface = 0xFF1A1B24,
            surfaceVariant = 0xFFF3EFE0,
            onSurfaceVariant = 0xFF3C3E4F,
            primary = 0xFF1E5AA8,
            onPrimary = 0xFFFFFFFF,
            buttonContainer = 0xFFFFE082,
            onButtonContainer = 0xFF241D07,
            outline = 0xFF2A2D3D,
            headerGradientStart = 0xFFFFE699,
            headerGradientEnd = 0xFFCFE2FF,
            buttonStyle = IrisButtonStyle.COMIC_OUTLINE,
            sceneryType = IrisSceneryType.COMIC_HALFTONE,
            isOptionalPack = true,
            estimatedPackSizeMb = 1.6,
            isDark = false,
            defaultCartoonGloss = 0.65f,
        )

        IrisThemeId.NIGHT_SKY -> IrisThemeSpec(
            id = IrisThemeId.NIGHT_SKY,
            displayName = "Night Sky",
            description = "Deep navy, twilight purple & low-brightness blue-light-friendly surfaces.",
            surface = 0xFF111626,
            onSurface = 0xFFE6EAF5,
            surfaceVariant = 0xFF1C2338,
            onSurfaceVariant = 0xFFC2CAE0,
            primary = 0xFF9FB4FF,
            onPrimary = 0xFF101833,
            buttonContainer = 0xFF293252,
            onButtonContainer = 0xFFEAEEFA,
            outline = 0xFF646E91,
            headerGradientStart = 0xFF12182B,
            headerGradientEnd = 0xFF261E3D,
            buttonStyle = IrisButtonStyle.TWILIGHT_SOFT,
            sceneryType = IrisSceneryType.NIGHT_SKY_STARS,
            isOptionalPack = true,
            estimatedPackSizeMb = 1.5,
            isDark = true,
            defaultCartoonGloss = 0.5f,
        )

        IrisThemeId.NATURE -> IrisThemeSpec(
            id = IrisThemeId.NATURE,
            displayName = "Nature",
            description = "Calm woodland greens, soft ocean blues & warm sand.",
            surface = 0xFFF3F7F2,
            onSurface = 0xFF1D2B22,
            surfaceVariant = 0xFFE3ECE2,
            onSurfaceVariant = 0xFF3B4F41,
            primary = 0xFF2F6E4E,
            onPrimary = 0xFFFFFFFF,
            buttonContainer = 0xFFD4E7ED,
            onButtonContainer = 0xFF16323B,
            outline = 0xFF738B7C,
            headerGradientStart = 0xFFDCEEE2,
            headerGradientEnd = 0xFFD3E7F0,
            buttonStyle = IrisButtonStyle.NATURE_PEBBLE,
            sceneryType = IrisSceneryType.WOODLAND_COAST,
            isOptionalPack = true,
            estimatedPackSizeMb = 1.9,
            isDark = false,
            defaultCartoonGloss = 0.4f,
        )
    }

    fun allSpecs(): List<IrisThemeSpec> = IrisThemeId.entries.map { specFor(it) }

    /**
     * Resolves the main companion renderer for [themeId].
     * For [IrisThemeId.LITTLE_VIKING], wires in [Filament3dCompanionRenderer] when the user
     * has opted into 3D via [Companion3dConfig.enabled]; otherwise returns the calm 2D renderer.
     */
    fun companionRendererFor(
        themeId: IrisThemeId,
        companion3dConfig: Companion3dConfig = Companion3dConfig(),
        isLowEnergyMode: Boolean = false,
        companionVisible: Boolean = true,
        companionSilenced: Boolean = false,
        pausedForMemoryBudget: Boolean = false,
        memoryCheckSignal: Any? = null,
        activeMoodReaction: ActiveMoodReaction? = null,
        auroraNight: Boolean = false,
        isGroundingActive: Boolean = false,
        allowLowEnergy3d: Boolean = false,
        guidePresentDirection: GuidePresentDirection = GuidePresentDirection.NONE,
        sizeScale3d: Float = 1f,
        onFallbackLogged: ((String) -> Unit)? = null,
    ): CompanionRenderer {
        return if (themeId == IrisThemeId.LITTLE_VIKING && companion3dConfig.enabled) {
            Filament3dCompanionRenderer(
                customGlbPackPath = companion3dConfig.customGlbPackPath,
                isLowEnergyMode = isLowEnergyMode,
                companionVisible = companionVisible,
                companionSilenced = companionSilenced,
                pausedForMemoryBudget = pausedForMemoryBudget,
                memoryCheckSignal = memoryCheckSignal,
                activeMoodReaction = activeMoodReaction,
                auroraNight = auroraNight,
                isGroundingActive = isGroundingActive,
                allowLowEnergy3d = allowLowEnergy3d,
                guidePresentDirection = guidePresentDirection,
                sizeScale = sizeScale3d,
                onFallbackLogged = onFallbackLogged,
            )
        } else {
            ComposeLayeredCompanionRenderer
        }
    }
}

/**
 * Pure-Kotlin Comfort Rule:
 * Forces AnimationLevel.OFF whenever system "Remove animations" is enabled,
 * Low-Energy mode is active, or Safe Mode is active.
 */
fun resolveEffectiveAnimationLevel(
    setting: AnimationLevel,
    systemRemoveAnimations: Boolean,
    isLowEnergyMode: Boolean,
    isSafeMode: Boolean,
): AnimationLevel {
    if (systemRemoveAnimations || isLowEnergyMode || isSafeMode) {
        return AnimationLevel.OFF
    }
    return setting
}

private fun linearizeChannel(channelByte: Long): Double {
    val srgb = (channelByte and 0xFFL).toDouble() / 255.0
    return if (srgb <= 0.04045) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
}

private fun relativeLuminance(argb: Long): Double {
    val r = linearizeChannel(argb shr 16)
    val g = linearizeChannel(argb shr 8)
    val b = linearizeChannel(argb)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/**
 * Pure-Kotlin WCAG 2.1 contrast ratio helper.
 */
fun computeContrastRatio(fgArgb: Long, bgArgb: Long): Double {
    val l1 = relativeLuminance(fgArgb)
    val l2 = relativeLuminance(bgArgb)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

/**
 * Verifies WCAG AA contrast across normal text (>= 4.5) and large text / buttons (>= 3.0).
 */
fun verifyThemeWcagContrast(spec: IrisThemeSpec): Boolean {
    val bodyTextRatio = computeContrastRatio(spec.onSurface, spec.surface)
    val variantTextRatio = computeContrastRatio(spec.onSurfaceVariant, spec.surfaceVariant)
    val primaryButtonRatio = computeContrastRatio(spec.onPrimary, spec.primary)
    val containerButtonRatio = computeContrastRatio(spec.onButtonContainer, spec.buttonContainer)
    return bodyTextRatio >= 4.5 &&
        variantTextRatio >= 4.5 &&
        primaryButtonRatio >= 3.0 &&
        containerButtonRatio >= 3.0
}

/**
 * WCAG 2.1 non-text contrast (1.4.11): the outline colour must reach 3:1 against both
 * the surface and the surface-variant colours it is drawn on.
 */
fun verifyThemeOutlineContrast(spec: IrisThemeSpec): Boolean =
    computeContrastRatio(spec.outline, spec.surface) >= 3.0 &&
        computeContrastRatio(spec.outline, spec.surfaceVariant) >= 3.0
