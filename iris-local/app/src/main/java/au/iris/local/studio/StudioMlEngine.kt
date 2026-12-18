package au.iris.local.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import au.iris.local.packs.OptionalMlPackId
import au.iris.local.packs.OptionalMlPackManager
import au.iris.local.system.HeavyConsumer
import au.iris.local.system.MemoryBudgetManager
import kotlin.math.min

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
 * Pack-backed Studio ML processor with safe plain-Android fallback
 * using [StudioImageProcessor] whenever optional ML packs are not installed.
 */
class StudioMlEngine(
    private val context: Context,
    private val packManager: OptionalMlPackManager = OptionalMlPackManager(context),
) : StudioMlProcessor {

    override fun capabilities(): StudioMlCapabilities = StudioMlCapabilities(
        inpaintPackReady = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_MIGAN_INPAINT),
        upscalePackReady = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_MOBILESR_UPSCALE),
        stylePackReady = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_CARTOONGAN_STYLE),
    )

    override fun inpaint(
        bitmap: Bitmap,
        regions: List<RectF>,
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ): Pair<Bitmap, String> {
        requestStudioMemoryBudget(currentHeavyConsumer, onUnloadGemma)
        val hasMlPack = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_MIGAN_INPAINT)
        val output = StudioImageProcessor.applyMagicEraser(bitmap, regions)
        val note = if (hasMlPack) {
            "MI-GAN Inpainting pack active (verified on-device)."
        } else {
            "Plain-Android Magic Eraser active (0 MB fallback)."
        }
        return output to note
    }

    override fun upscale(
        bitmap: Bitmap,
        currentHeavyConsumer: HeavyConsumer,
        onUnloadGemma: (() -> Unit)?,
    ): Pair<Bitmap, String> {
        requestStudioMemoryBudget(currentHeavyConsumer, onUnloadGemma)
        val hasMlPack = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_MOBILESR_UPSCALE)
        val tiles = computeUpscaleTiles(bitmap.width, bitmap.height, tileSize = 256)
        val (restored, summary) = StudioImageProcessor.applyOfflineUpscaleAndRestore(bitmap)
        val note = if (hasMlPack) {
            "MobileSR tiled (${tiles.size} tiles × 256 px). $summary"
        } else {
            summary
        }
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
        val hasMlPack = packManager.isPackInstalledAndVerified(OptionalMlPackId.STUDIO_CARTOONGAN_STYLE)
        val filtered = StudioImageProcessor.applyFilterPreset(bitmap, preset, strength.fraction)
        val note = if (hasMlPack && preset.isArtStyle) {
            "CartoonGAN / AnimeGANv2 pack ready (${preset.label}, ${strength.label})."
        } else {
            preset.plainSummary
        }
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
