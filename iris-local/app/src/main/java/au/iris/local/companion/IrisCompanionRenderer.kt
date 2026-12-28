package au.iris.local.companion

import android.content.Context
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import au.iris.local.companion.guide.GuidePresentDirection
import au.iris.local.system.MemoryBudgetManager
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import au.iris.local.ui.theme.IrisLooks
import au.iris.local.ui.theme.IrisSkinState
import au.iris.local.ui.theme.LocalIrisSkin
import au.iris.local.ui.theme.rememberKitBitmap
import au.iris.local.ui.theme.IrisSquishyPillButton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class CompanionState(val statusLabel: String) {
    IDLE("Ready beside you"),
    LISTENING("Listening gently..."),
    THINKING("Thinking calmly..."),
    TALKING("Speaking aloud"),
    CELEBRATING("Lovely — well done!"),
    SLEEPY("Resting quietly"),
}

/**
 * Plug-in interface so future renderers (e.g. optional .riv or Phase 13F 3D)
 * can replace or augment the 2D Canvas companion without changing app logic.
 */
interface CompanionRenderer {
    @Composable
    fun RenderAvatar(
        themeId: IrisThemeId,
        companionState: CompanionState,
        effectiveAnimationLevel: AnimationLevel,
        isSpeaking: Boolean,
        cartoonIntensity: Float,
        size: Dp,
        modifier: Modifier,
    )
}

object ComposeLayeredCompanionRenderer : CompanionRenderer {
    @Composable
    override fun RenderAvatar(
        themeId: IrisThemeId,
        companionState: CompanionState,
        effectiveAnimationLevel: AnimationLevel,
        isSpeaking: Boolean,
        cartoonIntensity: Float,
        size: Dp,
        modifier: Modifier,
    ) {
        ComposeLayeredCompanionAvatar(
            themeId = themeId,
            companionState = companionState,
            effectiveAnimationLevel = effectiveAnimationLevel,
            isSpeaking = isSpeaking,
            cartoonIntensity = cartoonIntensity,
            size = size,
            modifier = modifier,
        )
    }
}

/**
 * Minimum free device RAM (in MB) required before launching the native Filament 3D companion
 * on the main dashboard. Below this threshold Iris gracefully falls back to the calm 2D companion.
 */
const val MIN_MAIN_FILAMENT_RAM_MB = MemoryBudgetManager.COMPANION_3D_RAM_FLOOR_MB

data class FilamentCompanionFallbackDecision(
    val useFilament3d: Boolean,
    val fallbackReason: String?,
    val lowEnergy3dPacing: Boolean = false,
)

/**
 * Pure-Kotlin gate deciding whether the main-screen Filament 3D companion may render or must
 * gracefully fall back to the calm 2D companion.
 */
fun evaluateFilamentMainCompanion(
    themeId: IrisThemeId,
    effectiveAnimationLevel: AnimationLevel,
    availableRamMb: Long,
    isLowEnergyMode: Boolean = false,
    companionVisible: Boolean = true,
    companionSilenced: Boolean = false,
    filamentOptInEnabled: Boolean = true,
    pausedForMemoryBudget: Boolean = false,
    minRamMb: Long = MIN_MAIN_FILAMENT_RAM_MB,
    allowLowEnergy3d: Boolean = false,
): FilamentCompanionFallbackDecision {
    if (!filamentOptInEnabled) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Native 3D Companion opt-in is off; using calm 2D companion.",
        )
    }
    if (themeId != IrisThemeId.LITTLE_VIKING) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Native 3D Companion is only available for Little Viking; using calm 2D companion.",
        )
    }
    if (!companionVisible) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Companion is hidden; pausing Filament and releasing GPU resources.",
        )
    }
    if (companionSilenced) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Companion is silenced; pausing Filament and releasing GPU resources.",
        )
    }
    if (isLowEnergyMode && !allowLowEnergy3d) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Low-Energy Mode is active; bypassing Filament for calm 2D companion.",
        )
    }
    if (effectiveAnimationLevel == AnimationLevel.OFF) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "AnimationLevel is OFF; bypassing Filament for calm 2D companion.",
        )
    }
    if (pausedForMemoryBudget) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Pausing 3D companion while Gemma uses device memory; showing calm 2D companion.",
        )
    }
    if (availableRamMb < minRamMb) {
        return FilamentCompanionFallbackDecision(
            useFilament3d = false,
            fallbackReason = "Free device RAM (${availableRamMb} MB) is below safe 3D threshold (${minRamMb} MB); falling back to 2D companion.",
        )
    }
    return FilamentCompanionFallbackDecision(
        useFilament3d = true,
        fallbackReason = null,
        lowEnergy3dPacing = isLowEnergyMode && allowLowEnergy3d,
    )
}

/**
 * Main-screen native Filament 3D companion renderer (VB06).
 * Inspects comfort controls (Low-Energy Mode, AnimationLevel.OFF, hidden/silenced),
 * memory-planner pauses, and live MemoryBudgetManager readings before launching Filament;
 * otherwise delegates cleanly to the 2D avatar.
 */
class Filament3dCompanionRenderer(
    private val customGlbPackPath: String? = null,
    private val isLowEnergyMode: Boolean = false,
    private val companionVisible: Boolean = true,
    private val companionSilenced: Boolean = false,
    private val pausedForMemoryBudget: Boolean = false,
    private val memoryCheckSignal: Any? = null,
    private val activeMoodReaction: ActiveMoodReaction? = null,
    private val auroraNight: Boolean = false,
    private val isGroundingActive: Boolean = false,
    private val allowLowEnergy3d: Boolean = false,
    private val guidePresentDirection: GuidePresentDirection = GuidePresentDirection.NONE,
    private val sizeScale: Float = 1f,
    private val fallbackRenderer: CompanionRenderer = ComposeLayeredCompanionRenderer,
    private val availableRamMbProvider: (Context) -> Long = { ctx ->
        MemoryBudgetManager.readAvailableRamMb(ctx)
    },
    private val onFallbackLogged: ((String) -> Unit)? = null,
) : CompanionRenderer {
    @Composable
    override fun RenderAvatar(
        themeId: IrisThemeId,
        companionState: CompanionState,
        effectiveAnimationLevel: AnimationLevel,
        isSpeaking: Boolean,
        cartoonIntensity: Float,
        size: Dp,
        modifier: Modifier,
    ) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val drawingTheme = CompanionAvatarPrefs.drawingThemeFor(context, themeId)
        var runtimeFallbackReason by remember(customGlbPackPath, drawingTheme) {
            mutableStateOf<String?>(null)
        }
        var availableRamMb by remember(context) {
            mutableStateOf(availableRamMbProvider(context))
        }

        DisposableEffect(lifecycleOwner, context) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    availableRamMb = availableRamMbProvider(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(
            context,
            drawingTheme,
            effectiveAnimationLevel,
            isLowEnergyMode,
            companionVisible,
            companionSilenced,
            pausedForMemoryBudget,
            memoryCheckSignal,
        ) {
            availableRamMb = availableRamMbProvider(context)
        }

        val decision = evaluateFilamentMainCompanion(
            themeId = drawingTheme,
            effectiveAnimationLevel = effectiveAnimationLevel,
            availableRamMb = availableRamMb,
            isLowEnergyMode = isLowEnergyMode,
            companionVisible = companionVisible,
            companionSilenced = companionSilenced,
            filamentOptInEnabled = true,
            pausedForMemoryBudget = pausedForMemoryBudget,
            allowLowEnergy3d = allowLowEnergy3d,
        )
        val effectiveFallbackReason = decision.fallbackReason ?: runtimeFallbackReason

        LaunchedEffect(effectiveFallbackReason) {
            val reason = effectiveFallbackReason
            if (reason != null) {
                Log.d(TAG, "Filament 3D companion fallback to 2D: $reason")
                onFallbackLogged?.invoke(reason)
            }
        }

        if (decision.useFilament3d && runtimeFallbackReason == null) {
            FilamentCompanionSpikeHost(
                customGlbPackPath = customGlbPackPath,
                effectiveAnimationLevel = effectiveAnimationLevel,
                companionState = companionState,
                isSpeaking = isSpeaking && !companionSilenced,
                size = size * sizeScale,
                onFallbackTo2d = { reason ->
                    runtimeFallbackReason = reason
                },
                modifier = modifier,
                showDiagnostics = false,
                moodReaction = activeMoodReaction,
                auroraNight = auroraNight,
                isGroundingActive = isGroundingActive,
                lowEnergy3dPacing = decision.lowEnergy3dPacing,
                guidePresentDirection = guidePresentDirection,
            )
        } else {
            fallbackRenderer.RenderAvatar(
                themeId = themeId,
                companionState = companionState,
                effectiveAnimationLevel = effectiveAnimationLevel,
                isSpeaking = isSpeaking && !companionSilenced,
                cartoonIntensity = cartoonIntensity,
                size = size,
                modifier = modifier,
            )
        }
    }

    companion object {
        private const val TAG = "Filament3dCompanion"
    }
}

/**
 * Pure-Kotlin offline lip-sync openness calculator driven by OfflineSpeechOutput / TTS speaking state.
 * Returns 0f when not speaking or when animations are OFF; returns 0.25f..1f while speaking.
 */
fun computeLipSyncOpenness(
    isSpeaking: Boolean,
    pulsePhase: Float,
    animationsEnabled: Boolean,
): Float {
    if (!isSpeaking || !animationsEnabled) return 0f
    val wave = abs(sin(pulsePhase * PI.toFloat()))
    return (0.25f + 0.75f * wave).coerceIn(0f, 1f)
}

@Composable
fun ComposeLayeredCompanionAvatar(
    themeId: IrisThemeId,
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    isSpeaking: Boolean,
    cartoonIntensity: Float = 0.7f,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val avatarContext = LocalContext.current
    val drawingTheme = CompanionAvatarPrefs.drawingThemeFor(avatarContext, themeId)
    val skin = LocalIrisSkin.current
    val vikingKit = if (skin != null && skin.isFullSkin && drawingTheme == IrisThemeId.LITTLE_VIKING) {
        IrisLooks.lookFor(skin.id, IrisSkinState.backgroundLook(skin.id.name))?.kit
    } else {
        null
    }
    val kitAvatarBitmap = rememberKitBitmap(vikingKit, "avatar", maxDimPx = 512)
        ?: rememberKitBitmap(vikingKit, "badge", maxDimPx = 512)
    val animationsEnabled = effectiveAnimationLevel != AnimationLevel.OFF
    val isFull = effectiveAnimationLevel == AnimationLevel.FULL

    val breathTarget = if (!animationsEnabled) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "companionBreath")
        val breath by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (isFull) 2200 else 3200,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breathValue",
        )
        breath
    }

    val talkPulse = if (animationsEnabled && isSpeaking) {
        val transition = rememberInfiniteTransition(label = "companionLipSync")
        val pulse by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "lipSyncPhase",
        )
        pulse
    } else {
        0f
    }

    val stateBounce by animateFloatAsState(
        targetValue = when (companionState) {
            CompanionState.CELEBRATING -> if (animationsEnabled) 1f else 0f
            CompanionState.LISTENING -> if (animationsEnabled) 0.5f else 0f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "companionStateBounce",
    )

    val lipOpenness = computeLipSyncOpenness(
        isSpeaking = isSpeaking || companionState == CompanionState.TALKING,
        pulsePhase = talkPulse,
        animationsEnabled = animationsEnabled,
    )

    val bobOffsetFraction = if (animationsEnabled) {
        (breathTarget - 0.5f) * (if (isFull) 0.05f else 0.025f) - stateBounce * 0.04f
    } else {
        0f
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f + this.size.height * bobOffsetFraction)
        val radius = this.size.minDimension * 0.38f
        val glossAlpha = cartoonIntensity.coerceIn(0f, 1f) * 0.45f

        drawCompanionRing(drawingTheme, vikingKit, kitAvatarBitmap)
        when (drawingTheme) {
            IrisThemeId.CALM -> drawCalmBreathingOrb(
                center = center,
                radius = radius,
                breath = breathTarget,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.PIXAR_POP -> drawPixarPopMarshmallow(
                center = center,
                radius = radius,
                glossAlpha = glossAlpha,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.LITTLE_VIKING -> drawLittleVikingBuddy(
                center = center,
                radius = radius,
                glossAlpha = glossAlpha,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.FANTASY_CREATURES -> drawFantasyDragonBuddy(
                center = center,
                radius = radius,
                glossAlpha = glossAlpha,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.STORYBOOK -> drawStorybookLanternCreature(
                center = center,
                radius = radius,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.COMIC_POP -> drawComicPopCapeSprite(
                center = center,
                radius = radius,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.NIGHT_SKY -> drawNightSkyCrescentStar(
                center = center,
                radius = radius,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
            IrisThemeId.NATURE -> drawNatureTurtleBuddy(
                center = center,
                radius = radius,
                lipOpenness = lipOpenness,
                companionState = companionState,
            )
        }
    }
}

private fun DrawScope.drawCalmBreathingOrb(
    center: Offset,
    radius: Float,
    breath: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    val auraRadius = radius * (1.12f + breath * 0.08f)
    drawCircle(
        color = Color(0xFFD8E2DA),
        radius = auraRadius,
        center = center,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7CA38E), Color(0xFF4E6B5C)),
            center = center - Offset(radius * 0.2f, radius * 0.2f),
            radius = radius * 1.2f,
        ),
        radius = radius,
        center = center,
    )
    drawGentleEyesAndMouth(
        center = center,
        radius = radius,
        eyeColor = Color(0xFFF7F6F2),
        mouthColor = Color(0xFFF7F6F2),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = false,
    )
}

private fun DrawScope.drawPixarPopMarshmallow(
    center: Offset,
    radius: Float,
    glossAlpha: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    // Pastel teal headphones band
    drawArc(
        color = Color(0xFF3FB8AF),
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 1.06f, center.y - radius * 1.06f),
        size = Size(radius * 2.12f, radius * 2.0f),
        style = Stroke(width = radius * 0.16f, cap = StrokeCap.Round),
    )
    // Ear cups
    drawCircle(Color(0xFF2B9A92), radius = radius * 0.26f, center = Offset(center.x - radius * 1.02f, center.y))
    drawCircle(Color(0xFF2B9A92), radius = radius * 0.26f, center = Offset(center.x + radius * 1.02f, center.y))

    // Peach-and-pink marshmallow body
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFD6C9), Color(0xFFFFB6CE)),
            startY = center.y - radius,
            endY = center.y + radius,
        ),
        radius = radius,
        center = center,
    )
    // Soft specular gloss
    if (glossAlpha > 0.02f) {
        drawOval(
            color = Color.White.copy(alpha = glossAlpha),
            topLeft = Offset(center.x - radius * 0.55f, center.y - radius * 0.78f),
            size = Size(radius * 0.7f, radius * 0.32f),
        )
    }
    // Rosy cheeks
    drawCircle(Color(0xFFFF8AA5).copy(alpha = 0.55f), radius * 0.16f, Offset(center.x - radius * 0.5f, center.y + radius * 0.14f))
    drawCircle(Color(0xFFFF8AA5).copy(alpha = 0.55f), radius * 0.16f, Offset(center.x + radius * 0.5f, center.y + radius * 0.14f))

    drawGentleEyesAndMouth(
        center = center,
        radius = radius,
        eyeColor = Color(0xFF2A1E30),
        mouthColor = Color(0xFF2A1E30),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
    // Floating heart-sparkle
    drawCircle(
        color = Color(0xFFFF7AA8),
        radius = radius * 0.14f,
        center = Offset(center.x + radius * 0.85f, center.y - radius * 0.85f),
    )
}

private fun DrawScope.drawLittleVikingBuddy(
    center: Offset,
    radius: Float,
    glossAlpha: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    // Warm amber coat
    drawRoundRect(
        color = Color(0xFFD98A3C),
        topLeft = Offset(center.x - radius * 0.78f, center.y + radius * 0.35f),
        size = Size(radius * 1.56f, radius * 0.72f),
        cornerRadius = CornerRadius(radius * 0.35f, radius * 0.35f),
    )
    // Face
    drawCircle(color = Color(0xFFF6D2B5), radius = radius * 0.86f, center = center)
    // Curly ginger beard
    drawArc(
        color = Color(0xFFD66A2C),
        startAngle = 10f,
        sweepAngle = 160f,
        useCenter = true,
        topLeft = Offset(center.x - radius * 0.82f, center.y + radius * 0.02f),
        size = Size(radius * 1.64f, radius * 1.02f),
    )
    // Round wooden helmet with stubby rounded horns (strictly non-violent)
    drawCircle(Color(0xFFF2E6D8), radius = radius * 0.2f, center = Offset(center.x - radius * 0.88f, center.y - radius * 0.42f))
    drawCircle(Color(0xFFF2E6D8), radius = radius * 0.2f, center = Offset(center.x + radius * 0.88f, center.y - radius * 0.42f))
    drawArc(
        color = Color(0xFF7A4B2A),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - radius * 0.88f, center.y - radius * 1.02f),
        size = Size(radius * 1.76f, radius * 1.15f),
    )
    // Fur trim
    drawRoundRect(
        color = Color(0xFFF4EDE4),
        topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.52f),
        size = Size(radius * 1.84f, radius * 0.22f),
        cornerRadius = CornerRadius(radius * 0.11f, radius * 0.11f),
    )
    if (glossAlpha > 0.02f) {
        drawOval(
            color = Color.White.copy(alpha = glossAlpha * 0.7f),
            topLeft = Offset(center.x - radius * 0.45f, center.y - radius * 0.86f),
            size = Size(radius * 0.6f, radius * 0.22f),
        )
    }
    // Soft glowing lantern on side
    drawCircle(
        color = Color(0xFFFFD56B).copy(alpha = 0.55f),
        radius = radius * 0.24f,
        center = Offset(center.x + radius * 0.95f, center.y + radius * 0.45f),
    )
    drawCircle(
        color = Color(0xFFFFE599),
        radius = radius * 0.13f,
        center = Offset(center.x + radius * 0.95f, center.y + radius * 0.45f),
    )
    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.85f,
        eyeColor = Color(0xFF2D2118),
        mouthColor = Color(0xFF5A2B14),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
}

private fun DrawScope.drawFantasyDragonBuddy(
    center: Offset,
    radius: Float,
    glossAlpha: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    // Tiny wings
    drawOval(
        color = Color(0xFFEADDF8),
        topLeft = Offset(center.x - radius * 1.15f, center.y - radius * 0.25f),
        size = Size(radius * 0.45f, radius * 0.65f),
    )
    drawOval(
        color = Color(0xFFEADDF8),
        topLeft = Offset(center.x + radius * 0.7f, center.y - radius * 0.25f),
        size = Size(radius * 0.45f, radius * 0.65f),
    )
    // Mint-green baby dragon head/body
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFA8E6CF), Color(0xFF7AD1B4)),
            startY = center.y - radius,
            endY = center.y + radius,
        ),
        radius = radius * 0.94f,
        center = center,
    )
    // Soft peach belly
    drawOval(
        color = Color(0xFFFFD8C8),
        topLeft = Offset(center.x - radius * 0.52f, center.y + radius * 0.22f),
        size = Size(radius * 1.04f, radius * 0.65f),
    )
    // Tiny golden horn + flower
    val hornPath = Path().apply {
        moveTo(center.x - radius * 0.14f, center.y - radius * 0.84f)
        lineTo(center.x, center.y - radius * 1.22f)
        lineTo(center.x + radius * 0.14f, center.y - radius * 0.84f)
        close()
    }
    drawPath(hornPath, color = Color(0xFFFFD166))
    drawCircle(Color(0xFFFFB6CE), radius = radius * 0.12f, center = Offset(center.x + radius * 0.16f, center.y - radius * 0.95f))

    if (glossAlpha > 0.02f) {
        drawOval(
            color = Color.White.copy(alpha = glossAlpha * 0.8f),
            topLeft = Offset(center.x - radius * 0.48f, center.y - radius * 0.72f),
            size = Size(radius * 0.58f, radius * 0.26f),
        )
    }
    // Rosy cheeks
    drawCircle(Color(0xFFFF9EB5).copy(alpha = 0.5f), radius * 0.15f, Offset(center.x - radius * 0.48f, center.y + radius * 0.12f))
    drawCircle(Color(0xFFFF9EB5).copy(alpha = 0.5f), radius * 0.15f, Offset(center.x + radius * 0.48f, center.y + radius * 0.12f))

    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.92f,
        eyeColor = Color(0xFF1E2D28),
        mouthColor = Color(0xFF1E2D28),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
}

private fun DrawScope.drawStorybookLanternCreature(
    center: Offset,
    radius: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    drawCircle(color = Color(0xFFFFE4A8).copy(alpha = 0.45f), radius = radius * 1.15f, center = center)
    drawRoundRect(
        color = Color(0xFFF2D7A8),
        topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.88f),
        size = Size(radius * 1.64f, radius * 1.76f),
        cornerRadius = CornerRadius(radius * 0.5f, radius * 0.5f),
    )
    drawRoundRect(
        color = Color(0xFF8C4E32),
        topLeft = Offset(center.x - radius * 0.6f, center.y - radius * 1.04f),
        size = Size(radius * 1.2f, radius * 0.26f),
        cornerRadius = CornerRadius(radius * 0.12f, radius * 0.12f),
    )
    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.85f,
        eyeColor = Color(0xFF33261B),
        mouthColor = Color(0xFF33261B),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
}

private fun DrawScope.drawComicPopCapeSprite(
    center: Offset,
    radius: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    // Friendly cape behind
    val capePath = Path().apply {
        moveTo(center.x - radius * 0.8f, center.y)
        lineTo(center.x - radius * 1.05f, center.y + radius * 0.95f)
        lineTo(center.x + radius * 1.05f, center.y + radius * 0.95f)
        lineTo(center.x + radius * 0.8f, center.y)
        close()
    }
    drawPath(capePath, color = Color(0xFF1E5AA8))
    // Body with crisp comic outline
    drawCircle(color = Color(0xFFFFE082), radius = radius * 0.9f, center = center)
    drawCircle(color = Color(0xFF1A1B24), radius = radius * 0.9f, center = center, style = Stroke(width = 4f))
    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.88f,
        eyeColor = Color(0xFF1A1B24),
        mouthColor = Color(0xFF1A1B24),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
}

private fun DrawScope.drawNightSkyCrescentStar(
    center: Offset,
    radius: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    drawCircle(color = Color(0xFF293252), radius = radius * 1.12f, center = center)
    drawCircle(color = Color(0xFF9FB4FF), radius = radius * 0.92f, center = center)
    drawCircle(color = Color(0xFFEAF0FF), radius = radius * 0.12f, center = Offset(center.x + radius * 0.8f, center.y - radius * 0.78f))
    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.88f,
        eyeColor = Color(0xFF111626),
        mouthColor = Color(0xFF111626),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = false,
    )
}

private fun DrawScope.drawNatureTurtleBuddy(
    center: Offset,
    radius: Float,
    lipOpenness: Float,
    companionState: CompanionState,
) {
    // Soft ocean mist aura
    drawCircle(color = Color(0xFFD4E7ED), radius = radius * 1.1f, center = center)
    // Woodland shell
    drawCircle(color = Color(0xFF2F6E4E), radius = radius * 0.94f, center = center)
    // Gentle face
    drawCircle(color = Color(0xFFA7D3B8), radius = radius * 0.76f, center = center)
    drawGentleEyesAndMouth(
        center = center,
        radius = radius * 0.76f,
        eyeColor = Color(0xFF1D2B22),
        mouthColor = Color(0xFF1D2B22),
        lipOpenness = lipOpenness,
        sleepy = companionState == CompanionState.SLEEPY,
        sparkle = true,
    )
}

private fun DrawScope.drawGentleEyesAndMouth(
    center: Offset,
    radius: Float,
    eyeColor: Color,
    mouthColor: Color,
    lipOpenness: Float,
    sleepy: Boolean,
    sparkle: Boolean,
) {
    val leftEye = Offset(center.x - radius * 0.3f, center.y - radius * 0.1f)
    val rightEye = Offset(center.x + radius * 0.3f, center.y - radius * 0.1f)
    val eyeRadius = radius * 0.12f

    if (sleepy) {
        drawLine(
            color = eyeColor,
            start = Offset(leftEye.x - eyeRadius, leftEye.y),
            end = Offset(leftEye.x + eyeRadius, leftEye.y),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = eyeColor,
            start = Offset(rightEye.x - eyeRadius, rightEye.y),
            end = Offset(rightEye.x + eyeRadius, rightEye.y),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
    } else {
        drawCircle(color = eyeColor, radius = eyeRadius, center = leftEye)
        drawCircle(color = eyeColor, radius = eyeRadius, center = rightEye)
        if (sparkle) {
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.38f,
                center = Offset(leftEye.x - eyeRadius * 0.3f, leftEye.y - eyeRadius * 0.3f),
            )
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.38f,
                center = Offset(rightEye.x - eyeRadius * 0.3f, rightEye.y - eyeRadius * 0.3f),
            )
        }
    }

    val mouthCenter = Offset(center.x, center.y + radius * 0.28f)
    if (lipOpenness > 0.05f) {
        val mouthWidth = radius * 0.34f
        val mouthHeight = radius * (0.1f + 0.24f * lipOpenness)
        drawOval(
            color = mouthColor,
            topLeft = Offset(mouthCenter.x - mouthWidth / 2f, mouthCenter.y - mouthHeight / 2f),
            size = Size(mouthWidth, mouthHeight),
        )
    } else {
        drawArc(
            color = mouthColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(mouthCenter.x - radius * 0.2f, mouthCenter.y - radius * 0.1f),
            size = Size(radius * 0.4f, radius * 0.22f),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun CompanionCard(
    themeId: IrisThemeId,
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    isSpeaking: Boolean,
    cartoonIntensity: Float,
    companionSilenced: Boolean,
    showMeHowStep: ShowMeHowStep?,
    onAdvanceShowMeHow: () -> Unit,
    onDismissShowMeHow: () -> Unit,
    onHideCompanion: () -> Unit,
    onToggleSilenceCompanion: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    modifier: Modifier = Modifier,
    companion3dConfig: Companion3dConfig = Companion3dConfig(),
    isLowEnergyMode: Boolean = false,
    companionVisible: Boolean = true,
    showAvatar: Boolean = false,
) {
    val cardContext = LocalContext.current
    var showAvatarPicker by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showAvatar) {
                    val avatarRenderer = remember(
                        themeId,
                        companion3dConfig,
                        isLowEnergyMode,
                        companionVisible,
                        companionSilenced,
                    ) {
                        IrisThemeCatalog.companionRendererFor(
                            themeId = themeId,
                            companion3dConfig = companion3dConfig,
                            isLowEnergyMode = isLowEnergyMode,
                            companionVisible = companionVisible,
                            companionSilenced = companionSilenced,
                        )
                    }
                    avatarRenderer.RenderAvatar(
                        themeId = themeId,
                        companionState = companionState,
                        effectiveAnimationLevel = effectiveAnimationLevel,
                        isSpeaking = isSpeaking && !companionSilenced,
                        cartoonIntensity = cartoonIntensity,
                        size = 76.dp,
                        modifier = Modifier,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = CompanionAvatarPrefs.titleFor(cardContext, themeId),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (companionSilenced) "Silenced · Visual only" else companionState.statusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (showMeHowStep != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "SHOW ME HOW · ${showMeHowStep.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = showMeHowStep.instruction,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IrisSquishyPillButton(
                                onClick = onAdvanceShowMeHow,
                                isPrimary = true,
                            ) {
                                Text("Done")
                            }
                            IrisSquishyPillButton(
                                onClick = onDismissShowMeHow,
                            ) {
                                Text("Close guide")
                            }
                        }
                    }
                }
            }

            IrisSquishyPillButton(
                onClick = onToggleSilenceCompanion,
                buttonRole = au.iris.local.ui.theme.IrisButtonRole.SILENCE,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (companionSilenced) "Unsilence Companion" else "Silence Companion", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = onHideCompanion,
                buttonRole = au.iris.local.ui.theme.IrisButtonRole.HIDE,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Hide Companion", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = { showAvatarPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Change character", maxLines = 1)
            }
            IrisSquishyPillButton(
                onClick = onOpenThemeStudio,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open Themes", maxLines = 1)
            }

            if (showAvatarPicker) {
                CompanionAvatarPickerDialog(
                    onDismiss = { showAvatarPicker = false },
                )
            }
        }
    }
}
