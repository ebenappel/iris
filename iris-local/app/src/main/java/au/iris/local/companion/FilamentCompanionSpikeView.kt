package au.iris.local.companion

import android.content.Context
import android.opengl.Matrix
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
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
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

const val DEFAULT_SPIKE_ASSET_PATH = "viking_companion.glb"
const val MAX_SPIKE_GAZE_YAW_DEG = 18f
const val MAX_SPIKE_GAZE_PITCH_DEG = 12f

data class SpikeGaze(
    val yawDeg: Float,
    val pitchDeg: Float,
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


/** Euler offset in degrees, applied in each bone's local space (X = pitch, Y = yaw, Z = roll). */
data class SpikeBoneOffset(val xDeg: Float = 0f, val yDeg: Float = 0f, val zDeg: Float = 0f)

/** Bones that receive procedural posture layering (VB02b). */
val SPIKE_POSTURE_BONES = listOf(
    "Hips", "Spine", "Chest", "Neck", "Head",
    "LeftShoulder", "RightShoulder", "LeftUpperArm", "RightUpperArm", "LeftLowerArm", "RightLowerArm",
)

/** Overall boldness of the procedural posture layer. 1.0 = designed amplitude. */
const val SPIKE_POSTURE_INTENSITY = 1.0f

/**
 * Bold, clearly distinct per-state posture offsets layered on top of the (damped) skeletal clips.
 * Pure function so it can be unit tested. Returns degrees per bone name.
 */
fun computeSpikePostureOffsets(state: CompanionState, t: Float): Map<String, SpikeBoneOffset> {
    if (!t.isFinite()) return emptyMap()
    val k = SPIKE_POSTURE_INTENSITY
    fun o(x: Float = 0f, y: Float = 0f, z: Float = 0f) = SpikeBoneOffset(x * k, y * k, z * k)
    val breathe = sin(t * 2.2f)
    return when (state) {
        CompanionState.IDLE -> mapOf(
            "Chest" to o(x = 2f * breathe),
            "Hips" to o(z = 3f * sin(t * 0.9f)),
            "Head" to o(y = 6f * sin(t * 0.6f), z = 3f * sin(t * 0.9f + 1f)),
        )
        CompanionState.LISTENING -> mapOf(
            "Spine" to o(x = 8f),
            "Chest" to o(x = 5f + 1.5f * breathe),
            "Neck" to o(x = 6f),
            "Head" to o(z = 14f + 2f * sin(t * 1.3f), y = 8f),
            "LeftUpperArm" to o(z = 6f),
            "RightUpperArm" to o(z = -6f),
        )
        CompanionState.THINKING -> mapOf(
            "Spine" to o(x = -4f),
            "Neck" to o(x = -8f),
            "Head" to o(x = -14f, y = 18f * sin(t * 0.7f), z = -8f),
            "RightUpperArm" to o(x = -45f, z = -25f),
            "RightLowerArm" to o(x = -70f),
            "LeftUpperArm" to o(z = 10f),
        )
        CompanionState.TALKING -> mapOf(
            "Chest" to o(x = 4f * sin(t * 4.5f), y = 6f * sin(t * 1.7f)),
            "Head" to o(x = 7f * sin(t * 6.0f), y = 10f * sin(t * 2.1f), z = 5f * sin(t * 1.4f)),
            "LeftUpperArm" to o(x = -20f - 15f * sin(t * 2.4f), z = 12f),
            "LeftLowerArm" to o(x = -35f - 20f * sin(t * 2.4f + 0.6f)),
            "RightUpperArm" to o(x = -15f - 12f * sin(t * 2.0f + 1.5f), z = -12f),
            "RightLowerArm" to o(x = -30f - 18f * sin(t * 2.0f + 2.1f)),
        )
        CompanionState.CELEBRATING -> {
            val bounce = sin(t * 7.0f)
            mapOf(
                "Hips" to o(z = 6f * sin(t * 3.5f)),
                "Spine" to o(x = -8f + 4f * bounce),
                "Chest" to o(x = -6f, y = 10f * sin(t * 3.5f)),
                "Head" to o(x = -12f + 6f * bounce, z = 10f * sin(t * 3.5f)),
                "LeftShoulder" to o(z = 15f),
                "RightShoulder" to o(z = -15f),
                "LeftUpperArm" to o(z = 85f + 15f * bounce),
                "RightUpperArm" to o(z = -85f - 15f * bounce),
                "LeftLowerArm" to o(x = -25f + 20f * bounce),
                "RightLowerArm" to o(x = -25f - 20f * bounce),
            )
        }
        CompanionState.SLEEPY -> {
            val slow = sin(t * 0.9f)
            mapOf(
                "Spine" to o(x = 10f + 2f * slow),
                "Chest" to o(x = 6f + 3f * slow),
                "Neck" to o(x = 12f),
                "Head" to o(x = 18f + 4f * slow, z = 12f),
                "LeftShoulder" to o(z = -8f),
                "RightShoulder" to o(z = 8f),
                "LeftUpperArm" to o(z = -6f),
                "RightUpperArm" to o(z = 6f),
            )
        }
    }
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

private fun readGlbBuffer(context: Context, source: SpikeGlbSource): ByteBuffer? {
    val bytes = when (source) {
        is SpikeGlbSource.BundledAsset -> context.assets.open(source.assetName).use { it.readBytes() }
        is SpikeGlbSource.LocalFile -> {
            val f = File(source.path)
            if (!f.exists() || !f.isFile || f.length() < 12L) return null
            f.readBytes()
        }
    }
    if (bytes.size < 12) return null
    val buf = ByteBuffer.allocateDirect(bytes.size)
    buf.put(bytes)
    buf.flip()
    return buf
}

/**
 * Native Filament TextureView companion view with multi-clip animation support (VB02).
 * Drives skeletal animations mapped to CompanionState, eye blinks, speech jawOpen, and touch gaze.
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
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationsEnabled = effectiveAnimationLevel != AnimationLevel.OFF
    var gazeYawDeg by remember { mutableFloatStateOf(0f) }
    var gazePitchDeg by remember { mutableFloatStateOf(0f) }
    var loadError by remember { mutableStateOf<String?>(null) }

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

    private data class MorphTargetBinding(
        val entity: Int,
        val count: Int,
        val blinkLeftIndex: Int,
        val blinkRightIndex: Int,
        val jawOpenIndex: Int,
    )

    private var headEntity: Int = 0
    private var headRestMatrix: FloatArray? = null
    private val postureBones = mutableMapOf<String, Pair<Int, FloatArray>>()
    private val smoothedOffsets = mutableMapOf<String, FloatArray>()
    private var lastAppliedState: CompanionState? = null
    private var clipStartSec: Float = 0f
    private var lastFrameSec: Float = 0f
    private val morphBindings = mutableListOf<MorphTargetBinding>()
    private val animationNameToIndex = mutableMapOf<String, Int>()

    private var currentCompanionState: CompanionState = CompanionState.IDLE
    private var isSpeakingActive: Boolean = false
    private var animationsEnabled: Boolean = true
    private var running: Boolean = false
    private var destroyed: Boolean = false
    private var startTimeNs: Long = 0L
    private var gazeYawDeg: Float = 0f
    private var gazePitchDeg: Float = 0f

    private val choreographer = Choreographer.getInstance()

    fun setAnimationsEnabled(enabled: Boolean) {
        animationsEnabled = enabled
    }

    fun setCompanionState(state: CompanionState, speaking: Boolean) {
        currentCompanionState = state
        isSpeakingActive = speaking || state == CompanionState.TALKING
    }

    fun setGaze(yawDeg: Float, pitchDeg: Float) {
        gazeYawDeg = yawDeg
        gazePitchDeg = pitchDeg
    }

    fun attachTextureView(textureView: TextureView) {
        if (destroyed) return
        try {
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
                if (name != null && name in SPIKE_POSTURE_BONES && !postureBones.containsKey(name)) {
                    val pInst = tm.getInstance(entity)
                    if (pInst != 0) {
                        postureBones[name] = entity to FloatArray(16).also { tm.getTransform(pInst, it) }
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

    override fun doFrame(frameTimeNanos: Long) {
        if (!running || destroyed) return
        choreographer.postFrameCallback(this)

        val helper = uiHelper ?: return
        val sc = swapChain ?: return
        val rend = renderer ?: return
        val vw = view ?: return
        val eng = engine ?: return
        if (!helper.isReadyToRender) return

        if (startTimeNs == 0L) startTimeNs = frameTimeNanos
        val elapsedSec = ((frameTimeNanos - startTimeNs) / 1_000_000_000.0).toFloat()

        asset?.let { loaded ->
            val animator = loaded.instance.animator
            val hasAnim = animationsEnabled && animator.animationCount > 0
            val tmPose = eng.transformManager
            // Reset layered bones to rest first, so offsets never accumulate frame to frame
            // (bones the clip does not animate would otherwise drift / spin).
            for ((_, pair) in postureBones) {
                val pi = tmPose.getInstance(pair.first)
                if (pi != 0) tmPose.setTransform(pi, pair.second)
            }
            if (currentCompanionState != lastAppliedState) {
                lastAppliedState = currentCompanionState
                clipStartSec = elapsedSec // restart the clip so its peak gesture is seen on every tap
            }
            if (hasAnim) {
                val animIndex = resolveAnimationIndex(currentCompanionState).coerceIn(0, animator.animationCount - 1)
                val dur = animator.getAnimationDuration(animIndex).coerceAtLeast(0.1f)
                animator.applyAnimation(animIndex, (elapsedSec - clipStartSec).coerceAtLeast(0f) % dur)
            }
            // Procedural posture layer, eased toward each state's target (~0.35 s blend).
            val dt = (elapsedSec - lastFrameSec).coerceIn(0f, 0.1f)
            lastFrameSec = elapsedSec
            val blend = 1f - kotlin.math.exp(-dt / 0.12f)
            val targets = if (animationsEnabled) computeSpikePostureOffsets(currentCompanionState, elapsedSec) else emptyMap()
            for ((boneName, pair) in postureBones) {
                val target = targets[boneName] ?: SpikeBoneOffset()
                val cur = smoothedOffsets.getOrPut(boneName) { FloatArray(3) }
                cur[0] += (target.xDeg - cur[0]) * blend
                cur[1] += (target.yDeg - cur[1]) * blend
                cur[2] += (target.zDeg - cur[2]) * blend
                if (boneName == "Head") continue // Head is composed with gaze below
                val pi = tmPose.getInstance(pair.first)
                if (pi == 0) continue
                val base = FloatArray(16).also { tmPose.getTransform(pi, it) }
                val r = FloatArray(16); val outM = FloatArray(16)
                Matrix.setIdentityM(r, 0)
                Matrix.rotateM(r, 0, cur[1], 0f, 1f, 0f)
                Matrix.rotateM(r, 0, cur[0], 1f, 0f, 0f)
                Matrix.rotateM(r, 0, cur[2], 0f, 0f, 1f)
                Matrix.multiplyMM(outM, 0, base, 0, r, 0)
                tmPose.setTransform(pi, outM)
            }

            if (headEntity != 0) {
                val tm = eng.transformManager
                val inst = tm.getInstance(headEntity)
                if (inst != 0) {
                    val basePose = FloatArray(16)
                    if (hasAnim || postureBones.containsKey("Head")) {
                        tm.getTransform(inst, basePose)
                    } else {
                        val rest = headRestMatrix
                        if (rest != null) {
                            System.arraycopy(rest, 0, basePose, 0, 16)
                        } else {
                            tm.getTransform(inst, basePose)
                        }
                    }
                    val rot = FloatArray(16)
                    val out = FloatArray(16)
                    Matrix.setIdentityM(rot, 0)
                    Matrix.rotateM(rot, 0, gazeYawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(rot, 0, gazePitchDeg, 1f, 0f, 0f)
                    smoothedOffsets["Head"]?.let { h ->
                        Matrix.rotateM(rot, 0, h[1], 0f, 1f, 0f)
                        Matrix.rotateM(rot, 0, h[0], 1f, 0f, 0f)
                        Matrix.rotateM(rot, 0, h[2], 0f, 0f, 1f)
                    }
                    Matrix.multiplyMM(out, 0, basePose, 0, rot, 0)
                    tm.setTransform(inst, out)
                }
            }

            if (hasAnim || headEntity != 0 || postureBones.isNotEmpty()) {
                animator.updateBoneMatrices()
            }

            if (morphBindings.isNotEmpty()) {
                val blinkWeight = computeSpikeBlinkWeight(elapsedSec, animationsEnabled)
                val jawOpenWeight = computeSpikeJawOpenWeight(elapsedSec, animationsEnabled, isSpeakingActive)
                val rm = eng.renderableManager
                for (binding in morphBindings) {
                    val rInst = rm.getInstance(binding.entity)
                    if (rInst != 0) {
                        val weights = FloatArray(binding.count)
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

        if (rend.beginFrame(sc, frameTimeNanos)) {
            rend.render(vw)
            rend.endFrame()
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
