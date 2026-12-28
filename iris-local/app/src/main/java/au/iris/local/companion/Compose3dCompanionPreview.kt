package au.iris.local.companion

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.IrisThemeSpec
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Opt-in Phase 13F 3D Companion Renderer using pure Jetpack Compose Canvas 3D projection
 * and shading (zero external 3D runtime binaries).
 */
object Compose3dCompanionRenderer : CompanionRenderer {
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
        val spec = IrisThemeCatalog.specFor(themeId)
        Compose3dCompanionOrb(
            themeSpec = spec,
            companionState = companionState,
            effectiveAnimationLevel = effectiveAnimationLevel,
            isSpeaking = isSpeaking,
            cartoonIntensity = cartoonIntensity,
            size = size,
            modifier = modifier,
        )
    }
}

private data class OrbPalette(
    val highlight: Color,
    val body: Color,
    val shadow: Color,
    val rim: Color,
)

private fun orbPaletteFor(themeSpec: IrisThemeSpec): OrbPalette {
    val primary = Color(themeSpec.primary)
    val accent = Color(themeSpec.buttonContainer)
    return when (themeSpec.id) {
        IrisThemeId.PIXAR_POP -> OrbPalette(
            highlight = Color(0xFFFFE5DA),
            body = Color(0xFF2AA8A6),
            shadow = Color(0xFF0E4F52),
            rim = Color(0xFFE8D7F7),
        )
        IrisThemeId.LITTLE_VIKING -> OrbPalette(
            highlight = Color(0xFFFFE8C2),
            body = Color(0xFF8C5B36),
            shadow = Color(0xFF3E2616),
            rim = Color(0xFF9AC7E3),
        )
        IrisThemeId.FANTASY_CREATURES -> OrbPalette(
            highlight = Color(0xFFE3FFF4),
            body = Color(0xFF3CA38B),
            shadow = Color(0xFF194E43),
            rim = Color(0xFFFFD8B8),
        )
        IrisThemeId.CALM -> OrbPalette(
            highlight = Color(0xFFEAF0EC),
            body = Color(0xFF5D7B6B),
            shadow = Color(0xFF2D4036),
            rim = Color(0xFFD8E2DA),
        )
        else -> OrbPalette(
            highlight = accent.copy(alpha = 0.95f),
            body = primary,
            shadow = Color(themeSpec.onSurface).copy(alpha = 0.78f),
            rim = Color(themeSpec.headerGradientEnd),
        )
    }
}

@Composable
fun Compose3dCompanionOrb(
    themeSpec: IrisThemeSpec,
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    isSpeaking: Boolean,
    cartoonIntensity: Float = 0.7f,
    size: Dp = 148.dp,
    modifier: Modifier = Modifier,
) {
    var yawRad by remember { mutableFloatStateOf(0.28f) }
    var pitchRad by remember { mutableFloatStateOf(-0.18f) }

    val animationsEnabled = effectiveAnimationLevel != AnimationLevel.OFF
    val isFull = effectiveAnimationLevel == AnimationLevel.FULL

    val idleBob = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "companion3dBob")
        val bob by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (isFull) 2400 else 3400,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "companion3dBobValue",
        )
        bob
    } else {
        0.5f
    }

    val bobOffsetFraction = if (animationsEnabled) {
        (idleBob - 0.5f) * (if (isFull) 0.05f else 0.025f)
    } else {
        0f
    }

    val palette = orbPaletteFor(themeSpec)
    val glossAlpha = (0.35f + 0.45f * cartoonIntensity.coerceIn(0f, 1f)).coerceIn(0f, 0.85f)

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    yawRad = (yawRad + dragAmount.x * 0.012f) % (2f * PI.toFloat())
                    pitchRad = (pitchRad + dragAmount.y * 0.012f).coerceIn(-1.1f, 1.1f)
                }
            },
    ) {
        val center = Offset(
            x = this.size.width / 2f,
            y = this.size.height / 2f + this.size.height * bobOffsetFraction,
        )
        val radius = this.size.minDimension * 0.36f

        // Soft ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(center.x - radius * 0.72f, this.size.height * 0.84f),
            size = androidx.compose.ui.geometry.Size(radius * 1.44f, radius * 0.24f),
        )

        // Orbiting halo ring projected in 3D
        val ringSteps = 24
        for (i in 0 until ringSteps) {
            val a0 = (i.toFloat() / ringSteps) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / ringSteps) * 2f * PI.toFloat()
            val p0 = projectOrbitPoint(cos(a0) * 1.15f, 0f, sin(a0) * 1.15f, yawRad, pitchRad)
            val p1 = projectOrbitPoint(cos(a1) * 1.15f, 0f, sin(a1) * 1.15f, yawRad, pitchRad)
            if (p0.z <= 0f || p1.z <= 0f) {
                drawLine(
                    color = palette.rim.copy(alpha = 0.45f),
                    start = Offset(center.x + p0.x * radius, center.y + p0.y * radius),
                    end = Offset(center.x + p1.x * radius, center.y + p1.y * radius),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Shaded 3D sphere body
        val specLight = projectOrbitPoint(-0.38f, -0.42f, 0.75f, yawRad * 0.3f, pitchRad * 0.3f)
        val lightCenter = Offset(
            x = center.x + specLight.x * radius * 0.42f,
            y = center.y + specLight.y * radius * 0.42f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.highlight, palette.body, palette.shadow),
                center = lightCenter,
                radius = radius * 1.35f,
            ),
            radius = radius,
            center = center,
        )

        // Soft specular highlight
        drawCircle(
            color = Color.White.copy(alpha = glossAlpha * 0.55f),
            radius = radius * 0.24f,
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f),
        )

        // Subtle rim stroke
        drawCircle(
            color = palette.rim.copy(alpha = 0.5f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f),
        )

        // 3D-projected calm eyes on the front hemisphere
        val leftEye = projectOrbitPoint(-0.28f, -0.06f, 0.92f, yawRad, pitchRad)
        val rightEye = projectOrbitPoint(0.28f, -0.06f, 0.92f, yawRad, pitchRad)
        if (leftEye.z > -0.1f) {
            val eyeRadius = (radius * 0.085f * leftEye.scale).coerceIn(3f, radius * 0.14f)
            drawCircle(
                color = Color(0xFF1E2421),
                radius = eyeRadius,
                center = Offset(center.x + leftEye.x * radius * 0.65f, center.y + leftEye.y * radius * 0.65f),
            )
        }
        if (rightEye.z > -0.1f) {
            val eyeRadius = (radius * 0.085f * rightEye.scale).coerceIn(3f, radius * 0.14f)
            drawCircle(
                color = Color(0xFF1E2421),
                radius = eyeRadius,
                center = Offset(center.x + rightEye.x * radius * 0.65f, center.y + rightEye.y * radius * 0.65f),
            )
        }

        // Front-arc portion of the orbit ring for depth
        for (i in 0 until ringSteps) {
            val a0 = (i.toFloat() / ringSteps) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / ringSteps) * 2f * PI.toFloat()
            val p0 = projectOrbitPoint(cos(a0) * 1.15f, 0f, sin(a0) * 1.15f, yawRad, pitchRad)
            val p1 = projectOrbitPoint(cos(a1) * 1.15f, 0f, sin(a1) * 1.15f, yawRad, pitchRad)
            if (p0.z > 0f && p1.z > 0f) {
                val speakingBoost = if (isSpeaking && animationsEnabled) 0.85f else 0.65f
                drawLine(
                    color = palette.rim.copy(alpha = speakingBoost),
                    start = Offset(center.x + p0.x * radius, center.y + p0.y * radius),
                    end = Offset(center.x + p1.x * radius, center.y + p1.y * radius),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Subtle state ring when celebrating
        if (companionState == CompanionState.CELEBRATING) {
            drawCircle(
                color = palette.highlight.copy(alpha = 0.45f),
                radius = radius * 1.12f,
                center = center,
                style = Stroke(width = 2f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Compose3dCompanionPreviewCard(
    themeId: IrisThemeId,
    littleVikingAuroraNight: Boolean,
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    isSpeaking: Boolean,
    cartoonIntensity: Float,
    config: Companion3dConfig,
    onReturnTo2d: () -> Unit,
    onSpeakTest: () -> Unit = {},
    onSpikeDiagnosticsUpdated: (SpikeDiagnostics?) -> Unit = {},
    onFilamentFallback: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spec = IrisThemeCatalog.specFor(themeId, littleVikingAuroraNight)
    var useFilamentSpike by remember { mutableStateOf(false) }
    var filamentFallbackReason by remember { mutableStateOf<String?>(null) }
    var previewState by remember { mutableStateOf(companionState) }
    var spikeDiagnostics by remember { mutableStateOf<SpikeDiagnostics?>(null) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isSpeaking) {
        if (isSpeaking) {
            previewState = CompanionState.TALKING
        } else if (previewState == CompanionState.TALKING) {
            previewState = CompanionState.IDLE
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = "Experimental 3D Preview — OFF by default",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            if (useFilamentSpike && filamentFallbackReason == null && effectiveAnimationLevel != AnimationLevel.OFF) {
                FilamentCompanionSpikeHost(
                    customGlbPackPath = config.customGlbPackPath,
                    effectiveAnimationLevel = effectiveAnimationLevel,
                    companionState = previewState,
                    isSpeaking = isSpeaking || previewState == CompanionState.TALKING || SpeechMouthTracker.isActive(),
                    size = 156.dp,
                    onFallbackTo2d = { reason ->
                        filamentFallbackReason = reason
                        useFilamentSpike = false
                        spikeDiagnostics = null
                        onSpikeDiagnosticsUpdated(null)
                        onFilamentFallback(reason)
                    },
                    onDiagnosticsUpdated = {
                        spikeDiagnostics = it
                        onSpikeDiagnosticsUpdated(it)
                    },
                    auroraNight = littleVikingAuroraNight,
                )
            } else {
                Compose3dCompanionOrb(
                    themeSpec = spec,
                    companionState = previewState,
                    effectiveAnimationLevel = effectiveAnimationLevel,
                    isSpeaking = isSpeaking || previewState == CompanionState.TALKING,
                    cartoonIntensity = cartoonIntensity,
                    size = 156.dp,
                )
            }

            if (useFilamentSpike && filamentFallbackReason == null) {
                spikeDiagnostics?.let { d ->
                    Surface(
                        onClick = { diagnosticsExpanded = !diagnosticsExpanded },
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (diagnosticsExpanded) {
                                Text(
                                    text = formatSpikeDiagnostics(d),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "(tap to collapse)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Dev Stats: %.0f FPS · %s · Iris PSS %d MB (tap to expand)",
                                        d.fps,
                                        d.activeGesture,
                                        d.pssMb,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (useFilamentSpike && filamentFallbackReason == null) {
                    "Native Filament (${previewState.name.lowercase()} clip + blink + gaze)"
                } else {
                    "Drag to orbit · Tinted to ${spec.displayName}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // State selector chips for testing VB02 animations
            if (useFilamentSpike && filamentFallbackReason == null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CompanionState.entries.forEach { state ->
                        FilterChip(
                            selected = previewState == state,
                            onClick = { previewState = state },
                            label = { Text(state.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            filamentFallbackReason?.let { reason ->
                Text(
                    text = "Filament fallback to 2D: $reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            val glbNote = if (config.customGlbPackPath.isNullOrBlank()) {
                "Slot for future .glb model pack (using bundled $DEFAULT_SPIKE_ASSET_PATH when Filament spike is active)"
            } else {
                "Slot for future .glb model pack: ${config.customGlbPackPath}"
            }
            Text(
                text = glbNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = onSpeakTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Speak test sentence")
            }

            OutlinedButton(
                onClick = {
                    filamentFallbackReason = null
                    useFilamentSpike = !useFilamentSpike
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    if (useFilamentSpike) "Use Lightweight Compose Orb" else "Test Native Filament Spike (VA06)",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                OutlinedButton(
                    onClick = onReturnTo2d,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Return to 2D Companion")
                }
            }
        }
    }
}
