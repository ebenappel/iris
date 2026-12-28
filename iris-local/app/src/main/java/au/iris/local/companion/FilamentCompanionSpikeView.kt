package au.iris.local.companion

import android.app.ActivityManager
import android.content.Context
import android.opengl.Matrix
import android.os.Debug
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.ViewConfiguration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import au.iris.local.companion.gaze.MicroGestureOutput
import au.iris.local.companion.gaze.VikingMicroGestureEngine
import au.iris.local.companion.guide.GuidePresentDirection
import au.iris.local.companion.guide.resolveVikingClipName
import au.iris.local.theme.AnimationLevel
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

const val DEFAULT_SPIKE_ASSET_PATH = "viking_companion.glb"
const val MAX_SPIKE_GAZE_YAW_DEG = 18f
const val MAX_SPIKE_GAZE_PITCH_DEG = 12f

const val VIKING_KEY_LIGHT_INTENSITY = 107_500f
const val VIKING_FILL_LIGHT_INTENSITY = 22_500f
const val VIKING_AMBIENT_INTENSITY = 17_500f
const val VIKING_EXPOSURE_BOOST = 1.125f

private const val VIKING_CAMERA_APERTURE = 16.0f
private const val VIKING_CAMERA_SHUTTER_SPEED = 1.0f / 125.0f
private const val VIKING_CAMERA_BASE_ISO = 100.0f

private const val NS_PER_SEC = 1_000_000_000L
private const val FRAME_SKIP_TOLERANCE_NS = 2_000_000L
private const val ACTIVE_FRAME_INTERVAL_NS = NS_PER_SEC / 60L
private const val IDLE_FRAME_INTERVAL_NS = NS_PER_SEC / 30L
private const val SLEEP_FRAME_INTERVAL_NS = NS_PER_SEC / 15L
private const val BYTES_PER_MB = 1024L * 1024L
internal const val DEFAULT_TAP_MAX_DURATION_MS = 400L
internal const val SLEEPY_Z_MAX_ALPHA = 0.90f
internal const val SLEEPY_Z_MIN_FADE_ALPHA = 0.15f
internal val SLEEPY_Z_TEXT_COLOR = Color(0xFF2C241E)
private const val SLEEPY_Z_CYCLE_DURATION_MS = 4200

internal data class SleepyZFrame(
    val riseFraction: Float,
    val driftFraction: Float,
    val scale: Float,
    val alpha: Float,
)

/**
 * Returns true only when the companion is SLEEPY and neither Remove Animations nor Low-Energy
 * pacing is active.
 */
internal fun shouldShowSleepyFloatingZs(
    companionState: CompanionState,
    effectiveAnimationLevel: AnimationLevel,
    lowEnergy3dPacing: Boolean,
): Boolean =
    companionState == CompanionState.SLEEPY &&
        effectiveAnimationLevel != AnimationLevel.OFF &&
        !lowEnergy3dPacing

/**
 * Evaluates a single floating Z glyph at normalized phase [progress] in [0f, 1f).
 * Gently rises with a soft ease-out, drifts sideways, and fades smoothly from 0.90 down to 0.15
 * before tapering off cleanly at the end of the loop.
 */
internal fun computeSleepyZFrame(progress: Float): SleepyZFrame {
    val p = if (progress.isFinite()) ((progress % 1f) + 1f) % 1f else 0f
    val inv = 1f - p
    val easedRise = 1f - inv * inv
    val drift = sin(p * 2f * PI.toFloat()) * 0.45f + p * 0.55f
    val scale = 0.78f + 0.30f * easedRise
    val alpha = when {
        p < 0.12f -> SLEEPY_Z_MAX_ALPHA * (p / 0.12f)
        p <= 0.92f -> {
            val fadeProgress = ((p - 0.12f) / 0.80f).coerceIn(0f, 1f)
            val softFade = (1f - fadeProgress) * (1f - fadeProgress)
            SLEEPY_Z_MIN_FADE_ALPHA + (SLEEPY_Z_MAX_ALPHA - SLEEPY_Z_MIN_FADE_ALPHA) * softFade
        }
        else -> {
            val tailProgress = ((p - 0.92f) / 0.08f).coerceIn(0f, 1f)
            SLEEPY_Z_MIN_FADE_ALPHA * (1f - tailProgress)
        }
    }
    return SleepyZFrame(
        riseFraction = easedRise,
        driftFraction = drift,
        scale = scale,
        alpha = alpha.coerceIn(0f, SLEEPY_Z_MAX_ALPHA),
    )
}

data class SpikeGaze(
    val yawDeg: Float,
    val pitchDeg: Float,
)

/**
 * Developer-only memory and performance snapshot shown on the spike preview card.
 * Values of -1 mean the figure was unavailable on this device.
 * Baseline values were captured just before Filament started loading the Viking.
 */
data class SpikeDiagnostics(
    val totalRamMb: Long,
    val availRamMb: Long,
    val pssMb: Long,
    val nativePssMb: Long,
    val nativeHeapMb: Long,
    val graphicsMb: Long,
    val baselinePssMb: Long,
    val baselineGraphicsMb: Long,
    val loadTimeMs: Long,
    val fps: Float,
    val activeGesture: String = "Ambient Drift",
)

/**
 * Process-wide holder for the latest live [SpikeDiagnostics] emitted by any running
 * [FilamentCompanionSpikeHost] (main header 3D companion or Theme Studio preview).
 * Tracks active hosts by source ID so closing one host never clobbers another still running,
 * and clears to null once all Filament hosts stop or fall back to 2D.
 */
object SpikeDiagnosticsStore {
    private const val DEFAULT_SOURCE = "default"
    private val lock = Any()
    private val activeBySource = LinkedHashMap<String, SpikeDiagnostics>()
    private val _latest = MutableStateFlow<SpikeDiagnostics?>(null)
    val latest: StateFlow<SpikeDiagnostics?> = _latest.asStateFlow()

    val current: SpikeDiagnostics?
        get() = _latest.value

    fun update(diagnostics: SpikeDiagnostics?, sourceId: String = DEFAULT_SOURCE) {
        synchronized(lock) {
            if (diagnostics == null) {
                activeBySource.remove(sourceId)
            } else {
                activeBySource.remove(sourceId)
                activeBySource[sourceId] = diagnostics
            }
            _latest.value = activeBySource.values.lastOrNull()
        }
    }

    fun clearOnFallback(sourceId: String = DEFAULT_SOURCE) {
        update(diagnostics = null, sourceId = sourceId)
    }

    fun clearSource(sourceId: String = DEFAULT_SOURCE) {
        update(diagnostics = null, sourceId = sourceId)
    }

    fun clearAll() {
        synchronized(lock) {
            activeBySource.clear()
            _latest.value = null
        }
    }
}

sealed interface SpikeGlbSource {
    data class BundledAsset(val assetName: String) : SpikeGlbSource
    data class LocalFile(val path: String) : SpikeGlbSource
}

/**
 * Clamps touch/pointer gaze offsets to comfortable, non-startling bounds.
 */
fun clampSpikeGaze(yawDeg: Float, pitchDeg: Float): SpikeGaze {
    val safeYaw = if (yawDeg.isFinite()) yawDeg else 0f
    val safePitch = if (pitchDeg.isFinite()) pitchDeg else 0f
    return SpikeGaze(
        yawDeg = safeYaw.coerceIn(-MAX_SPIKE_GAZE_YAW_DEG, MAX_SPIKE_GAZE_YAW_DEG),
        pitchDeg = safePitch.coerceIn(-MAX_SPIKE_GAZE_PITCH_DEG, MAX_SPIKE_GAZE_PITCH_DEG),
    )
}

/**
 * Deterministic scheduled blink curve (0f = open, 1f = closed) for VA06 morph verification.
 * Returns 0f when animations are disabled.
 */
fun computeSpikeBlinkWeight(elapsedSeconds: Float, animationsEnabled: Boolean): Float {
    if (!animationsEnabled || !elapsedSeconds.isFinite() || elapsedSeconds < 0f) return 0f
    val cycle = elapsedSeconds % 4.2f
    if (cycle < 3.95f) return 0f
    val phase = (cycle - 3.95f) / 0.25f // 0..1
    val tri = 1f - abs(phase * 2f - 1f)
    return tri.coerceIn(0f, 1f)
}

/**
 * Deterministic periodic speech simulation curve (0f = closed, ~0.45f = open)
 * active during TALKING state or simulation.
 * Returns 0f when animations are disabled.
 */
fun computeSpikeJawOpenWeight(elapsedSeconds: Float, animationsEnabled: Boolean, isSpeaking: Boolean): Float {
    if (!animationsEnabled || !elapsedSeconds.isFinite() || elapsedSeconds < 0f) return 0f
    if (!isSpeaking) return 0f
    val syllable = sin(elapsedSeconds * 9.0f) * 0.5f + 0.5f
    val syllable2 = sin(elapsedSeconds * 5.3f + 0.8f) * 0.5f + 0.5f
    return (0.45f * (0.65f * syllable + 0.35f * syllable2)).coerceIn(0f, 1f)
}

/**
 * Returns true when a touch gesture stayed within the drag threshold and tap duration window.
 */
internal fun isQuickTap(
    maxTravelPx: Float,
    touchSlopPx: Float,
    durationMs: Long,
    maxTapDurationMs: Long = DEFAULT_TAP_MAX_DURATION_MS,
): Boolean {
    if (!maxTravelPx.isFinite() || !touchSlopPx.isFinite() || touchSlopPx < 0f) return false
    return maxTravelPx <= touchSlopPx && durationMs in 0L..maxTapDurationMs
}

/**
 * Resolves either a validated local .glb file path or the bundled redistributable test asset.
 */
fun resolveSpikeGlbSource(customGlbPackPath: String?): SpikeGlbSource {
    val trimmed = customGlbPackPath?.trim().orEmpty()
    if (trimmed.isNotEmpty() && trimmed.endsWith(".glb", ignoreCase = true)) {
        return SpikeGlbSource.LocalFile(trimmed)
    }
    return SpikeGlbSource.BundledAsset(DEFAULT_SPIKE_ASSET_PATH)
}

private object FilamentInitGuard {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    Utils.init()
                    initialized = true
                }
            }
        }
    }
}

private fun assetLengthOrUnknown(context: Context, assetName: String): Long =
    try {
        context.assets.openFd(assetName).use { it.length }
    } catch (_: IOException) {
        -1L
    }

/**
 * Streams into a single direct buffer in 64 KB chunks. No whole-file byte[] is created,
 * so the 12.7 MB model is held once instead of twice during load.
 */
private fun readStreamToDirectBuffer(stream: InputStream, sizeHint: Long): ByteBuffer {
    val initial = if (sizeHint in 12L..Int.MAX_VALUE.toLong()) sizeHint.toInt() else 16 * 1024 * 1024
    var buf = ByteBuffer.allocateDirect(initial)
    val chunk = ByteArray(64 * 1024)
    while (true) {
        val n = stream.read(chunk)
        if (n < 0) break
        if (buf.remaining() < n) {
            val bigger = ByteBuffer.allocateDirect(maxOf(buf.capacity() * 2, buf.position() + n))
            buf.flip()
            bigger.put(buf)
            buf = bigger
        }
        buf.put(chunk, 0, n)
    }
    buf.flip()
    return buf
}

private fun readGlbBuffer(context: Context, source: SpikeGlbSource): ByteBuffer? {
    val buf = when (source) {
        is SpikeGlbSource.BundledAsset -> {
            val hint = assetLengthOrUnknown(context, source.assetName)
            context.assets.open(source.assetName).use { readStreamToDirectBuffer(it, hint) }
        }
        is SpikeGlbSource.LocalFile -> {
            val f = File(source.path)
            if (!f.exists() || !f.isFile || f.length() < 12L || f.length() > Int.MAX_VALUE.toLong()) return null
            FileInputStream(f).use { fis ->
                val direct = ByteBuffer.allocateDirect(f.length().toInt())
                val ch = fis.channel
                while (direct.hasRemaining()) {
                    if (ch.read(direct) < 0) break
                }
                direct.flip()
                direct
            }
        }
    }
    return if (buf.remaining() < 12) null else buf
}

private fun graphicsMbOrUnknown(info: Debug.MemoryInfo): Long {
    val kb = info.getMemoryStat("summary.graphics")?.toLongOrNull() ?: return -1L
    return if (kb >= 0L) kb / 1024L else -1L
}

private fun sampleSpikeDiagnostics(am: ActivityManager, controller: FilamentSpikeController): SpikeDiagnostics {
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val dbg = Debug.MemoryInfo()
    Debug.getMemoryInfo(dbg)
    return SpikeDiagnostics(
        totalRamMb = mi.totalMem / BYTES_PER_MB,
        availRamMb = mi.availMem / BYTES_PER_MB,
        pssMb = dbg.totalPss / 1024L,
        nativePssMb = dbg.nativePss / 1024L,
        nativeHeapMb = Debug.getNativeHeapAllocatedSize() / BYTES_PER_MB,
        graphicsMb = graphicsMbOrUnknown(dbg),
        baselinePssMb = controller.baselinePssMb,
        baselineGraphicsMb = controller.baselineGraphicsMb,
        loadTimeMs = controller.loadTimeMs,
        fps = controller.currentFps,
        activeGesture = controller.activeGesture,
    )
}

private fun formatDelta(current: Long, baseline: Long): String =
    if (current >= 0L && baseline >= 0L) String.format(Locale.US, "since start %+d MB", current - baseline) else "since start n/a"

internal fun formatSpikeDiagnostics(d: SpikeDiagnostics): String {
    val graphics = if (d.graphicsMb >= 0L) "${d.graphicsMb} MB" else "n/a"
    val load = if (d.loadTimeMs > 0L) "${d.loadTimeMs} ms" else "loading"
    return String.format(
        Locale.US,
        "Device RAM %d MB, free %d MB\nIris PSS %d MB (%s), native %d MB\nNative heap %d MB, graphics %s (%s)\nViking load %s, %.0f FPS, Gesture: %s",
        d.totalRamMb, d.availRamMb,
        d.pssMb, formatDelta(d.pssMb, d.baselinePssMb), d.nativePssMb,
        d.nativeHeapMb, graphics, formatDelta(d.graphicsMb, d.baselineGraphicsMb),
        load, d.fps, d.activeGesture,
    )
}

/**
 * Native Filament TextureView companion view with multi-clip animation support (VB02).
 * Drives skeletal animations mapped to CompanionState, eye blinks, speech jawOpen, and touch gaze.
 * Set showDiagnostics and onDiagnosticsUpdated to receive developer memory and FPS snapshots.
 */
@Composable
fun FilamentCompanionSpikeHost(
    customGlbPackPath: String?,
    effectiveAnimationLevel: AnimationLevel,
    companionState: CompanionState = CompanionState.IDLE,
    isSpeaking: Boolean = false,
    size: Dp,
    onFallbackTo2d: (String) -> Unit,
    modifier: Modifier = Modifier,
    showDiagnostics: Boolean = true,
    onDiagnosticsUpdated: ((SpikeDiagnostics?) -> Unit)? = null,
    moodReaction: ActiveMoodReaction? = null,
    auroraNight: Boolean = false,
    isGroundingActive: Boolean = false,
    lowEnergy3dPacing: Boolean = false,
    guidePresentDirection: GuidePresentDirection = GuidePresentDirection.NONE,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationsEnabled = effectiveAnimationLevel != AnimationLevel.OFF
    var loadError by remember { mutableStateOf<String?>(null) }

    val controller = remember(context, customGlbPackPath) {
        FilamentSpikeController(
            context = context,
            source = resolveSpikeGlbSource(customGlbPackPath),
            onError = { msg -> loadError = msg },
        )
    }
    val diagnosticsSourceId = remember(controller) {
        "filament-${System.identityHashCode(controller)}"
    }

    LaunchedEffect(loadError) {
        val err = loadError
        if (err != null) {
            SpikeDiagnosticsStore.clearOnFallback(diagnosticsSourceId)
            onDiagnosticsUpdated?.invoke(null)
            onFallbackTo2d(err)
        }
    }

    if (loadError != null) {
        return
    }

    LaunchedEffect(controller, showDiagnostics) {
        if (!showDiagnostics) {
            SpikeDiagnosticsStore.clearSource(diagnosticsSourceId)
            onDiagnosticsUpdated?.invoke(null)
            return@LaunchedEffect
        }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var lastSampled: SpikeDiagnostics? = null
        var lastMemSampleMs = 0L
        while (true) {
            val nowMs = SystemClock.elapsedRealtime()
            val gesture = controller.activeGesture
            val prev = lastSampled
            if (prev == null || nowMs - lastMemSampleMs >= 1000L) {
                val sampled = withContext(Dispatchers.Default) { sampleSpikeDiagnostics(am, controller) }
                lastSampled = sampled
                lastMemSampleMs = nowMs
                SpikeDiagnosticsStore.update(sampled, diagnosticsSourceId)
                onDiagnosticsUpdated?.invoke(sampled)
            } else if (prev.activeGesture != gesture) {
                val updated = prev.copy(activeGesture = gesture, fps = controller.currentFps)
                lastSampled = updated
                SpikeDiagnosticsStore.update(updated, diagnosticsSourceId)
                onDiagnosticsUpdated?.invoke(updated)
            }
            delay(100L)
        }
    }

    DisposableEffect(controller, animationsEnabled, lifecycleOwner) {
        controller.setAnimationsEnabled(animationsEnabled)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.resume()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> controller.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        controller.resume()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
            SpikeDiagnosticsStore.clearSource(diagnosticsSourceId)
            onDiagnosticsUpdated?.invoke(null)
        }
    }

    controller.setCompanionState(companionState, isSpeaking)
    controller.setLightingAuroraNight(auroraNight)
    controller.setGroundingActive(isGroundingActive)
    controller.setLowEnergy3dPacing(lowEnergy3dPacing)
    controller.setGuidePresentDirection(guidePresentDirection)

    LaunchedEffect(controller, moodReaction?.id, animationsEnabled) {
        if (animationsEnabled && moodReaction != null && moodReaction.kind != MoodReactionKind.NONE) {
            controller.triggerMoodReaction(moodReaction)
        }
    }

    Box(modifier = modifier.size(size)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    val touchSlopPx = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
                    var downX = 0f
                    var downY = 0f
                    var downTimeMs = 0L
                    var maxTravelPx = 0f
                    setOnTouchListener { v, event ->
                        val nx = ((event.x / v.width.coerceAtLeast(1)) - 0.5f) * 2f
                        val ny = ((event.y / v.height.coerceAtLeast(1)) - 0.5f) * 2f
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = event.x
                                downY = event.y
                                downTimeMs = event.eventTime
                                maxTravelPx = 0f
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                controller.onTouchDown(nx, ny)
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dist = hypot(event.x - downX, event.y - downY)
                                if (dist > maxTravelPx) maxTravelPx = dist
                                controller.onTouchMove(nx, ny)
                                true
                            }
                            MotionEvent.ACTION_UP -> {
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                val dist = hypot(event.x - downX, event.y - downY)
                                if (dist > maxTravelPx) maxTravelPx = dist
                                val durationMs = (event.eventTime - downTimeMs).coerceAtLeast(0L)
                                val tapped = isQuickTap(
                                    maxTravelPx = maxTravelPx,
                                    touchSlopPx = touchSlopPx,
                                    durationMs = durationMs,
                                )
                                controller.onTouchUp(isTap = tapped)
                                if (tapped) {
                                    v.performClick()
                                }
                                true
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                controller.onTouchUp(isTap = false)
                                true
                            }
                            else -> false
                        }
                    }
                    controller.attachTextureView(this)
                }
            },
        )
        if (shouldShowSleepyFloatingZs(companionState, effectiveAnimationLevel, lowEnergy3dPacing)) {
            SleepyFloatingZsOverlay(
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SleepyFloatingZsOverlay(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "sleepy_floating_zs")
    val baseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SLEEPY_Z_CYCLE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sleepy_z_progress",
    )
    val density = LocalDensity.current
    val risePx = with(density) { 28.dp.toPx() }
    val driftPx = with(density) { 10.dp.toPx() }
    val glyphs = remember {
        listOf(
            Triple("z", 0.00f, 13.sp),
            Triple("Z", 0.33f, 16.sp),
            Triple("z", 0.66f, 14.sp),
        )
    }

    Box(modifier = modifier) {
        glyphs.forEach { (glyph, phaseOffset, fontSize) ->
            val frame = computeSleepyZFrame(baseProgress + phaseOffset)
            Text(
                text = glyph,
                style = TextStyle(
                    color = SLEEPY_Z_TEXT_COLOR,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(
                        color = Color(0x4DFFF8F0),
                        blurRadius = 3f,
                    ),
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 26.dp, end = 18.dp)
                    .graphicsLayer {
                        translationY = -frame.riseFraction * risePx
                        translationX = frame.driftFraction * driftPx
                        scaleX = frame.scale
                        scaleY = frame.scale
                        alpha = frame.alpha
                    },
            )
        }
    }
}

private class FilamentSpikeController(
    private val context: Context,
    private val source: SpikeGlbSource,
    private val onError: (String) -> Unit,
) : Choreographer.FrameCallback {

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var lightEntity: Int = 0
    private var fillLightEntity: Int = 0
    private var indirectLight: IndirectLight? = null
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null
    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null

    private class MorphTargetBinding(
        val entity: Int,
        val count: Int,
        val indices: VikingMorphIndices,
    ) {
        val weights = FloatArray(count)
    }

    private var headEntity: Int = 0
    private var headRestMatrix: FloatArray? = null
    private val morphBindings = mutableListOf<MorphTargetBinding>()
    private val animationNameToIndex = mutableMapOf<String, Int>()

    private val poseMatrix = FloatArray(16)
    private val yawMatrix = FloatArray(16)
    private val pitchMatrix = FloatArray(16)
    private val gazeMatrix = FloatArray(16)
    private val outMatrix = FloatArray(16)
    private val visemeTarget = SpeechVisemeBuffer()
    private val visemeSmoother = SpeechVisemeSmoother()
    private var lastBlinkWeight = -1f
    private var lastJawWeight = -1f
    private var lastRoundWeight = -1f
    private var lastWideWeight = -1f
    private var lastCloseWeight = -1f

    private val microGestureEngine = VikingMicroGestureEngine()
    private var currentCompanionState: CompanionState = CompanionState.IDLE
    private var isSpeakingActive: Boolean = false
    private var animationsEnabled: Boolean = true
    private var auroraNightEnabled: Boolean = false
    private var isGroundingActive: Boolean = false
    private var lowEnergy3dPacing: Boolean = false
    private var guidePresentDirection: GuidePresentDirection = GuidePresentDirection.NONE
    private var appliedLighting: VikingLightingPreset? = null
    private var lastLightingCheckMs: Long = 0L
    private var isTouching: Boolean = false
    private var running: Boolean = false
    private var destroyed: Boolean = false
    private var startTimeNs: Long = 0L
    private var lastElapsedSec: Float = 0f
    private var lastUpdateSec: Float = -1f
    private var lastTouchTimeSec: Float = 0f
    private var lastHandledMoodReactionId: Long = -1L

    private var lastRenderNs: Long = 0L
    private var fpsWindowStartNs: Long = 0L
    private var fpsFrames: Int = 0

    @Volatile
    var loadTimeMs: Long = 0L
        private set

    @Volatile
    var currentFps: Float = 0f
        private set

    @Volatile
    var baselinePssMb: Long = -1L
        private set

    @Volatile
    var baselineGraphicsMb: Long = -1L
        private set

    val activeGesture: String
        get() = microGestureEngine.activeGestureName

    private val choreographer = Choreographer.getInstance()

    fun setAnimationsEnabled(enabled: Boolean) {
        animationsEnabled = enabled
        if (!enabled) {
            microGestureEngine.clearMoodReaction()
            resetMouthMorphWeights()
        }
    }

    fun triggerMoodReaction(reaction: ActiveMoodReaction) {
        if (!animationsEnabled || reaction.kind == MoodReactionKind.NONE) return
        if (reaction.id == lastHandledMoodReactionId) return
        lastHandledMoodReactionId = reaction.id
        val t = currentElapsedSec()
        lastTouchTimeSec = maxOf(lastTouchTimeSec, t)
        microGestureEngine.triggerMoodReaction(
            kind = reaction.kind,
            timeSec = t,
            durationSec = reaction.durationMs / 1000f,
        )
    }

    fun setCompanionState(state: CompanionState, speaking: Boolean) {
        currentCompanionState = state
        isSpeakingActive = speaking || state == CompanionState.TALKING || SpeechMouthTracker.isActive()
    }

    fun setLightingAuroraNight(enabled: Boolean) {
        if (auroraNightEnabled == enabled) return
        auroraNightEnabled = enabled
        applyLightingIfNeeded(force = true)
    }

    fun setGroundingActive(active: Boolean) {
        isGroundingActive = active
    }

    fun setLowEnergy3dPacing(enabled: Boolean) {
        lowEnergy3dPacing = enabled
    }

    fun setGuidePresentDirection(direction: GuidePresentDirection) {
        guidePresentDirection = direction
    }

    private fun applyLightingIfNeeded(force: Boolean = false) {
        val eng = engine ?: return
        val scn = scene ?: return
        val nowMs = SystemClock.elapsedRealtime()
        if (!force && lastLightingCheckMs != 0L && nowMs - lastLightingCheckMs < 60_000L) {
            return
        }
        lastLightingCheckMs = nowMs

        val preset = VikingLightingSchedule.currentPreset(auroraNight = auroraNightEnabled)
        if (preset == appliedLighting) return
        appliedLighting = preset

        val lm = eng.lightManager
        if (lightEntity != 0) {
            val keyInst = lm.getInstance(lightEntity)
            if (keyInst != 0) {
                lm.setColor(keyInst, preset.keyColor.r, preset.keyColor.g, preset.keyColor.b)
                lm.setIntensity(keyInst, preset.keyIntensity)
            }
        }
        if (fillLightEntity != 0) {
            val fillInst = lm.getInstance(fillLightEntity)
            if (fillInst != 0) {
                lm.setColor(fillInst, preset.fillColor.r, preset.fillColor.g, preset.fillColor.b)
                lm.setIntensity(fillInst, preset.fillIntensity)
            }
        }
        val newIbl = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(preset.ambientColor.r, preset.ambientColor.g, preset.ambientColor.b))
            .intensity(preset.ambientIntensity)
            .build(eng)
        val oldIbl = indirectLight
        scn.indirectLight = newIbl
        indirectLight = newIbl
        if (oldIbl != null) {
            eng.destroyIndirectLight(oldIbl)
        }
    }

    private fun currentElapsedSec(): Float {
        val start = startTimeNs
        if (start == 0L) return lastElapsedSec
        return (((System.nanoTime() - start) / 1_000_000_000.0).toFloat()).coerceAtLeast(lastElapsedSec)
    }

    fun onTouchDown(normalizedX: Float, normalizedY: Float) {
        isTouching = true
        val t = currentElapsedSec()
        lastTouchTimeSec = t
        microGestureEngine.onTouchDown(normalizedX, normalizedY, t)
    }

    fun onTouchMove(normalizedX: Float, normalizedY: Float) {
        microGestureEngine.onTouchMove(normalizedX, normalizedY)
    }

    fun onTouchUp(isTap: Boolean = true) {
        isTouching = false
        val t = currentElapsedSec()
        lastTouchTimeSec = t
        microGestureEngine.onTouchUp(t, isTap = isTap)
    }

    fun attachTextureView(textureView: TextureView) {
        if (destroyed) return
        try {
            val baseInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(baseInfo)
            baselinePssMb = baseInfo.totalPss / 1024L
            baselineGraphicsMb = graphicsMbOrUnknown(baseInfo)

            val loadStartNs = System.nanoTime()
            FilamentInitGuard.ensureInitialized()
            val eng = Engine.create()
            val rend = eng.createRenderer()
            val scn = eng.createScene()
            val vw = eng.createView()
            val cam = eng.createCamera(eng.entityManager.create())

            rend.clearOptions = Renderer.ClearOptions().apply {
                clear = true
                clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
            }
            vw.blendMode = View.BlendMode.TRANSLUCENT
            vw.scene = scn
            vw.camera = cam

            val initialLighting = VikingLightingSchedule.currentPreset(auroraNight = auroraNightEnabled)

            val light = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(initialLighting.keyColor.r, initialLighting.keyColor.g, initialLighting.keyColor.b)
                .intensity(initialLighting.keyIntensity)
                .direction(0.3f, -0.6f, -0.8f)
                .build(eng, light)
            scn.addEntity(light)

            val fillLight = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(initialLighting.fillColor.r, initialLighting.fillColor.g, initialLighting.fillColor.b)
                .intensity(initialLighting.fillIntensity)
                .direction(-0.4f, -0.1f, -0.9f)
                .build(eng, fillLight)
            scn.addEntity(fillLight)

            val ibl = IndirectLight.Builder()
                .irradiance(
                    1,
                    floatArrayOf(
                        initialLighting.ambientColor.r,
                        initialLighting.ambientColor.g,
                        initialLighting.ambientColor.b,
                    ),
                )
                .intensity(initialLighting.ambientIntensity)
                .build(eng)
            scn.indirectLight = ibl
            appliedLighting = initialLighting
            lastLightingCheckMs = SystemClock.elapsedRealtime()

            cam.setExposure(
                VIKING_CAMERA_APERTURE,
                VIKING_CAMERA_SHUTTER_SPEED,
                VIKING_CAMERA_BASE_ISO * VIKING_EXPOSURE_BOOST,
            )

            val matProv = UbershaderProvider(eng)
            val loader = AssetLoader(eng, matProv, EntityManager.get())
            val resLoader = ResourceLoader(eng)

            val glbBuf = readGlbBuffer(context, source)
            if (glbBuf == null) {
                throw IllegalStateException("Missing or invalid GLB asset")
            }
            val loaded = loader.createAsset(glbBuf)
                ?: throw IllegalStateException("Failed to parse GLB asset")
            resLoader.loadResources(loaded)
            loaded.releaseSourceData()
            scn.addEntities(loaded.entities)

            // Fit camera cleanly to asset bounding box
            val box = loaded.boundingBox
            val c = box.center
            val he = box.halfExtent
            val radius = maxOf(he[0], he[1], he[2], 0.25f)
            cam.lookAt(
                c[0].toDouble(), c[1].toDouble() + radius * 0.15, (c[2] + radius * 3.1).toDouble(),
                c[0].toDouble(), c[1].toDouble(), c[2].toDouble(),
                0.0, 1.0, 0.0,
            )

            // Discover animation clips by name
            val animator = loaded.instance.animator
            animationNameToIndex.clear()
            for (i in 0 until animator.animationCount) {
                val name = animator.getAnimationName(i)
                animationNameToIndex[name.lowercase()] = i
            }

            // Discover Head node and facial morph targets
            val tm = eng.transformManager
            for (entity in loaded.entities) {
                val name = loaded.getName(entity)
                if (name == "Head" && headEntity == 0) {
                    headEntity = entity
                    val inst = tm.getInstance(entity)
                    if (inst != 0) {
                        headRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
                    }
                }
                val names = loaded.getMorphTargetNames(entity)
                val count = names.size
                if (count > 0) {
                    val indices = resolveVikingMorphIndices(names.asList())
                    if (indices.hasAnyBoundMorph) {
                        morphBindings.add(
                            MorphTargetBinding(
                                entity = entity,
                                count = count,
                                indices = indices,
                            )
                        )
                    }
                }
            }

            engine = eng
            renderer = rend
            scene = scn
            view = vw
            camera = cam
            lightEntity = light
            fillLightEntity = fillLight
            indirectLight = ibl
            materialProvider = matProv
            assetLoader = loader
            resourceLoader = resLoader
            asset = loaded
            loadTimeMs = (System.nanoTime() - loadStartNs) / 1_000_000L

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
                isOpaque = false
                renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: Surface) {
                        val e = engine ?: return
                        swapChain?.let { e.destroySwapChain(it) }
                        swapChain = e.createSwapChain(surface, this@apply.swapChainFlags)
                    }

                    override fun onDetachedFromSurface() {
                        val e = engine ?: return
                        swapChain?.let { e.destroySwapChain(it) }
                        swapChain = null
                        e.flushAndWait()
                    }

                    override fun onResized(width: Int, height: Int) {
                        if (width <= 0 || height <= 0) return
                        view?.viewport = Viewport(0, 0, width, height)
                        val aspect = width.toDouble() / height.toDouble()
                        camera?.setProjection(35.0, aspect, 0.05, 50.0, Camera.Fov.VERTICAL)
                    }
                }
                attachTo(textureView)
            }
            uiHelper = helper
            resume()
        } catch (t: Throwable) {
            destroy()
            onError(t.message ?: "Filament init failed")
        }
    }

    fun resume() {
        if (destroyed || running) return
        running = true
        lastUpdateSec = -1f
        startTimeNs = 0L
        lastRenderNs = 0L
        fpsWindowStartNs = 0L
        fpsFrames = 0
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        running = false
        isTouching = false
        microGestureEngine.onTouchUp(currentElapsedSec(), isTap = false)
        microGestureEngine.clearMoodReaction()
        resetMouthMorphWeights()
        choreographer.removeFrameCallback(this)
    }

    private fun resetMouthMorphWeights() {
        visemeSmoother.reset()
        lastJawWeight = 0f
        lastRoundWeight = 0f
        lastWideWeight = 0f
        lastCloseWeight = 0f
        val eng = engine ?: return
        if (morphBindings.isEmpty()) return
        val blinkWeight = if (lastBlinkWeight >= 0f) lastBlinkWeight else 0f
        val rm = eng.renderableManager
        for (binding in morphBindings) {
            val rInst = rm.getInstance(binding.entity)
            if (rInst != 0) {
                writeVikingMorphWeights(
                    indices = binding.indices,
                    weights = binding.weights,
                    blinkWeight = blinkWeight,
                    jawWeight = 0f,
                    roundWeight = 0f,
                    wideWeight = 0f,
                    closeWeight = 0f,
                )
                rm.setMorphWeights(rInst, binding.weights, 0)
            }
        }
    }

    private fun resolveAnimationIndex(state: CompanionState): Int {
        val preferredName = resolveVikingClipName(
            state = state,
            isSpeaking = isSpeakingActive,
            guideDirection = guidePresentDirection,
            suppressGuideMotion = lowEnergy3dPacing || isGroundingActive,
        )
        return animationNameToIndex[preferredName] ?: animationNameToIndex["idle"] ?: 0
    }

    /**
     * Minimum time between rendered frames. Active clips and touch dragging run at 60 FPS
     * even on 120 Hz screens; calm states render slower (30 FPS for IDLE / GROUNDING,
     * 15 FPS for SLEEPY or explicit Low-Energy 3D pacing).
     */
    private fun minFrameIntervalNs(): Long {
        if (lowEnergy3dPacing) return SLEEP_FRAME_INTERVAL_NS
        if (isTouching) return ACTIVE_FRAME_INTERVAL_NS
        if (isGroundingActive) return IDLE_FRAME_INTERVAL_NS
        if (microGestureEngine.activeGestureName != "Ambient Drift") return ACTIVE_FRAME_INTERVAL_NS
        if (isSpeakingActive) return ACTIVE_FRAME_INTERVAL_NS
        if (!animationsEnabled) return SLEEP_FRAME_INTERVAL_NS
        return when (currentCompanionState) {
            CompanionState.SLEEPY -> SLEEP_FRAME_INTERVAL_NS
            CompanionState.IDLE -> IDLE_FRAME_INTERVAL_NS
            else -> ACTIVE_FRAME_INTERVAL_NS
        }
    }

    private fun recordRenderedFrame(frameTimeNanos: Long) {
        lastRenderNs = frameTimeNanos
        if (fpsWindowStartNs == 0L) fpsWindowStartNs = frameTimeNanos
        fpsFrames++
        val elapsed = frameTimeNanos - fpsWindowStartNs
        if (elapsed >= NS_PER_SEC) {
            currentFps = fpsFrames * NS_PER_SEC.toFloat() / elapsed.toFloat()
            fpsFrames = 0
            fpsWindowStartNs = frameTimeNanos
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running || destroyed) return
        choreographer.postFrameCallback(this)

        val helper = uiHelper ?: return
        val sc = swapChain ?: return
        val rend = renderer ?: return
        val vw = view ?: return
        val eng = engine ?: return
        if (!helper.isReadyToRender) return

        val minInterval = minFrameIntervalNs()
        if (minInterval > 0L && lastRenderNs != 0L &&
            frameTimeNanos - lastRenderNs < minInterval - FRAME_SKIP_TOLERANCE_NS
        ) {
            return
        }

        if (startTimeNs == 0L) {
            val baseSec = maxOf(lastElapsedSec, lastTouchTimeSec)
            startTimeNs = frameTimeNanos - (baseSec * NS_PER_SEC.toDouble()).toLong()
        }
        val rawElapsedSec = ((frameTimeNanos - startTimeNs) / 1_000_000_000.0).toFloat().coerceAtLeast(0f)
        val elapsedSec = maxOf(rawElapsedSec, lastElapsedSec, lastTouchTimeSec)
        val deltaSec = if (lastUpdateSec >= 0f) (elapsedSec - lastUpdateSec).coerceIn(0f, 0.25f) else 0f
        lastElapsedSec = elapsedSec
        lastUpdateSec = elapsedSec

        applyLightingIfNeeded()

        val gesture: MicroGestureOutput = microGestureEngine.update(
            elapsedSec = elapsedSec,
            deltaSec = deltaSec,
            companionState = currentCompanionState,
            animationsEnabled = animationsEnabled,
            isGroundingActive = isGroundingActive,
            lowEnergyReducedMotion = lowEnergy3dPacing,
        )

        asset?.let { loaded ->
            val animator = loaded.instance.animator
            val hasAnim = animationsEnabled && animator.animationCount > 0
            if (hasAnim) {
                val animIndex = resolveAnimationIndex(currentCompanionState).coerceIn(0, animator.animationCount - 1)
                val dur = animator.getAnimationDuration(animIndex).coerceAtLeast(0.1f)
                val animTimeSec = if (lowEnergy3dPacing) elapsedSec * 0.5f else elapsedSec
                animator.applyAnimation(animIndex, animTimeSec % dur)
            }

            if (headEntity != 0) {
                val tm = eng.transformManager
                val inst = tm.getInstance(headEntity)
                if (inst != 0) {
                    if (hasAnim) {
                        tm.getTransform(inst, poseMatrix)
                    } else {
                        val rest = headRestMatrix
                        if (rest != null) {
                            System.arraycopy(rest, 0, poseMatrix, 0, 16)
                        } else {
                            tm.getTransform(inst, poseMatrix)
                        }
                    }
                    Matrix.setRotateM(yawMatrix, 0, gesture.yawDeg, 0f, 1f, 0f)
                    Matrix.setRotateM(pitchMatrix, 0, gesture.pitchDeg, 1f, 0f, 0f)
                    Matrix.multiplyMM(gazeMatrix, 0, yawMatrix, 0, pitchMatrix, 0)
                    Matrix.multiplyMM(outMatrix, 0, poseMatrix, 0, gazeMatrix, 0)
                    tm.setTransform(inst, outMatrix)
                }
            }

            if (hasAnim || headEntity != 0) {
                animator.updateBoneMatrices()
            }

            if (morphBindings.isNotEmpty()) {
                val blinkWeight = gesture.blinkWeight
                val speakingNow = isSpeakingActive || SpeechMouthTracker.isActive()
                val hasTrackedSpeech = if (animationsEnabled && speakingNow) {
                    SpeechMouthTracker.sampleVisemeTargetInto(SystemClock.elapsedRealtime(), visemeTarget)
                } else {
                    false
                }
                val jawOpenWeight: Float
                val roundWeight: Float
                val wideWeight: Float
                val closeWeight: Float
                if (animationsEnabled && speakingNow) {
                    if (hasTrackedSpeech) {
                        val lowEnergyScale = if (lowEnergy3dPacing) 0.5f else 1f
                        visemeSmoother.step(
                            targetJaw = visemeTarget.jaw,
                            targetRound = visemeTarget.round * lowEnergyScale,
                            targetWide = visemeTarget.wide * lowEnergyScale,
                            targetClose = visemeTarget.close * lowEnergyScale,
                            deltaMs = deltaSec * 1000f,
                        )
                        jawOpenWeight = visemeSmoother.jaw
                        roundWeight = visemeSmoother.round
                        wideWeight = visemeSmoother.wide
                        closeWeight = visemeSmoother.close
                    } else {
                        visemeSmoother.reset()
                        jawOpenWeight = computeSpikeJawOpenWeight(elapsedSec, animationsEnabled, speakingNow)
                        roundWeight = 0f
                        wideWeight = 0f
                        closeWeight = 0f
                    }
                } else {
                    visemeSmoother.reset()
                    jawOpenWeight = 0f
                    roundWeight = 0f
                    wideWeight = 0f
                    closeWeight = 0f
                }
                if (
                    blinkWeight != lastBlinkWeight ||
                    jawOpenWeight != lastJawWeight ||
                    roundWeight != lastRoundWeight ||
                    wideWeight != lastWideWeight ||
                    closeWeight != lastCloseWeight
                ) {
                    lastBlinkWeight = blinkWeight
                    lastJawWeight = jawOpenWeight
                    lastRoundWeight = roundWeight
                    lastWideWeight = wideWeight
                    lastCloseWeight = closeWeight
                    val rm = eng.renderableManager
                    for (binding in morphBindings) {
                        val rInst = rm.getInstance(binding.entity)
                        if (rInst != 0) {
                            writeVikingMorphWeights(
                                indices = binding.indices,
                                weights = binding.weights,
                                blinkWeight = blinkWeight,
                                jawWeight = jawOpenWeight,
                                roundWeight = roundWeight,
                                wideWeight = wideWeight,
                                closeWeight = closeWeight,
                            )
                            rm.setMorphWeights(rInst, binding.weights, 0)
                        }
                    }
                }
            }
        }

        if (rend.beginFrame(sc, frameTimeNanos)) {
            rend.render(vw)
            rend.endFrame()
            recordRenderedFrame(frameTimeNanos)
        }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        pause()
        morphBindings.clear()
        uiHelper?.detach()
        uiHelper = null

        val eng = engine
        if (eng != null) {
            asset?.let {
                scene?.removeEntities(it.entities)
                assetLoader?.destroyAsset(it)
            }
            asset = null
            resourceLoader?.destroy()
            resourceLoader = null
            assetLoader = null
            materialProvider?.destroyMaterials()
            materialProvider?.destroy()
            materialProvider = null

            if (lightEntity != 0) {
                eng.destroyEntity(lightEntity)
                EntityManager.get().destroy(lightEntity)
                lightEntity = 0
            }
            if (fillLightEntity != 0) {
                eng.destroyEntity(fillLightEntity)
                EntityManager.get().destroy(fillLightEntity)
                fillLightEntity = 0
            }
            indirectLight?.let {
                scene?.indirectLight = null
                eng.destroyIndirectLight(it)
            }
            indirectLight = null
            swapChain?.let { eng.destroySwapChain(it) }
            swapChain = null
            view?.let { eng.destroyView(it) }
            view = null
            scene?.let { eng.destroyScene(it) }
            scene = null
            camera?.let {
                eng.destroyCameraComponent(it.entity)
                EntityManager.get().destroy(it.entity)
            }
            camera = null
            renderer?.let { eng.destroyRenderer(it) }
            renderer = null
            eng.destroy()
            engine = null
        }
    }
}
