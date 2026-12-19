package au.iris.local.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import au.iris.local.packs.OptionalMlPackManager
import au.iris.local.system.HeavyConsumer
import au.iris.local.system.MemoryBudgetManager
import kotlin.math.min

/** Benchmark headline while every Studio operation still runs built-in code. */
const val STUDIO_BUILT_IN_ONLY_HEADLINE = "Built-in mode only. No ML pack is used yet."

/**
 * Pure-Kotlin note builder: states plainly that built-in processing ran and the named
 * neural model is not used yet (reusable in JVM unit tests).
 */
fun studioBuiltInNote(operation: String, modelName: String, detail: String): String =
    "$operation: built-in processing used ($modelName not used yet). $detail"

/**
 * Pure-Kotlin tile rectangle for memory-safe tiled super-resolution on 8 GB devices.
 */
data class TileRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

/**
 * Pure-Kotlin tile-grid planner for MobileSR / Real-ESRGAN upscaling.
 * Guarantees full coverage of [width] x [height] without gaps or negative bounds.
 */
fun computeUpscaleTiles(
    width: Int,
    height: Int,
    tileSize: Int = 256,
): List<TileRect> {
    if (width <= 0 || height <= 0 || tileSize <= 0) return emptyList()
    val tiles = mutableListOf<TileRect>()
    var y = 0
    while (y < height) {
        val bottom = min(y + tileSize, height)
        var x = 0
        while (x < width) {
            val right = min(x + tileSize, width)
            tiles.add(TileRect(left = x, top = y, right = right, bottom = bottom))
            x = right
        }
        y = bottom
    }
    return tiles
}

data class StudioMlCapabilities(
    val inpaintPackReady: Boolean,
    val upscalePackReady: Boolean,
    val stylePackReady: Boolean,
)

interface StudioMlProcessor {
    fun capabilities(): StudioMlCapabilities
    fun inpaint(
        bitmap: Bitmap,
        regions: List<RectF>,
        currentHeavyConsumer: HeavyConsumer = HeavyConsumer.NONE,
        onUnloadGemma: (() -> Unit)? = null,
    ): Pair<Bitmap, String>

    fun upscale(
        bitmap: Bitmap,
        currentHeavyConsumer: HeavyConsumer = HeavyConsumer.NONE,
        onUnloadGemma: (() -> Unit)? = null,
    ): Pair<Bitmap, String>

    fun applyStyle(
        bitmap: Bitmap,
        preset: StudioFilterPreset,
        strength: StyleStrength,
        currentHeavyConsumer: HeavyConsumer = HeavyConsumer.NONE,
        onUnloadGemma: (() -> Unit)? = null,
    ): Pair<Bitmap, String>
}

/**
 * Studio processor. Every operation currently runs the built-in [StudioImageProcessor];
 * no neural model is loaded, even if an optional pack file is present.
 */
class StudioMlEngine(
    private val context: Context,
    private val packManager: OptionalMlPackManager = OptionalMlPackManager(context),
) : StudioMlProcessor {

    override fun capabilities(): StudioMlCapabilities = StudioMlCapabilities(
        inpaintPackReady = packManager.isPackInstalledAndVerified(au.iris.local.packs.OptionalMlPackId.STUDIO_MIGAN_INPAINT),
        upscalePackReady = packManager.isPackInstalledAndVerified(au.iris.local.packs.OptionalMlPackId.STUDIO_MOBILESR_UPSCALE),
        stylePackReady = packManager.isPackInstalledAndVerified(au.iris.local.packs.OptionalMlPackId.STUDIO_CARTOONGAN_STYLE),
    )

    override fun inpaint(
        bitmap: Bitmap,
        regions: List<RectF>,
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ): Pair<Bitmap, String> {
        requestStudioMemoryBudget(currentHeavyConsumer, onUnloadGemma)
        val output = StudioImageProcessor.applyMagicEraser(bitmap, regions)
        val note = studioBuiltInNote("Magic Eraser", "MI-GAN", "Plain-Android patch blend, 0 MB.")
        return output to note
    }

    override fun upscale(
        bitmap: Bitmap,
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ): Pair<Bitmap, String> {
        requestStudioMemoryBudget(currentHeavyConsumer, onUnloadGemma)
        val tiles = computeUpscaleTiles(bitmap.width, bitmap.height, tileSize = 256)
        val (restored, summary) = StudioImageProcessor.applyOfflineUpscaleAndRestore(bitmap)
        val note = studioBuiltInNote(
            "Upscale",
            "MobileSR",
            "Planned ${tiles.size} tiles of 256 px. $summary",
        )
        return restored to note
    }

    override fun applyStyle(
        bitmap: Bitmap,
        preset: StudioFilterPreset,
        strength: StyleStrength,
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ): Pair<Bitmap, String> {
        requestStudioMemoryBudget(currentHeavyConsumer, onUnloadGemma)
        val filtered = StudioImageProcessor.applyFilterPreset(bitmap, preset, strength.fraction)
        val note = studioBuiltInNote("Style filter", "CartoonGAN", preset.plainSummary)
        return filtered to note
    }

    private fun requestStudioMemoryBudget(
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ) {
        val availMb = MemoryBudgetManager.readAvailableRamMb(context)
        val plan = MemoryBudgetManager.evaluateMemoryTransition(
            current = currentHeavyConsumer,
            requested = HeavyConsumer.STUDIO_ML,
            availableRamMb = availMb,
        )
        if (plan.shouldUnloadGemma) {
            onUnloadGemma?.invoke()
        }
    }
}
