package au.iris.local.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Debug
import au.iris.local.packs.OptionalMlPackManager

data class BenchmarkEntry(
    val operation: String,
    val engineLabel: String,
    val durationMs: Long,
    val peakRamMb: Long,
    val packSizeMb: Int,
    val notes: String,
)

data class BenchmarkSummary(
    val plainMs: Long,
    val mlMs: Long,
    val deltaMs: Long,
    val plainRamMb: Long,
    val mlRamMb: Long,
    val deltaRamMb: Long,
    val headline: String,
)

/**
 * Pure-Kotlin benchmark comparison builder (reusable in JVM unit tests).
 */
fun buildBenchmarkComparison(
    plainMs: Long,
    mlMs: Long,
    plainRamMb: Long,
    mlRamMb: Long,
): BenchmarkSummary {
    val deltaMs = mlMs - plainMs
    val deltaRamMb = mlRamMb - plainRamMb
    val timingWord = when {
        deltaMs > 0 -> "+${deltaMs} ms slower than plain Android"
        deltaMs < 0 -> "${-deltaMs} ms faster than plain Android"
        else -> "same speed as plain Android"
    }
    val ramWord = when {
        deltaRamMb > 0 -> "+${deltaRamMb} MB RAM"
        deltaRamMb < 0 -> "${-deltaRamMb} MB less RAM"
        else -> "same RAM"
    }
    return BenchmarkSummary(
        plainMs = plainMs,
        mlMs = mlMs,
        deltaMs = deltaMs,
        plainRamMb = plainRamMb,
        mlRamMb = mlRamMb,
        deltaRamMb = deltaRamMb,
        headline = "ML packs: $timingWord ($ramWord).",
    )
}

data class StudioBenchmarkReport(
    val entries: List<BenchmarkEntry>,
    val summary: BenchmarkSummary,
    val ranAtMs: Long,
)

/**
 * Benchmarks the built-in plain-Android Canvas/ColorMatrix operations on a lightweight
 * 512x512 test frame. No neural ML pack is used yet, so every row measures built-in code.
 */
object StudioBenchmarkEngine {
    fun runBenchmark(context: Context): StudioBenchmarkReport {
        val packManager = OptionalMlPackManager(context)
        val mlEngine = StudioMlEngine(context, packManager)
        val testBitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val entries = mutableListOf<BenchmarkEntry>()

        // 1. Plain-Android Colour Filter
        val plainFilterStart = System.currentTimeMillis()
        val plainFiltered = StudioImageProcessor.applyFilterPreset(
            testBitmap,
            StudioFilterPreset.CARTOONIFY,
            StyleStrength.MEDIUM.fraction,
        )
        val plainFilterMs = (System.currentTimeMillis() - plainFilterStart).coerceAtLeast(1L)
        val plainPssMb = readProcessPssMb()
        if (plainFiltered !== testBitmap) plainFiltered.recycle()

        entries.add(
            BenchmarkEntry(
                operation = "Style Filter",
                engineLabel = "Plain Android ColorMatrix",
                durationMs = plainFilterMs,
                peakRamMb = plainPssMb,
                packSizeMb = 0,
                notes = "Built-in filter; no download needed.",
            )
        )

        // 2. Plain-Android Magic Eraser
        val plainEraseStart = System.currentTimeMillis()
        val plainErased = StudioImageProcessor.applyMagicEraser(
            testBitmap,
            listOf(RectF(0.35f, 0.35f, 0.65f, 0.65f)),
        )
        val plainEraseMs = (System.currentTimeMillis() - plainEraseStart).coerceAtLeast(1L)
        if (plainErased !== testBitmap) plainErased.recycle()

        entries.add(
            BenchmarkEntry(
                operation = "Inpainting",
                engineLabel = "Plain Android Patch Blend",
                durationMs = plainEraseMs,
                peakRamMb = readProcessPssMb(),
                packSizeMb = 0,
                notes = "Built-in pixel blend; best for small blemishes.",
            )
        )

        // 3. Style through the Studio engine (built-in code path today)
        val mlStart = System.currentTimeMillis()
        val (mlStyled, _) = mlEngine.applyStyle(
            testBitmap,
            StudioFilterPreset.CARTOONIFY,
            StyleStrength.MEDIUM,
        )
        val mlStyleMs = (System.currentTimeMillis() - mlStart).coerceAtLeast(1L)
        if (mlStyled !== testBitmap) mlStyled.recycle()
        val mlPssMb = readProcessPssMb()

        entries.add(
            BenchmarkEntry(
                operation = "Style via Studio engine",
                engineLabel = "Built-in filter (CartoonGAN not used yet)",
                durationMs = mlStyleMs,
                peakRamMb = mlPssMb,
                packSizeMb = 0,
                notes = "Built-in filter ran. No neural style model is used yet.",
            )
        )

        // 4. Upscale through the Studio engine, timed for real
        val tileCount = computeUpscaleTiles(testBitmap.width, testBitmap.height, tileSize = 256).size
        val upscaleStart = System.currentTimeMillis()
        val (upscaled, _) = mlEngine.upscale(testBitmap)
        val upscaleMs = (System.currentTimeMillis() - upscaleStart).coerceAtLeast(1L)
        if (upscaled !== testBitmap) upscaled.recycle()
        val upscalePssMb = readProcessPssMb()

        entries.add(
            BenchmarkEntry(
                operation = "Upscale (256 px tile plan)",
                engineLabel = "Built-in upscale (MobileSR not used yet), $tileCount planned tiles",
                durationMs = upscaleMs,
                peakRamMb = upscalePssMb,
                packSizeMb = 0,
                notes = "Built-in sharpen and upscale ran. No neural upscaler is used yet.",
            )
        )

        testBitmap.recycle()

        val plainTotalMs = plainFilterMs + plainEraseMs
        val summary = buildBenchmarkComparison(
            plainMs = plainTotalMs,
            mlMs = mlStyleMs + plainEraseMs,
            plainRamMb = plainPssMb,
            mlRamMb = mlPssMb,
        ).copy(headline = STUDIO_BUILT_IN_ONLY_HEADLINE)

        return StudioBenchmarkReport(
            entries = entries,
            summary = summary,
            ranAtMs = System.currentTimeMillis(),
        )
    }

    private fun readProcessPssMb(): Long {
        return runCatching {
            val info = Debug.MemoryInfo()
            Debug.getMemoryInfo(info)
            (info.totalPss / 1024L).coerceAtLeast(1L)
        }.getOrDefault(64L)
    }
}
