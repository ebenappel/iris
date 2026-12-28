package au.iris.local.companion.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val LocalGuideTargetRegistry = staticCompositionLocalOf<GuideTargetRegistry?> { null }

/**
 * Registers a real on-screen control's root bounds with [LocalGuideTargetRegistry] (VE02).
 * Updates automatically on layout or scroll changes and unregisters cleanly on dispose.
 */
fun Modifier.registerGuideTarget(targetId: GuideTargetId): Modifier = composed {
    val registry = LocalGuideTargetRegistry.current
    DisposableEffect(registry, targetId) {
        onDispose {
            registry?.unregister(targetId)
        }
    }
    if (registry == null) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val rect = coords.boundsInRoot()
                registry.register(
                    targetId,
                    GuideRect(
                        left = rect.left,
                        top = rect.top,
                        right = rect.right,
                        bottom = rect.bottom,
                    ),
                )
            } else {
                registry.unregister(targetId)
            }
        }
    }
}

/**
 * Non-blocking highlight outline for the active walkthrough target (VE02).
 * - Never intercepts touch events (pure Canvas, zero pointer modifiers).
 * - Never flashes or pulses.
 * - Respects keyboard (IME) and navigation bar insets; skips drawing if target is off-screen or missing.
 */
@Composable
fun GuideHighlightOverlay(
    registry: GuideTargetRegistry,
    activeTarget: GuideTargetId?,
    onViewportChanged: (GuideRect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val boundsMap by registry.bounds.collectAsState()
    var rootSize by remember { mutableStateOf(Size.Zero) }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val safeBottomInsetPx = maxOf(imeBottomPx, navBottomPx)
    val outlineColor = MaterialTheme.colorScheme.primary
    val haloColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val sz = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                if (sz != rootSize) {
                    rootSize = sz
                    val usableBottom = (sz.height - safeBottomInsetPx).coerceAtLeast(0f)
                    if (sz.width > 0f && usableBottom > 0f) {
                        onViewportChanged(GuideRect(0f, 0f, sz.width, usableBottom))
                    }
                }
            },
    ) {
        if (activeTarget == null) return@Canvas
        val usableBottom = (size.height - safeBottomInsetPx).coerceAtLeast(0f)
        if (size.width <= 0f || usableBottom <= 0f) return@Canvas

        // Read boundsMap so Canvas redraws on layout/scroll updates
        val raw = boundsMap[activeTarget] ?: return@Canvas
        val viewport = GuideRect(0f, 0f, size.width, usableBottom)
        if (!raw.isValid() || !raw.intersects(viewport)) return@Canvas

        // Never draw over the keyboard when IME is open
        if (imeBottomPx > 0f && raw.bottom > usableBottom) return@Canvas

        val pad = 4.dp.toPx()
        val left = (raw.left - pad).coerceAtLeast(2f)
        val top = (raw.top - pad).coerceAtLeast(2f)
        val right = (raw.right + pad).coerceAtMost(size.width - 2f)
        val bottom = (raw.bottom + pad).coerceAtMost(size.height - 2f)
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f) return@Canvas

        val radius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        drawRoundRect(
            color = haloColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = radius,
            style = Stroke(width = 7.dp.toPx()),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = radius,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

/**
 * Calm walkthrough controls bar (VE03) with 48 dp Skip, Pause/Resume, Repeat, and Close buttons.
 * Shown identically in 2D, 3D, Low-Energy Mode, and Safe Mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuideWalkthroughBar(
    walkthroughState: WalkthroughState,
    onSkip: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRepeat: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = walkthroughState.currentStep ?: return
    val stepNumber = (walkthroughState.currentIndex + 1).coerceAtMost(walkthroughState.totalSteps)
    val pausedLabel = if (walkthroughState.isPaused) " · Paused" else ""

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Step $stepNumber of ${walkthroughState.totalSteps} · ${step.title}$pausedLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Close walkthrough" },
                ) {
                    Text("Close")
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (walkthroughState.isPaused) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = "Resume walkthrough" },
                    ) {
                        Text("Resume")
                    }
                } else {
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = "Pause walkthrough" },
                    ) {
                        Text("Pause")
                    }
                }
                OutlinedButton(
                    onClick = onRepeat,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Repeat current walkthrough step" },
                ) {
                    Text("Repeat")
                }
                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Skip current walkthrough step" },
                ) {
                    Text("Skip")
                }
            }
        }
    }
}
