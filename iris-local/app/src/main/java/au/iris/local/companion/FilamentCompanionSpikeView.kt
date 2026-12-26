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
import kotlin.math.cos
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

fun clampSpikeGaze(yawDeg: Float, pitchDeg: Float): SpikeGaze {
    val safeYaw = if (yawDeg.isFinite()) yawDeg else 0f
    val safePitch = if (pitchDeg.isFinite()) pitchDeg else 0f
    return SpikeGaze(
        yawDeg = safeYaw.coerceIn(-MAX_SPIKE_GAZE_YAW_DEG, MAX_SPIKE_GAZE_YAW_DEG),
        pitchDeg = safePitch.coerceIn(-MAX_SPIKE_GAZE_PITCH_DEG, MAX_SPIKE_GAZE_PITCH_DEG),
    )
}

fun computeSpikeBlinkWeight(elapsedSeconds: Float, animationsEnabled: Boolean, isSleepy: Boolean): Float {
    if (!animationsEnabled) return 0f
    if (isSleepy) return 1f
    if (!elapsedSeconds.isFinite() || elapsedSeconds < 0f) return 0f
    val cycle = elapsedSeconds % 4.2f
    if (cycle < 3.95f) return 0f
    val phase = (cycle - 3.95f) / 0.25f
    val tri = 1f - abs(phase * 2f - 1f)
    return tri.coerceIn(0f, 1f)
}

fun computeSpikeJawOpenWeight(elapsedSeconds: Float, animationsEnabled: Boolean, isSpeaking: Boolean): Float {
    if (!animationsEnabled || !elapsedSeconds.isFinite() || elapsedSeconds < 0f) return 0f
    if (!isSpeaking) return 0f
    val syllable = sin(elapsedSeconds * 9.0f) * 0.5f + 0.5f
    val syllable2 = sin(elapsedSeconds * 5.3f + 0.8f) * 0.5f + 0.5f
    return (0.45f * (0.65f * syllable + 0.35f * syllable2)).coerceIn(0f, 1f)
}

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
    private var rootRestMatrix: FloatArray? = null

    // Skeletal arm bone entities for prominent expressive arm gestures
    private var rightArmEntity: Int = 0
    private var rightArmRestMatrix: FloatArray? = null
    private var rightForeArmEntity: Int = 0
    private var rightForeArmRestMatrix: FloatArray? = null

    private var leftArmEntity: Int = 0
    private var leftArmRestMatrix: FloatArray? = null
    private var leftForeArmEntity: Int = 0
    private var leftForeArmRestMatrix: FloatArray? = null

    private val morphBindings = mutableListOf<MorphTargetBinding>()
    private val animationNameToIndex = mutableMapOf<String, Int>()

    private var currentCompanionState: CompanionState = CompanionState.IDLE
    private var isSpeakingActive: Boolean = false
    private var stateStartTimeSec: Float = 0f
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
        if (currentCompanionState != state) {
            currentCompanionState = state
            val nowSec = if (startTimeNs > 0L) (System.nanoTime() - startTimeNs) / 1_000_000_000f else 0f
            stateStartTimeSec = nowSec
        }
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

            val tm = eng.transformManager
            val rootInst = tm.getInstance(loaded.root)
            if (rootInst != 0) {
                rootRestMatrix = FloatArray(16).also { tm.getTransform(rootInst, it) }
            }

            // Discover Head, Arm, and ForeArm bones across various naming conventions
            for (entity in loaded.entities) {
                val rawName = loaded.getName(entity).orEmpty()
                val name = rawName.lowercase()
                val inst = tm.getInstance(entity)

                if ((name == "head" || name.endsWith(":head") || name.endsWith("_head")) && headEntity == 0) {
                    headEntity = entity
                    if (inst != 0) headRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
                }

                if ((name.contains("rightarm") || name.contains("arm_r") || name.contains("arm.r") || name.endsWith("upperarm_r") || name.endsWith("shoulder_r")) && !name.contains("fore") && rightArmEntity == 0) {
                    rightArmEntity = entity
                    if (inst != 0) rightArmRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
                }

                if ((name.contains("rightforearm") || name.contains("forearm_r") || name.contains("forearm.r") || name.contains("elbow_r")) && rightForeArmEntity == 0) {
                    rightForeArmEntity = entity
                    if (inst != 0) rightForeArmRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
                }

                if ((name.contains("leftarm") || name.contains("arm_l") || name.contains("arm.l") || name.endsWith("upperarm_l") || name.endsWith("shoulder_l")) && !name.contains("fore") && leftArmEntity == 0) {
                    leftArmEntity = entity
                    if (inst != 0) leftArmRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
                }

                if ((name.contains("leftforearm") || name.contains("forearm_l") || name.contains("forearm.l") || name.contains("elbow_l")) && leftForeArmEntity == 0) {
                    leftForeArmEntity = entity
                    if (inst != 0) leftForeArmRestMatrix = FloatArray(16).also { tm.getTransform(inst, it) }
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
        val stateTimeSec = (elapsedSec - stateStartTimeSec).coerceAtLeast(0f)

        asset?.let { loaded ->
            val animator = loaded.instance.animator
            val tm = eng.transformManager
            val hasAnim = animationsEnabled && animator.animationCount > 0
            if (hasAnim) {
                val animIndex = resolveAnimationIndex(currentCompanionState).coerceIn(0, animator.animationCount - 1)
                val dur = animator.getAnimationDuration(animIndex).coerceAtLeast(0.1f)
                animator.applyAnimation(animIndex, stateTimeSec % dur)
            }

            // Whole-body posture & bounce
            val rootInst = tm.getInstance(loaded.root)
            val baseRoot = rootRestMatrix
            if (rootInst != 0 && baseRoot != null) {
                val bodyOut = FloatArray(16)
                val bodyMod = FloatArray(16)
                Matrix.setIdentityM(bodyMod, 0)
                when (currentCompanionState) {
                    CompanionState.CELEBRATING -> {
                        val hop = abs(sin(stateTimeSec * 4.8f)) * 0.045f
                        val sway = sin(stateTimeSec * 2.4f) * 4f
                        Matrix.translateM(bodyMod, 0, 0f, hop, 0f)
                        Matrix.rotateM(bodyMod, 0, sway, 0f, 0f, 1f)
                    }
                    CompanionState.LISTENING -> {
                        Matrix.rotateM(bodyMod, 0, 4.5f, 1f, 0f, 0f)
                    }
                    CompanionState.THINKING -> {
                        val sway = sin(stateTimeSec * 1.5f) * 2.5f
                        Matrix.rotateM(bodyMod, 0, sway, 0f, 1f, 0f)
                    }
                    CompanionState.SLEEPY -> {
                        val breath = sin(stateTimeSec * 1.8f) * 0.015f
                        Matrix.translateM(bodyMod, 0, 0f, breath - 0.01f, 0f)
                    }
                    CompanionState.TALKING -> {
                        val bob = sin(stateTimeSec * 6.5f) * 0.012f
                        Matrix.translateM(bodyMod, 0, 0f, bob, 0f)
                    }
                    CompanionState.IDLE -> {
                        val breath = sin(stateTimeSec * 2.0f) * 0.008f
                        Matrix.translateM(bodyMod, 0, 0f, breath, 0f)
                    }
                }
                Matrix.multiplyMM(bodyOut, 0, baseRoot, 0, bodyMod, 0)
                tm.setTransform(rootInst, bodyOut)
            }

            // Procedural Head Gestures
            if (headEntity != 0) {
                val inst = tm.getInstance(headEntity)
                if (inst != 0) {
                    val basePose = FloatArray(16)
                    if (hasAnim) {
                        tm.getTransform(inst, basePose)
                    } else {
                        val rest = headRestMatrix
                        if (rest != null) System.arraycopy(rest, 0, basePose, 0, 16) else tm.getTransform(inst, basePose)
                    }

                    var statePitch = 0f
                    var stateYaw = 0f
                    var stateRoll = 0f

                    when (currentCompanionState) {
                        CompanionState.LISTENING -> {
                            // Head sideways listening attentively to user
                            statePitch = 10f
                            stateYaw = -16f
                            stateRoll = 14f
                        }
                        CompanionState.THINKING -> {
                            // Head tilted thinking with hand on chin
                            statePitch = -12f
                            stateYaw = 10f
                            stateRoll = -8f
                        }
                        CompanionState.SLEEPY -> {
                            statePitch = 24f
                            stateRoll = 8f
                        }
                        CompanionState.TALKING -> {
                            statePitch = sin(stateTimeSec * 7.0f) * 6.0f
                            stateYaw = cos(stateTimeSec * 3.5f) * 4.0f
                        }
                        CompanionState.CELEBRATING -> {
                            statePitch = sin(stateTimeSec * 9.0f) * 7.0f
                            stateRoll = sin(stateTimeSec * 4.5f) * 5.0f
                        }
                        CompanionState.IDLE -> Unit
                    }

                    val rot = FloatArray(16)
                    val out = FloatArray(16)
                    Matrix.setIdentityM(rot, 0)
                    Matrix.rotateM(rot, 0, gazeYawDeg + stateYaw, 0f, 1f, 0f)
                    Matrix.rotateM(rot, 0, gazePitchDeg + statePitch, 1f, 0f, 0f)
                    Matrix.rotateM(rot, 0, stateRoll, 0f, 0f, 1f)
                    Matrix.multiplyMM(out, 0, basePose, 0, rot, 0)
                    tm.setTransform(inst, out)
                }
            }

            // PROMINENT ARM GESTURES
            // 1. LISTENING: Hand cupped to ear
            // 2. THINKING: Hand to chin
            // 3. CELEBRATING: Both arms straight into the air!
            fun applyBoneRotation(entity: Int, restMatrix: FloatArray?, pitchDeg: Float, yawDeg: Float, rollDeg: Float) {
                if (entity == 0) return
                val inst = tm.getInstance(entity)
                if (inst != 0) {
                    val base = FloatArray(16)
                    if (hasAnim) {
                        tm.getTransform(inst, base)
                    } else {
                        val rest = restMatrix
                        if (rest != null) System.arraycopy(rest, 0, base, 0, 16) else tm.getTransform(inst, base)
                    }
                    val rot = FloatArray(16)
                    val out = FloatArray(16)
                    Matrix.setIdentityM(rot, 0)
                    Matrix.rotateM(rot, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(rot, 0, pitchDeg, 1f, 0f, 0f)
                    Matrix.rotateM(rot, 0, rollDeg, 0f, 0f, 1f)
                    Matrix.multiplyMM(out, 0, base, 0, rot, 0)
                    tm.setTransform(inst, out)
                }
            }

            when (currentCompanionState) {
                CompanionState.LISTENING -> {
                    // Right hand raised up to right ear
                    applyBoneRotation(rightArmEntity, rightArmRestMatrix, pitchDeg = -65f, yawDeg = 25f, rollDeg = 70f)
                    applyBoneRotation(rightForeArmEntity, rightForeArmRestMatrix, pitchDeg = -85f, yawDeg = 10f, rollDeg = 20f)
                }
                CompanionState.THINKING -> {
                    // Right hand raised under chin / beard
                    applyBoneRotation(rightArmEntity, rightArmRestMatrix, pitchDeg = -45f, yawDeg = -20f, rollDeg = 40f)
                    applyBoneRotation(rightForeArmEntity, rightForeArmRestMatrix, pitchDeg = -80f, yawDeg = -15f, rollDeg = 30f)
                }
                CompanionState.CELEBRATING -> {
                    // Both arms straight into the air cheering!
                    val cheerPulse = sin(stateTimeSec * 7.5f) * 8f
                    applyBoneRotation(rightArmEntity, rightArmRestMatrix, pitchDeg = -125f + cheerPulse, yawDeg = 15f, rollDeg = 60f)
                    applyBoneRotation(rightForeArmEntity, rightForeArmRestMatrix, pitchDeg = -15f, yawDeg = 0f, rollDeg = 0f)

                    applyBoneRotation(leftArmEntity, leftArmRestMatrix, pitchDeg = -125f + cheerPulse, yawDeg = -15f, rollDeg = -60f)
                    applyBoneRotation(leftForeArmEntity, leftForeArmRestMatrix, pitchDeg = -15f, yawDeg = 0f, rollDeg = 0f)
                }
                else -> Unit
            }

            if (hasAnim || headEntity != 0 || rightArmEntity != 0 || leftArmEntity != 0) {
                animator.updateBoneMatrices()
            }

            if (morphBindings.isNotEmpty()) {
                val isSleepy = currentCompanionState == CompanionState.SLEEPY
                val blinkWeight = computeSpikeBlinkWeight(elapsedSec, animationsEnabled, isSleepy)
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
