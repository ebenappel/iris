package au.iris.local.ui.theme

import android.provider.Settings
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisSkinCatalog
import au.iris.local.theme.IrisSkinTokens
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeComfortSettings
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.IrisThemeSpec
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class IrisThemeOption(val label: String, val subtitle: String) {
    SYSTEM_DEFAULT(
        label = "System default",
        subtitle = "Warm Eucalyptus by day, Soft Slate at night",
    ),
    WARM_EUCALYPTUS(
        label = "Warm Eucalyptus",
        subtitle = "Soft muted paper and gentle sage (light)",
    ),
    SOFT_SLATE(
        label = "Soft Slate",
        subtitle = "Calm low-glare slate and muted eucalyptus (dark)",
    ),
    CANBERRA_EVENING(
        label = "Canberra Evening",
        subtitle = "Low-blue warm charcoal for evening comfort",
    ),
}

private val WarmEucalyptusPalette = lightColorScheme(
    primary = Color(0xFF4E6B5C),
    onPrimary = Color(0xFFF7F6F2),
    primaryContainer = Color(0xFFD8E2DA),
    onPrimaryContainer = Color(0xFF213329),
    secondary = Color(0xFF64736A),
    onSecondary = Color(0xFFF7F6F2),
    secondaryContainer = Color(0xFFE5E9E4),
    onSecondaryContainer = Color(0xFF26302B),
    tertiary = Color(0xFF7B6B58),
    onTertiary = Color(0xFFFBF9F5),
    background = Color(0xFFF4F1EA),
    onBackground = Color(0xFF232925),
    surface = Color(0xFFF4F1EA),
    onSurface = Color(0xFF232925),
    surfaceVariant = Color(0xFFE8E3D9),
    onSurfaceVariant = Color(0xFF525A55),
    outline = Color(0xFFB5B0A4),
    error = Color(0xFF9C4D46),
    onError = Color(0xFFFCF8F7),
)

private val WarmEucalyptusLowEnergyPalette = lightColorScheme(
    primary = Color(0xFF5D7267),
    onPrimary = Color(0xFFF6F4EF),
    primaryContainer = Color(0xFFE2E6E0),
    onPrimaryContainer = Color(0xFF2B3530),
    secondary = Color(0xFF6B756F),
    onSecondary = Color(0xFFF6F4EF),
    secondaryContainer = Color(0xFFEAE7DF),
    onSecondaryContainer = Color(0xFF2D332F),
    background = Color(0xFFF1EEE6),
    onBackground = Color(0xFF2C312E),
    surface = Color(0xFFF1EEE6),
    onSurface = Color(0xFF2C312E),
    surfaceVariant = Color(0xFFE6E1D7),
    onSurfaceVariant = Color(0xFF585F5A),
    outline = Color(0xFFBDB8AC),
    error = Color(0xFF91554F),
    onError = Color(0xFFFAF6F5),
)

private val SoftSlatePalette = darkColorScheme(
    primary = Color(0xFF8FB09E),
    onPrimary = Color(0xFF15221B),
    primaryContainer = Color(0xFF2C3C34),
    onPrimaryContainer = Color(0xFFD6E5DC),
    secondary = Color(0xFF9AA8A0),
    onSecondary = Color(0xFF1B231F),
    secondaryContainer = Color(0xFF293036),
    onSecondaryContainer = Color(0xFFDCE2DE),
    tertiary = Color(0xFFB5A48E),
    onTertiary = Color(0xFF262018),
    background = Color(0xFF181C20),
    onBackground = Color(0xFFE3E6E2),
    surface = Color(0xFF181C20),
    onSurface = Color(0xFFE3E6E2),
    surfaceVariant = Color(0xFF23282E),
    onSurfaceVariant = Color(0xFFA2ACA6),
    outline = Color(0xFF4B545B),
    error = Color(0xFFC98680),
    onError = Color(0xFF2B1412),
)

private val SoftSlateLowEnergyPalette = darkColorScheme(
    primary = Color(0xFF869D91),
    onPrimary = Color(0xFF171E1A),
    primaryContainer = Color(0xFF2A3430),
    onPrimaryContainer = Color(0xFFD2DBD6),
    secondary = Color(0xFF939C97),
    onSecondary = Color(0xFF1A201D),
    secondaryContainer = Color(0xFF252A2F),
    onSecondaryContainer = Color(0xFFD5DBD8),
    background = Color(0xFF16191C),
    onBackground = Color(0xFFDADDD9),
    surface = Color(0xFF16191C),
    onSurface = Color(0xFFDADDD9),
    surfaceVariant = Color(0xFF20252A),
    onSurfaceVariant = Color(0xFF9AA29D),
    outline = Color(0xFF474E54),
    error = Color(0xFFBC8580),
    onError = Color(0xFF281614),
)

private val CanberraEveningPalette = darkColorScheme(
    primary = Color(0xFFC6986E),
    onPrimary = Color(0xFF261A10),
    primaryContainer = Color(0xFF3E2E21),
    onPrimaryContainer = Color(0xFFEEDCC8),
    secondary = Color(0xFFB49F87),
    onSecondary = Color(0xFF231C14),
    secondaryContainer = Color(0xFF2C251E),
    onSecondaryContainer = Color(0xFFE6D9CA),
    tertiary = Color(0xFF9FA88D),
    onTertiary = Color(0xFF1E2218),
    background = Color(0xFF161310),
    onBackground = Color(0xFFE7DDD0),
    surface = Color(0xFF161310),
    onSurface = Color(0xFFE7DDD0),
    surfaceVariant = Color(0xFF241E19),
    onSurfaceVariant = Color(0xFFB3A697),
    outline = Color(0xFF564A3E),
    error = Color(0xFFC98A7A),
    onError = Color(0xFF2B1611),
)

fun resolveColorScheme(
    option: IrisThemeOption,
    systemDark: Boolean,
    lowEnergyMode: Boolean,
): ColorScheme {
    val useDark = when (option) {
        IrisThemeOption.SYSTEM_DEFAULT -> systemDark
        IrisThemeOption.WARM_EUCALYPTUS -> false
        IrisThemeOption.SOFT_SLATE -> true
        IrisThemeOption.CANBERRA_EVENING -> true
    }
    return when {
        option == IrisThemeOption.CANBERRA_EVENING -> CanberraEveningPalette
        useDark && lowEnergyMode -> SoftSlateLowEnergyPalette
        useDark -> SoftSlatePalette
        lowEnergyMode -> WarmEucalyptusLowEnergyPalette
        else -> WarmEucalyptusPalette
    }
}

fun buildIrisTypography(bodyFontSizeSp: Int): Typography {
    val clamped = bodyFontSizeSp.coerceIn(16, 22)
    val lineHeight = (clamped + 7).sp
    return Typography(
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (clamped + 4).sp,
            lineHeight = (clamped + 10).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (clamped + 1).sp,
            lineHeight = (clamped + 7).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = clamped.sp,
            lineHeight = lineHeight,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (clamped - 1).coerceAtLeast(15).sp,
            lineHeight = (clamped + 5).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (clamped - 1).coerceAtLeast(15).sp,
            lineHeight = (clamped + 4).sp,
        ),
    )
}

fun colorSchemeFromSpec(spec: IrisThemeSpec): ColorScheme {
    return if (spec.isDark) {
        darkColorScheme(
            primary = Color(spec.primary),
            onPrimary = Color(spec.onPrimary),
            primaryContainer = Color(spec.buttonContainer),
            onPrimaryContainer = Color(spec.onButtonContainer),
            secondary = Color(spec.primary),
            onSecondary = Color(spec.onPrimary),
            secondaryContainer = Color(spec.surfaceVariant),
            onSecondaryContainer = Color(spec.onSurfaceVariant),
            background = Color(spec.surface),
            onBackground = Color(spec.onSurface),
            surface = Color(spec.surface),
            onSurface = Color(spec.onSurface),
            surfaceVariant = Color(spec.surfaceVariant),
            onSurfaceVariant = Color(spec.onSurfaceVariant),
            outline = Color(spec.outline),
        )
    } else {
        lightColorScheme(
            primary = Color(spec.primary),
            onPrimary = Color(spec.onPrimary),
            primaryContainer = Color(spec.buttonContainer),
            onPrimaryContainer = Color(spec.onButtonContainer),
            secondary = Color(spec.primary),
            onSecondary = Color(spec.onPrimary),
            secondaryContainer = Color(spec.surfaceVariant),
            onSecondaryContainer = Color(spec.onSurfaceVariant),
            background = Color(spec.surface),
            onBackground = Color(spec.onSurface),
            surface = Color(spec.surface),
            onSurface = Color(spec.onSurface),
            surfaceVariant = Color(spec.surfaceVariant),
            onSurfaceVariant = Color(spec.onSurfaceVariant),
            outline = Color(spec.outline),
        )
    }
}

/** Cards and panels let about 40% of the scenery show through. Dialogs and sheets stay solid. */
private const val SEE_THROUGH_ALPHA = 0.60f

private fun seeThroughColors(base: ColorScheme): ColorScheme {
    val panel = base.surface.copy(alpha = SEE_THROUGH_ALPHA)
    val variant = base.surfaceVariant.copy(alpha = SEE_THROUGH_ALPHA)
    return base.copy(
        background = Color.Transparent,
        surface = panel,
        surfaceVariant = variant,
        surfaceContainerLowest = panel,
        surfaceContainer = panel,
        surfaceContainerHighest = variant,
    )
}

fun skinShapes(tokens: IrisSkinTokens): Shapes = Shapes(
    extraSmall = RoundedCornerShape(tokens.smallCornerDp.dp),
    small = RoundedCornerShape(tokens.smallCornerDp.dp),
    medium = RoundedCornerShape(tokens.mediumCornerDp.dp),
    large = RoundedCornerShape(tokens.largeCornerDp.dp),
    extraLarge = RoundedCornerShape(tokens.largeCornerDp.dp),
)

@Composable
fun IrisLocalTheme(
    themeOption: IrisThemeOption,
    bodyFontSizeSp: Int,
    lowEnergyMode: Boolean,
    themeComfortSettings: IrisThemeComfortSettings = IrisThemeComfortSettings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    remember(context) { IrisSkinState.ensureLoaded(context) }
    val systemRemoveAnimations = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    val skinSpec = if (themeComfortSettings.activeTheme != IrisThemeId.CALM && !lowEnergyMode) {
        IrisThemeCatalog.specFor(
            id = themeComfortSettings.activeTheme,
            littleVikingAuroraNight = themeComfortSettings.littleVikingAuroraNight,
        )
    } else {
        null
    }
    val tokens = skinSpec?.let { IrisSkinCatalog.tokensFor(it) }
    val fullSkin = tokens != null && tokens.isFullSkin

    val baseColors = if (skinSpec != null) {
        colorSchemeFromSpec(skinSpec)
    } else {
        resolveColorScheme(themeOption, systemDark, lowEnergyMode)
    }
    val colors = if (fullSkin) seeThroughColors(baseColors) else baseColors
    val shapes = if (tokens != null && fullSkin) skinShapes(tokens) else Shapes()
    val typography = buildIrisTypography(bodyFontSizeSp)

    val squishDepth = if (themeComfortSettings.animationLevel == AnimationLevel.OFF) {
        0f
    } else {
        0.04f + 0.08f * themeComfortSettings.cartoonIntensity.coerceIn(0f, 1f)
    }

    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = shapes,
    ) {
        val defaultIndication = LocalIndication.current
        val indication = if (fullSkin && squishDepth > 0f && !systemRemoveAnimations) {
            remember(squishDepth) { IrisSquishIndication(squishDepth) }
        } else {
            defaultIndication
        }
        CompositionLocalProvider(
            LocalIrisSkin provides tokens,
            LocalIndication provides indication,
        ) {
            if (tokens != null && fullSkin) {
                IrisSkinBackdrop(
                    tokens = tokens,
                    detail = IrisSkinState.backgroundDetail,
                    content = { IrisSquishRoot(content) },
                )
            } else {
                content()
            }
        }
    }
}
