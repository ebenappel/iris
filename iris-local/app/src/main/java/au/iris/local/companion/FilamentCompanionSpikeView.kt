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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import au.iris.local.theme.AnimationLevel
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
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
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

const val DEFAULT_SPIKE_ASSET_PATH = "viking_companion.glb"
const val MAX_SPIKE_GAZE_YAW_DEG = 18f
const val MAX_SPIKE_GAZE_PITCH_DEG = 12f

private const val NS_PER_SEC = 1_000_000_000L
private const val FRAME_SKIP_TOLERANCE_NS = 2_000_000L
private const val ACTIVE_FRAME_INTERVAL_NS = NS_PER_SEC / 60L
private const val IDLE_FRAME_INTERVAL_NS = NS_PER_SEC / 30L
private const val SLEEP_FRAME_INTERVAL_NS = NS_PER_SEC / 15L
private const val BYTES_PER_MB = 1024L * 1024L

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
)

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
    )
}

private fun formatDelta(current: Long, baseline: Long): String =
    if (current >= 0L && baseline >= 0L) String.format(Locale.US, "since start %+d MB", current - baseline) else "since start n/a"

private fun formatSpikeDiagnostics(d: SpikeDiagnostics): String {
    val graphics = if (d.graphicsMb >= 0L) "${d.graphicsMb} MB" else "n/a"
    val load = if (d.loadTimeMs > 0L) "${d.loadTimeMs} ms" else "loading"
    return String.format(
        Locale.US,
        "Device RAM %d MB, free %d MB\nIris PSS %d MB (%s), native %d MB\nNative heap %d MB, graphics %s (%s)\nViking load %s, %.0f FPS",
        d.totalRamMb, d.availRamMb,
        d.pssMb, formatDelta(d.pssMb, d.baselinePssMb), d.nativePssMb,
        d.nativeHeapMb, graphics, formatDelta(d.graphicsMb, d.baselineGraphicsMb),
        load, d.fps,
    )
}

/**
 * Native Filament TextureView companion view with multi-clip animation support (VB02).
 * Drives skeletal animations mapped to CompanionState, eye blinks, speech jawOpen, and touch gaze.
 * Set showDiagnostics to overlay a developer memory and FPS panel (spike builds only).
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
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationsEnabled = effectiveAnimationLevel != AnimationLevel.OFF
    var gazeYawDeg by remember { mutableFloatStateOf(0f) }
    var gazePitchDeg by remember { mutableFloatStateOf(0f) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var diagnostics by remember { mutableStateOf<SpikeDiagnostics?>(null) }

    LaunchedEffect(loadError) {
        val err = loadError
        if (err != null) {
            onFallbackTo2d(err)
        }
    }

    if (loadError != null) {
        return
    }

    val controller = remember(context, customGlbPackPath) {
        FilamentSpikeController(
            context = context,
            source = resolveSpikeGlbSource(customGlbPackPath),
            onError = { msg -> loadError = msg },
        )
    }

    LaunchedEffect(controller, showDiagnostics) {
        if (!showDiagnostics) {
            diagnostics = null
            return@LaunchedEffect
        }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        while (true) {
            diagnostics = withContext(Dispatchers.Default) { sampleSpikeDiagnostics(am, controller) }
            delay(1000L)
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
        }
    }

    controller.setCompanionState(companionState, isSpeaking)
    controller.setGaze(gazeYawDeg, gazePitchDeg)

    Box(modifier = modifier.size(size)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> true
                            MotionEvent.ACTION_MOVE -> {
                                val nx = ((event.x / v.width.coerceAtLeast(1)) - 0.5f) * 2f
                                val ny = ((event.y / v.height.coerceAtLeast(1)) - 0.5f) * 2f
                                val clamped = clampSpikeGaze(
                                    yawDeg = nx * MAX_SPIKE_GAZE_YAW_DEG,
                                    pitchDeg = ny * MAX_SPIKE_GAZE_PITCH_DEG,
                                )
                                gazeYawDeg = clamped.yawDeg
                                gazePitchDeg = clamped.pitchDeg
                                false
                            }
                            MotionEvent.ACTION_UP -> {
                                gazeYawDeg = 0f
                                gazePitchDeg = 0f
                                v.performClick()
                                false
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                gazeYawDeg = 0f
                                gazePitchDeg = 0f
                                false
                            }
                            else -> false
                        }
                    }
                    controller.attachTextureView(this)
                }
            },
        )
        diagnostics?.let { d ->
            BasicText(
                text = formatSpikeDiagnostics(d),
                style = TextStyle(color = Color.White, fontSize = 9.sp, lineHeight = 11.sp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color(0xCC000000))
                    .padding(4.dp),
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
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null
    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null

    private class MorphTargetBinding(
        val entity: Int,
        val count: Int,
        val blinkLeftIndex: Int,
        val blinkRightIndex: Int,
        val jawOpenIndex: Int,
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
    private var lastBlinkWeight = -1f
    private var lastJawWeight = -1f

    private var currentCompanionState: CompanionState = CompanionState.IDLE
    private var isSpeakingActive: Boolean = false
    private var animationsEnabled: Boolean = true
    private var running: Boolean = false
    private var destroyed: Boolean = false
    private var startTimeNs: Long = 0L
    private var gazeYawDeg: Float = 0f
    private var gazePitchDeg: Float = 0f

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

    private val choreographer = Choreographer.getInstance()

    fun setAnimationsEnabled(enabled: Boolean) {
        animationsEnabled = enabled
    }

    fun setCompanionState(state: CompanionState, speaking: Boolean) {
        currentCompanionState = state
        isSpeakingActive = speaking || state == CompanionState.TALKING || SpeechMouthTracker.isActive()
    }

    fun setGaze(yawDeg: Float, pitchDeg: Float) {
        gazeYawDeg = yawDeg
        gazePitchDeg = pitchDeg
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

            val light = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(1.0f, 0.96f, 0.92f)
                .intensity(95_000f)
                .direction(0.3f, -0.6f, -0.8f)
                .build(eng, light)
            scn.addEntity(light)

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
                    val blinkLeft = names.indexOfFirst { it == "eyeBlinkLeft" }
                    val blinkRight = names.indexOfFirst { it == "eyeBlinkRight" }
                    val jawOpen = names.indexOfFirst { it == "jawOpen" }
                    if (blinkLeft >= 0 || blinkRight >= 0 || jawOpen >= 0) {
                        morphBindings.add(
                            MorphTargetBinding(
                                entity = entity,
                                count = count,
                                blinkLeftIndex = blinkLeft,
                                blinkRightIndex = blinkRight,
                                jawOpenIndex = jawOpen,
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
        lastRenderNs = 0L
        fpsWindowStartNs = 0L
        fpsFrames = 0
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        running = false
        choreographer.removeFrameCallback(this)
    }

    private fun resolveAnimationIndex(state: CompanionState): Int {
        val preferredName = when (state) {
            CompanionState.IDLE -> "idle"
            CompanionState.LISTENING -> "listen"
            CompanionState.THINKING -> "think"
            CompanionState.TALKING -> "talk"
            CompanionState.CELEBRATING -> "celebrate"
            CompanionState.SLEEPY -> "sleep"
        }
        return animationNameToIndex[preferredName] ?: animationNameToIndex["idle"] ?: 0
    }

    /**
     * Minimum time between rendered frames. 0 means full display rate, used only while the
     * user is dragging for gaze so touch response stays as fluid as the screen allows.
     * Active clips run at 60 FPS even on 120 Hz screens; calm states render slower.
     */
    private fun minFrameIntervalNs(): Long {
        if (gazeYawDeg != 0f || gazePitchDeg != 0f) return 0L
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

        if (startTimeNs == 0L) startTimeNs = frameTimeNanos
        val elapsedSec = ((frameTimeNanos - startTimeNs) / 1_000_000_000.0).toFloat()

        asset?.let { loaded ->
            val animator = loaded.instance.animator
            val hasAnim = animationsEnabled && animator.animationCount > 0
            if (hasAnim) {
                val animIndex = resolveAnimationIndex(currentCompanionState).coerceIn(0, animator.animationCount - 1)
                val dur = animator.getAnimationDuration(animIndex).coerceAtLeast(0.1f)
                animator.applyAnimation(animIndex, elapsedSec % dur)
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
                    Matrix.setRotateM(yawMatrix, 0, gazeYawDeg, 0f, 1f, 0f)
                    Matrix.setRotateM(pitchMatrix, 0, gazePitchDeg, 1f, 0f, 0f)
                    Matrix.multiplyMM(gazeMatrix, 0, yawMatrix, 0, pitchMatrix, 0)
                    Matrix.multiplyMM(outMatrix, 0, poseMatrix, 0, gazeMatrix, 0)
                    tm.setTransform(inst, outMatrix)
                }
            }

            if (hasAnim || headEntity != 0) {
                animator.updateBoneMatrices()
            }

            if (morphBindings.isNotEmpty()) {
                val blinkWeight = computeSpikeBlinkWeight(elapsedSec, animationsEnabled)
                val speakingNow = isSpeakingActive || SpeechMouthTracker.isActive()
                val spokenJaw = if (animationsEnabled && speakingNow) {
                    SpeechMouthTracker.jawWeight(SystemClock.elapsedRealtime())
                } else {
                    null
                }
                val jawOpenWeight = spokenJaw
                    ?: computeSpikeJawOpenWeight(elapsedSec, animationsEnabled, speakingNow)
                if (blinkWeight != lastBlinkWeight || jawOpenWeight != lastJawWeight) {
                    lastBlinkWeight = blinkWeight
                    lastJawWeight = jawOpenWeight
                    val rm = eng.renderableManager
                    for (binding in morphBindings) {
                        val rInst = rm.getInstance(binding.entity)
                        if (rInst != 0) {
                            val weights = binding.weights
                            if (binding.blinkLeftIndex in 0 until binding.count) {
                                weights[binding.blinkLeftIndex] = blinkWeight
                            }
                            if (binding.blinkRightIndex in 0 until binding.count) {
                                weights[binding.blinkRightIndex] = blinkWeight
                            }
                            if (binding.jawOpenIndex in 0 until binding.count) {
                                weights[binding.jawOpenIndex] = jawOpenWeight
                            }
                            rm.setMorphWeights(rInst, weights, 0)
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
