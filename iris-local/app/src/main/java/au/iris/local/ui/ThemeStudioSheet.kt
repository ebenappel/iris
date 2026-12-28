package au.iris.local.ui
import au.iris.local.ui.theme.irisCardTrim

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import androidx.compose.material3.ButtonDefaults
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import au.iris.local.companion.CompanionState
import au.iris.local.companion.Compose3dCompanionPreviewCard
import au.iris.local.companion.SpikeDiagnostics
import au.iris.local.theme.AnimationLevel
import au.iris.local.theme.InstalledThemePackInfo
import au.iris.local.theme.IrisButtonStyle
import au.iris.local.theme.IrisSceneryType
import au.iris.local.theme.IrisThemeCatalog
import au.iris.local.theme.IrisThemeComfortSettings
import au.iris.local.theme.IrisThemeId
import au.iris.local.theme.IrisThemeSpec
import au.iris.local.theme.ThemePackLabels
import au.iris.local.ui.theme.isKitLookActive
import au.iris.local.ui.theme.BackgroundDetailControl
import kotlin.math.roundToInt

/**
 * Reusable themed button (minHeight = 48.dp) that renders clean flat cards in CALM
 * and scales its glossy highlight + gentle press-squish smoothly by cartoonIntensity
 * (disabling squish when effectiveAnimationLevel == AnimationLevel.OFF).
 */
@Composable
fun IrisStyledButton(
    onClick: () -> Unit,
    themeSpec: IrisThemeSpec,
    cartoonIntensity: Float,
    effectiveAnimationLevel: AnimationLevel,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val clampedIntensity = if (themeSpec.id == IrisThemeId.CALM) 0f else cartoonIntensity.coerceIn(0f, 1f)
    val squishAllowed = effectiveAnimationLevel != AnimationLevel.OFF && clampedIntensity > 0.05f

    val scale by animateFloatAsState(
        targetValue = if (isPressed && squishAllowed) 1f - (0.04f * clampedIntensity) else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "irisButtonSquish",
    )

    val cornerRadius = when (themeSpec.buttonStyle) {
        IrisButtonStyle.FLAT_CALM -> 12.dp
        IrisButtonStyle.GLOSSY_TOY, IrisButtonStyle.ENCHANTED_GEM -> 20.dp
        IrisButtonStyle.COMIC_OUTLINE -> 10.dp
        else -> 16.dp
    }

    val border = when (themeSpec.buttonStyle) {
        IrisButtonStyle.COMIC_OUTLINE -> BorderStroke(2.dp, Color(themeSpec.outline))
        IrisButtonStyle.WOODEN_SHIELD -> BorderStroke(1.5.dp, Color(themeSpec.outline))
        else -> null
    }

    val containerColor = Color(themeSpec.buttonContainer)
    val contentColor = Color(themeSpec.onButtonContainer)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(cornerRadius),
            border = border,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            content = content,
        )
        if (clampedIntensity > 0.05f && themeSpec.id != IrisThemeId.CALM) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f * clampedIntensity))
                    .align(Alignment.TopCenter),
            )
        }
    }
}

/**
 * Scenery Comfort Rule: rendered ONLY on the Today Home header and Guided Setup progress bar.
 * Never rendered behind chat messages, reading screens, or forms.
 */
@Composable
fun IrisHeaderSceneryBanner(
    themeSpec: IrisThemeSpec,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val startColor = Color(themeSpec.headerGradientStart)
    val endColor = Color(themeSpec.headerGradientEnd)

    Surface(
        modifier = modifier.fillMaxWidth().irisCardTrim(),
        shape = RoundedCornerShape(18.dp),
        color = startColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(startColor, endColor))),
        ) {
            if (themeSpec.sceneryType != IrisSceneryType.NONE) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    when (themeSpec.sceneryType) {
                        IrisSceneryType.CANDY_PATH -> {
                            drawCircle(Color.White.copy(alpha = 0.25f), size.height * 0.45f, Offset(size.width * 0.85f, size.height * 0.25f))
                            drawCircle(Color(0xFF9EE6DF).copy(alpha = 0.35f), size.height * 0.28f, Offset(size.width * 0.72f, size.height * 0.75f))
                        }
                        IrisSceneryType.VIKING_FJORDS -> {
                            val hill = Path().apply {
                                moveTo(0f, size.height)
                                lineTo(size.width * 0.35f, size.height * 0.55f)
                                lineTo(size.width * 0.7f, size.height * 0.78f)
                                lineTo(size.width, size.height * 0.45f)
                                lineTo(size.width, size.height)
                                close()
                            }
                            drawPath(hill, Color.White.copy(alpha = 0.16f))
                        }
                        IrisSceneryType.ENCHANTED_GLADE -> {
                            drawCircle(Color(0xFFFFE599).copy(alpha = 0.32f), size.height * 0.22f, Offset(size.width * 0.88f, size.height * 0.3f))
                            drawCircle(Color.White.copy(alpha = 0.35f), 5f, Offset(size.width * 0.76f, size.height * 0.42f))
                            drawCircle(Color.White.copy(alpha = 0.35f), 4f, Offset(size.width * 0.68f, size.height * 0.25f))
                        }
                        IrisSceneryType.NIGHT_SKY_STARS -> {
                            drawCircle(Color.White.copy(alpha = 0.55f), 3f, Offset(size.width * 0.78f, size.height * 0.28f))
                            drawCircle(Color.White.copy(alpha = 0.45f), 2.5f, Offset(size.width * 0.88f, size.height * 0.52f))
                            drawCircle(Color(0xFF9FB4FF).copy(alpha = 0.45f), size.height * 0.2f, Offset(size.width * 0.9f, size.height * 0.28f))
                        }
                        else -> {
                            drawCircle(Color.White.copy(alpha = 0.18f), size.height * 0.35f, Offset(size.width * 0.88f, size.height * 0.35f))
                        }
                    }
                }
            }
            Box(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioDialog(
    settings: IrisThemeComfortSettings,
    effectiveAnimationLevel: AnimationLevel,
    systemRemoveAnimations: Boolean,
    isLowEnergyMode: Boolean,
    isSafeMode: Boolean,
    optionalPacks: List<InstalledThemePackInfo>,
    companion3dPreviewActive: Boolean,
    companion3dStatusMessage: String?,
    companionState: CompanionState,
    isSpeaking: Boolean,
    onSelectTheme: (IrisThemeId) -> Unit,
    onRevertToCalm: () -> Unit,
    onSetAnimationLevel: (AnimationLevel) -> Unit,
    onSetCartoonIntensity: (Float) -> Unit,
    onToggleCompanionVisible: () -> Unit,
    onToggleCompanionSilenced: () -> Unit,
    onToggleLittleVikingAurora: () -> Unit,
    onToggleNatureAmbientSound: () -> Unit,
    onToggleCompanion3dEnabled: () -> Unit,
    onToggleCompanion3dNoticeAccepted: () -> Unit,
    onPreviewCompanion3d: () -> Unit,
    onReturnTo2dCompanion: () -> Unit,
    onInstallOptionalPack: (IrisThemeId) -> Unit,
    onRemoveOptionalPack: (IrisThemeId) -> Unit,
    onLaunchShowMeHow: () -> Unit,
    onDismiss: () -> Unit,
    onSpeakTest: () -> Unit = {},
    onSpikeDiagnosticsUpdated: (SpikeDiagnostics?) -> Unit = {},
    onFilamentFallback: (String) -> Unit = {},
) {
    val isKitLookActive = isKitLookActive()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 1f),
        title = {
            Text(
                text = "Themes & Companion",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (settings.activeTheme != IrisThemeId.CALM) {
                    FilledTonalButton(
                        onClick = onRevertToCalm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Revert to Calm (1 tap)")
                    }
                }

                Text(
                    text = "Main Themes (Built-in)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IrisThemeCatalog.mainThemes.forEach { id ->
                    val selected = settings.activeTheme == id
                    val spec = IrisThemeCatalog.specFor(id, settings.littleVikingAuroraNight)
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                    ) {
                        if (isKitLookActive) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(spec.displayName, fontWeight = FontWeight.SemiBold)
                                Text(spec.description, style = MaterialTheme.typography.bodySmall)
                                if (selected) {
                                    Text("Active", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                } else {
                                    OutlinedButton(
                                        onClick = { onSelectTheme(id) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Use")
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spec.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(spec.description, style = MaterialTheme.typography.bodySmall)
                                }
                                if (selected) {
                                    Text("Active", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                } else {
                                    OutlinedButton(
                                        onClick = { onSelectTheme(id) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text("Use")
                                    }
                                }
                            }
                        }
                    }
                }

                if (settings.activeTheme == IrisThemeId.LITTLE_VIKING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Little Viking: Aurora Night variant", modifier = Modifier.weight(1f))
                        au.iris.local.ui.theme.IrisSquishySwitch(
                            checked = settings.littleVikingAuroraNight,
                            onCheckedChange = { onToggleLittleVikingAurora() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Little Viking: Native 3D Companion")
                            Text(
                                text = "Uses Filament 3D on the main screen; falls back to calm 2D in Low-Energy Mode, Animations Off, or low RAM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        au.iris.local.ui.theme.IrisSquishySwitch(
                            checked = settings.companion3dConfig.enabled,
                            onCheckedChange = { onToggleCompanion3dEnabled() },
                        )
                    }
                }

                Text(
                    text = "Comfort & Animation Controls",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (systemRemoveAnimations || isLowEnergyMode || isSafeMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val reason = when {
                            isSafeMode -> "Safe Mode is active"
                            isLowEnergyMode -> "Low-Energy Mode is active"
                            else -> "Android Remove Animations is on"
                        }
                        Text(
                            text = "Animations paused automatically ($reason).",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (isKitLookActive) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimationLevel.entries.forEach { level ->
                            val active = settings.animationLevel == level
                            if (active) {
                                Button(
                                    onClick = { onSetAnimationLevel(level) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(level.label, maxLines = 2)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSetAnimationLevel(level) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(level.label, maxLines = 2)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimationLevel.entries.forEach { level ->
                            val active = settings.animationLevel == level
                            if (active) {
                                Button(
                                    onClick = { onSetAnimationLevel(level) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(level.label, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSetAnimationLevel(level) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(level.label, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Cartoon Intensity: ${(settings.cartoonIntensity * 100).roundToInt()}% (Effective animations: ${effectiveAnimationLevel.label})",
                    style = MaterialTheme.typography.bodySmall,
                )
                au.iris.local.ui.theme.IrisSquishySlider(
                    value = settings.cartoonIntensity,
                    onValueChange = onSetCartoonIntensity,
                    valueRange = 0f..1f,
                )
                BackgroundDetailControl()

                Text(
                    text = "Companion & Guided Tour",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Show Companion", modifier = Modifier.weight(1f))
                    au.iris.local.ui.theme.IrisSquishySwitch(
                        checked = settings.companionVisible,
                        onCheckedChange = { onToggleCompanionVisible() },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Silence Companion voice", modifier = Modifier.weight(1f))
                    au.iris.local.ui.theme.IrisSquishySwitch(
                        checked = settings.companionSilenced,
                        onCheckedChange = { onToggleCompanionSilenced() },
                    )
                }
                OutlinedButton(
                    onClick = {
                        onLaunchShowMeHow()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Show me how (Guided Tour)")
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Experimental 3D Companion",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Off by default. Uses ~${settings.companion3dConfig.estimatedActiveRamMb} MB RAM and unloads Gemma while open on 8 GB RAM. Automatically falls back to 2D in Safe Mode or Low-Energy Mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Enable Experimental 3D Companion", modifier = Modifier.weight(1f))
                            au.iris.local.ui.theme.IrisSquishySwitch(
                                checked = settings.companion3dConfig.enabled,
                                onCheckedChange = { onToggleCompanion3dEnabled() },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Accept experimental 3D notice", modifier = Modifier.weight(1f))
                            au.iris.local.ui.theme.IrisSquishySwitch(
                                checked = settings.companion3dConfig.experimentalNoticeAccepted,
                                onCheckedChange = { onToggleCompanion3dNoticeAccepted() },
                            )
                        }
                        if (!companion3dStatusMessage.isNullOrBlank()) {
                            Text(
                                text = companion3dStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (isKitLookActive) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onPreviewCompanion3d,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Preview 3D")
                                }
                                OutlinedButton(
                                    onClick = onReturnTo2dCompanion,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Return to 2D")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onPreviewCompanion3d,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Preview 3D")
                                }
                                OutlinedButton(
                                    onClick = onReturnTo2dCompanion,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Return to 2D")
                                }
                            }
                        }
                        if (companion3dPreviewActive) {
                            Compose3dCompanionPreviewCard(
                                themeId = settings.activeTheme,
                                littleVikingAuroraNight = settings.littleVikingAuroraNight,
                                companionState = companionState,
                                effectiveAnimationLevel = effectiveAnimationLevel,
                                isSpeaking = isSpeaking && !settings.companionSilenced,
                                cartoonIntensity = settings.cartoonIntensity,
                                config = settings.companion3dConfig,
                                onReturnTo2d = onReturnTo2dCompanion,
                                onSpeakTest = onSpeakTest,
                                onSpikeDiagnosticsUpdated = onSpikeDiagnosticsUpdated,
                                onFilamentFallback = onFilamentFallback,
                            )
                        }
                    }
                }

                Text(
                    text = ThemePackLabels.EXTRA_THEMES_TITLE,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = ThemePackLabels.EXTRA_THEMES_NOTE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                optionalPacks.forEach { pack ->
                    val spec = IrisThemeCatalog.specFor(pack.themeId)
                    val isSelected = settings.activeTheme == pack.themeId
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = spec.displayName,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(spec.description, style = MaterialTheme.typography.bodySmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (!pack.installed) {
                                    Button(
                                        onClick = { onInstallOptionalPack(pack.themeId) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text(ThemePackLabels.UNLOCK_ACTION)
                                    }
                                } else {
                                    if (!isSelected) {
                                        Button(
                                            onClick = { onSelectTheme(pack.themeId) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Use Theme")
                                        }
                                    } else {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onRemoveOptionalPack(pack.themeId) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text(ThemePackLabels.LOCK_ACTION)
                                    }
                                }
                            }
                            if (pack.themeId == IrisThemeId.NATURE && pack.installed) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Gentle ambient nature sound (off by default)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    au.iris.local.ui.theme.IrisSquishySwitch(
                                        checked = settings.natureAmbientSoundEnabled,
                                        onCheckedChange = { onToggleNatureAmbientSound() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Done")
            }
        },
    )
}
