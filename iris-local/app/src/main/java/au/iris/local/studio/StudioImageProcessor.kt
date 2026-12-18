package au.iris.local.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Offline, non-destructive photo processor and privacy-safe storage helper for Iris Studio.
 * All image operations stay on-device and cap working bitmaps at 2048 px on the longest side.
 */
object StudioImageProcessor {
    const val MAX_STUDIO_EDGE_PX = 2048
    private const val HISTORY_LOG_FILE = "iris_studio_history.json"
    private const val MAX_HISTORY_ENTRIES = 50

    fun loadPhotoSafely(context: Context, uri: Uri): Bitmap? {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        var sampleSize = 1
        while ((srcWidth / (sampleSize * 2)) >= MAX_STUDIO_EDGE_PX ||
            (srcHeight / (sampleSize * 2)) >= MAX_STUDIO_EDGE_PX
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val oriented = applyExifOrientation(resolver, uri, decoded)
        val longest = max(oriented.width, oriented.height)
        if (longest <= MAX_STUDIO_EDGE_PX) {
            return oriented
        }

        val scale = MAX_STUDIO_EDGE_PX.toFloat() / longest.toFloat()
        val targetW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
        if (scaled !== oriented) {
            oriented.recycle()
        }
        return scaled
    }

    fun applyAutoEnhance(bitmap: Bitmap): Pair<Bitmap, String> {
        val width = bitmap.width
        val height = bitmap.height
        val step = max(1, minOf(width, height) / 48)
        var totalLuma = 0.0
        var minLuma = 255.0
        var maxLuma = 0.0
        var count = 0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val luma = 0.299 * r + 0.587 * g + 0.114 * b
                totalLuma += luma
                if (luma < minLuma) minLuma = luma
                if (luma > maxLuma) maxLuma = luma
                count++
                x += step
            }
            y += step
        }

        val avgLuma = if (count > 0) totalLuma / count else 128.0
        val spread = maxLuma - minLuma

        val brightnessLift = when {
            avgLuma < 85.0 -> 20f
            avgLuma < 115.0 -> 11f
            avgLuma > 185.0 -> -8f
            else -> 4f
        }
        val contrastGain = if (spread < 140.0) 1.18f else 1.10f
        val translate = (-0.5f * contrastGain + 0.5f) * 255f + brightnessLift

        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrastGain, 0f, 0f, 0f, translate,
                0f, contrastGain, 0f, 0f, translate,
                0f, 0f, contrastGain, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val saturationMatrix = ColorMatrix().apply { setSaturation(1.12f) }
        contrastMatrix.postConcat(saturationMatrix)

        val out = drawWithColorMatrix(bitmap, contrastMatrix)
        val summary = when {
            brightnessLift >= 11f -> "Gently lifted shadows and balanced contrast for a clearer look."
            brightnessLift < 0f -> "Softened bright highlights and balanced contrast."
            else -> "Balanced contrast and natural colour for a crisper look."
        }
        return out to summary
    }

    fun applyFilterPreset(
        bitmap: Bitmap,
        preset: StudioFilterPreset,
        strength: Float,
    ): Bitmap {
        val clampedStrength = strength.coerceIn(0f, 1f)
        if (preset == StudioFilterPreset.NONE || clampedStrength <= 0f) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }

        val filtered = when (preset) {
            StudioFilterPreset.NONE -> bitmap.copy(Bitmap.Config.ARGB_8888, false)
            StudioFilterPreset.AUTO_ENHANCE -> applyAutoEnhance(bitmap).first
            StudioFilterPreset.WARM_FILM_35MM -> drawWithColorMatrix(bitmap, warmFilmMatrix())
            StudioFilterPreset.POLAROID -> drawWithColorMatrix(bitmap, polaroidMatrix())
            StudioFilterPreset.NOIR_BW -> drawWithColorMatrix(bitmap, noirBwMatrix())
            StudioFilterPreset.SEPIA -> drawWithColorMatrix(bitmap, sepiaMatrix())
            StudioFilterPreset.CRISP_HDR -> drawWithColorMatrix(bitmap, crispHdrMatrix())
            StudioFilterPreset.GENTLE_NATURAL -> drawWithColorMatrix(bitmap, gentleNaturalMatrix())
            StudioFilterPreset.WATERCOLOUR -> applyWatercolour(bitmap)
            StudioFilterPreset.PENCIL_SKETCH -> applyPencilSketch(bitmap)
            StudioFilterPreset.INK_LINE_ART -> applyInkLineArt(bitmap)
            StudioFilterPreset.OIL_PAINT -> applyOilPaint(bitmap)
            StudioFilterPreset.CARTOONIFY -> applyCartoonify(bitmap)
        }

        if (clampedStrength >= 0.999f) {
            return filtered
        }

        val blended = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(blended)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (clampedStrength * 255f).roundToInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(filtered, 0f, 0f, paint)
        filtered.recycle()
        return blended
    }

    fun applyPrivacyBlurRegion(bitmap: Bitmap, normalizedRect: RectF): Bitmap {
        val left = (normalizedRect.left.coerceIn(0f, 1f) * bitmap.width).roundToInt()
        val top = (normalizedRect.top.coerceIn(0f, 1f) * bitmap.height).roundToInt()
        val right = (normalizedRect.right.coerceIn(0f, 1f) * bitmap.width).roundToInt()
        val bottom = (normalizedRect.bottom.coerceIn(0f, 1f) * bitmap.height).roundToInt()

        val out = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (right <= left + 2 || bottom <= top + 2) {
            return out
        }

        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        val blurredCrop = boxBlurBitmap(crop, downscaleFactor = 14)
        crop.recycle()

        val canvas = Canvas(out)
        val dst = Rect(left, top, right, bottom)
        canvas.drawBitmap(blurredCrop, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        blurredCrop.recycle()
        return out
    }

    /**
     * Performs a safe 2x filtered upscale (capped at [MAX_STUDIO_EDGE_PX]) with gentle
     * on-device noise reduction and unsharp-mask detail restoration.
     */
    fun applyOfflineUpscaleAndRestore(bitmap: Bitmap): Pair<Bitmap, String> {
        val desiredW = bitmap.width * 2
        val desiredH = bitmap.height * 2
        val longest = max(desiredW, desiredH).coerceAtLeast(1)
        val scale = if (longest > MAX_STUDIO_EDGE_PX) {
            MAX_STUDIO_EDGE_PX.toFloat() / longest.toFloat()
        } else {
            1f
        }
        val targetW = (desiredW * scale).roundToInt().coerceAtLeast(bitmap.width)
        val targetH = (desiredH * scale).roundToInt().coerceAtLeast(bitmap.height)
        val upscaled = if (targetW == bitmap.width && targetH == bitmap.height) {
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }

        val w = upscaled.width
        val h = upscaled.height
        val src = IntArray(w * h)
        upscaled.getPixels(src, 0, w, 0, 0, w, h)
        val smoothed = boxSmoothPixels(src, w, h, radius = 1)
        val out = IntArray(w * h)

        for (i in src.indices) {
            val orig = src[i]
            val blur = smoothed[i]
            val or = (orig shr 16) and 0xFF
            val og = (orig shr 8) and 0xFF
            val ob = orig and 0xFF
            val br = (blur shr 16) and 0xFF
            val bg = (blur shr 8) and 0xFF
            val bb = blur and 0xFF

            // Gentle denoise in flat areas, subtle unsharp mask on real edges.
            val dr = or - br
            val dg = og - bg
            val db = ob - bb
            val nr = if (abs(dr) < 8) (or + br) / 2 else or + (dr * 0.45f).roundToInt()
            val ng = if (abs(dg) < 8) (og + bg) / 2 else og + (dg * 0.45f).roundToInt()
            val nb = if (abs(db) < 8) (ob + bb) / 2 else ob + (db * 0.45f).roundToInt()
            out[i] = packRgb(nr, ng, nb)
        }
        upscaled.setPixels(out, 0, w, 0, 0, w, h)

        val summary = if (targetW > bitmap.width) {
            "Upscaled to ${targetW}×${targetH} px, softened grain, and sharpened fine detail."
        } else {
            "Softened grain and gently sharpened fine detail at ${targetW}×${targetH} px."
        }
        return upscaled to summary
    }

    /**
     * Removes unwanted clutter or objects offline using multi-pass boundary-diffusion inpainting.
     */
    fun applyMagicEraser(bitmap: Bitmap, maskRects: List<RectF>): Bitmap {
        val out = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (maskRects.isEmpty()) return out

        val width = out.width
        val height = out.height
        val pixels = IntArray(width * height)
        out.getPixels(pixels, 0, width, 0, 0, width, height)

        for (rect in maskRects) {
            val left = (rect.left.coerceIn(0f, 1f) * width).roundToInt().coerceIn(0, width - 1)
            val top = (rect.top.coerceIn(0f, 1f) * height).roundToInt().coerceIn(0, height - 1)
            val right = (rect.right.coerceIn(0f, 1f) * width).roundToInt().coerceIn(left + 1, width)
            val bottom = (rect.bottom.coerceIn(0f, 1f) * height).roundToInt().coerceIn(top + 1, height)
            if (right - left < 2 || bottom - top < 2) continue

            // Seed masked region by inverse-distance interpolation from the 4 surrounding borders.
            for (y in top until bottom) {
                val topY = max(0, top - 1)
                val botY = min(height - 1, bottom)
                val dTop = (y - top + 1).toFloat()
                val dBot = (bottom - y).toFloat()
                for (x in left until right) {
                    val leftX = max(0, left - 1)
                    val rightX = min(width - 1, right)
                    val dLeft = (x - left + 1).toFloat()
                    val dRight = (right - x).toFloat()

                    val wTop = if (top > 0) 1f / dTop else 0f
                    val wBot = if (bottom < height) 1f / dBot else 0f
                    val wLeft = if (left > 0) 1f / dLeft else 0f
                    val wRight = if (right < width) 1f / dRight else 0f
                    val wSum = (wTop + wBot + wLeft + wRight).coerceAtLeast(1e-4f)

                    val pTop = pixels[topY * width + x]
                    val pBot = pixels[botY * width + x]
                    val pLeft = pixels[y * width + leftX]
                    val pRight = pixels[y * width + rightX]

                    val r = (((pTop shr 16) and 0xFF) * wTop +
                        ((pBot shr 16) and 0xFF) * wBot +
                        ((pLeft shr 16) and 0xFF) * wLeft +
                        ((pRight shr 16) and 0xFF) * wRight) / wSum
                    val g = (((pTop shr 8) and 0xFF) * wTop +
                        ((pBot shr 8) and 0xFF) * wBot +
                        ((pLeft shr 8) and 0xFF) * wLeft +
                        ((pRight shr 8) and 0xFF) * wRight) / wSum
                    val b = ((pTop and 0xFF) * wTop +
                        (pBot and 0xFF) * wBot +
                        (pLeft and 0xFF) * wLeft +
                        (pRight and 0xFF) * wRight) / wSum

                    pixels[y * width + x] = (0xFF shl 24) or
                        (r.roundToInt().coerceIn(0, 255) shl 16) or
                        (g.roundToInt().coerceIn(0, 255) shl 8) or
                        b.roundToInt().coerceIn(0, 255)
                }
            }

            // Multi-pass inward boundary diffusion to smooth out seams.
            val padLeft = max(1, left - 2)
            val padTop = max(1, top - 2)
            val padRight = min(width - 1, right + 2)
            val padBottom = min(height - 1, bottom + 2)
            val passes = min(20, max(8, max(right - left, bottom - top) / 10))
            val scratch = pixels.copyOf()

            repeat(passes) {
                for (y in padTop until padBottom) {
                    val rowOffset = y * width
                    for (x in padLeft until padRight) {
                        if (x !in left until right || y !in top until bottom) continue
                        var rAcc = 0
                        var gAcc = 0
                        var bAcc = 0
                        for (dy in -1..1) {
                            val nRow = (y + dy) * width
                            for (dx in -1..1) {
                                val np = pixels[nRow + x + dx]
                                rAcc += (np shr 16) and 0xFF
                                gAcc += (np shr 8) and 0xFF
                                bAcc += np and 0xFF
                            }
                        }
                        scratch[rowOffset + x] = (0xFF shl 24) or
                            ((rAcc / 9) shl 16) or
                            ((gAcc / 9) shl 8) or
                            (bAcc / 9)
                    }
                }
                for (y in top until bottom) {
                    val rowOffset = y * width
                    System.arraycopy(scratch, rowOffset + left, pixels, rowOffset + left, right - left)
                }
            }
        }

        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    suspend fun segmentSubjectCutout(bitmap: Bitmap): Result<Bitmap> = runCatching {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val result = segmenter.process(inputImage).awaitResult()
            val foreground = result.foregroundBitmap
                ?: throw IllegalStateException("No clear subject was found in this photo.")
            foreground.copy(Bitmap.Config.ARGB_8888, false)
        } finally {
            runCatching { segmenter.close() }
        }
    }.recoverCatching { err ->
        throw IllegalStateException(
            err.message ?: "Subject segmentation is still preparing offline. Please try again in a moment.",
            err,
        )
    }

    suspend fun blurBackground(bitmap: Bitmap): Result<Bitmap> =
        segmentSubjectCutout(bitmap).mapCatching { foreground ->
            val blurredBg = boxBlurBitmap(bitmap, downscaleFactor = 12)
            val out = blurredBg.copy(Bitmap.Config.ARGB_8888, true)
            blurredBg.recycle()
            val canvas = Canvas(out)
            canvas.drawBitmap(foreground, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))
            foreground.recycle()
            out
        }

    fun saveToIrisStudioGallery(
        context: Context,
        bitmap: Bitmap,
        isPng: Boolean,
        stripLocationData: Boolean = true,
        appliedLabels: List<String> = emptyList(),
    ): Uri? {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (isPng) "png" else "jpg"
        val mime = if (isPng) "image/png" else "image/jpeg"
        val displayName = "iris_studio_$stamp.$ext"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Iris Studio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values) ?: return null

        val savedOk = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (isPng) 100 else 94
                // Re-encoding from the in-memory Bitmap strips EXIF/GPS location metadata cleanly.
                bitmap.compress(format, quality, out)
            } ?: false
        }.getOrDefault(false)

        if (!savedOk) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publish = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publish, null, null)
        }

        recordMetadataHistory(
            context = appContext,
            displayName = displayName,
            stripLocationData = stripLocationData,
            appliedLabels = appliedLabels,
        )
        return uri
    }

    fun stageShareImage(context: Context, bitmap: Bitmap, isPng: Boolean): Uri? {
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        val ext = if (isPng) "png" else "jpg"
        val file = File(dir, "iris_studio_share_${System.currentTimeMillis()}.$ext")
        val ok = runCatching {
            file.outputStream().use { out ->
                val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (isPng) 100 else 92
                bitmap.compress(format, quality, out)
            }
        }.getOrDefault(false)
        if (!ok) return null

        return runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file,
            )
        }.getOrNull()
    }

    private fun recordMetadataHistory(
        context: Context,
        displayName: String,
        stripLocationData: Boolean,
        appliedLabels: List<String>,
    ) {
        runCatching {
            val logFile = File(context.filesDir, HISTORY_LOG_FILE)
            val existing = if (logFile.exists()) {
                runCatching { JSONArray(logFile.readText()) }.getOrElse { JSONArray() }
            } else {
                JSONArray()
            }
            val entry = JSONObject().apply {
                put("fileName", displayName)
                put("savedAtMillis", System.currentTimeMillis())
                put("locationStripped", stripLocationData)
                put("edits", JSONArray(appliedLabels))
            }
            existing.put(entry)
            val trimmed = JSONArray()
            val start = max(0, existing.length() - MAX_HISTORY_ENTRIES)
            for (i in start until existing.length()) {
                trimmed.put(existing.get(i))
            }
            logFile.writeText(trimmed.toString(2))
        }
    }

    private fun applyExifOrientation(
        resolver: android.content.ContentResolver,
        uri: Uri,
        bitmap: Bitmap,
    ): Bitmap {
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    private fun drawWithColorMatrix(bitmap: Bitmap, matrix: ColorMatrix): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return out
    }

    private fun boxBlurBitmap(bitmap: Bitmap, downscaleFactor: Int): Bitmap {
        val smallW = (bitmap.width / downscaleFactor).coerceAtLeast(8)
        val smallH = (bitmap.height / downscaleFactor).coerceAtLeast(8)
        val tiny = Bitmap.createScaledBitmap(bitmap, smallW, smallH, true)
        val blurred = Bitmap.createScaledBitmap(tiny, bitmap.width, bitmap.height, true)
        if (tiny !== blurred) {
            tiny.recycle()
        }
        return blurred
    }

    private fun applyWatercolour(bitmap: Bitmap): Bitmap {
        val sat = ColorMatrix().apply { setSaturation(1.25f) }
        val saturated = drawWithColorMatrix(bitmap, sat)
        val working = createWorkingCopy(saturated, maxEdge = 960)
        if (working !== saturated) saturated.recycle()

        val w = working.width
        val h = working.height
        val src = IntArray(w * h)
        working.getPixels(src, 0, w, 0, 0, w, h)
        val smoothed = boxSmoothPixels(src, w, h, radius = 2)
        val edges = computeLumaEdgeMap(src, w, h)

        val out = IntArray(w * h)
        for (i in out.indices) {
            val px = smoothed[i]
            val r = quantiseChannel((px shr 16) and 0xFF, step = 20)
            val g = quantiseChannel((px shr 8) and 0xFF, step = 20)
            val b = quantiseChannel(px and 0xFF, step = 20)
            val edgeShade = if (edges[i] > 42) 0.78f else 1f
            out[i] = packRgb(
                (r * edgeShade).roundToInt(),
                (g * edgeShade).roundToInt(),
                (b * edgeShade).roundToInt(),
            )
        }
        working.setPixels(out, 0, w, 0, 0, w, h)
        return rescaleToOriginalIfNeeded(working, bitmap.width, bitmap.height)
    }

    private fun applyPencilSketch(bitmap: Bitmap): Bitmap {
        val working = createWorkingCopy(bitmap, maxEdge = 960)
        val w = working.width
        val h = working.height
        val src = IntArray(w * h)
        working.getPixels(src, 0, w, 0, 0, w, h)

        val grey = IntArray(w * h)
        val inverted = IntArray(w * h)
        for (i in src.indices) {
            val luma = pixelLuma(src[i])
            grey[i] = luma
            val inv = 255 - luma
            inverted[i] = packRgb(inv, inv, inv)
        }
        val blurredInv = boxSmoothPixels(inverted, w, h, radius = 3)
        val out = IntArray(w * h)
        for (i in out.indices) {
            val base = grey[i]
            val invBlur = (blurredInv[i] and 0xFF).coerceAtMost(254)
            val dodged = ((base shl 8) / (255 - invBlur)).coerceIn(0, 255)
            // Warm paper tint for a calm graphite look.
            out[i] = packRgb(dodged, (dodged * 0.99f).roundToInt(), (dodged * 0.96f).roundToInt())
        }
        working.setPixels(out, 0, w, 0, 0, w, h)
        return rescaleToOriginalIfNeeded(working, bitmap.width, bitmap.height)
    }

    private fun applyInkLineArt(bitmap: Bitmap): Bitmap {
        val working = createWorkingCopy(bitmap, maxEdge = 960)
        val w = working.width
        val h = working.height
        val src = IntArray(w * h)
        working.getPixels(src, 0, w, 0, 0, w, h)
        val edges = computeLumaEdgeMap(src, w, h)

        val out = IntArray(w * h)
        for (i in out.indices) {
            val ink = (255 - (edges[i] * 2.4f).roundToInt()).coerceIn(22, 252)
            out[i] = packRgb(ink, ink, (ink * 0.97f).roundToInt())
        }
        working.setPixels(out, 0, w, 0, 0, w, h)
        return rescaleToOriginalIfNeeded(working, bitmap.width, bitmap.height)
    }

    private fun applyOilPaint(bitmap: Bitmap): Bitmap {
        val sat = ColorMatrix().apply { setSaturation(1.20f) }
        val saturated = drawWithColorMatrix(bitmap, sat)
        val working = createWorkingCopy(saturated, maxEdge = 768)
        if (working !== saturated) saturated.recycle()

        val w = working.width
        val h = working.height
        val src = IntArray(w * h)
        working.getPixels(src, 0, w, 0, 0, w, h)
        val smoothed = boxSmoothPixels(src, w, h, radius = 3)

        val out = IntArray(w * h)
        for (i in out.indices) {
            val px = smoothed[i]
            val r = quantiseChannel((px shr 16) and 0xFF, step = 28)
            val g = quantiseChannel((px shr 8) and 0xFF, step = 28)
            val b = quantiseChannel(px and 0xFF, step = 28)
            out[i] = packRgb(r, g, b)
        }
        working.setPixels(out, 0, w, 0, 0, w, h)
        return rescaleToOriginalIfNeeded(working, bitmap.width, bitmap.height)
    }

    private fun applyCartoonify(bitmap: Bitmap): Bitmap {
        val sat = ColorMatrix().apply { setSaturation(1.30f) }
        val saturated = drawWithColorMatrix(bitmap, sat)
        val working = createWorkingCopy(saturated, maxEdge = 960)
        if (working !== saturated) saturated.recycle()

        val w = working.width
        val h = working.height
        val src = IntArray(w * h)
        working.getPixels(src, 0, w, 0, 0, w, h)
        val smoothed = boxSmoothPixels(src, w, h, radius = 2)
        val edges = computeLumaEdgeMap(src, w, h)

        val out = IntArray(w * h)
        for (i in out.indices) {
            if (edges[i] > 55) {
                out[i] = packRgb(24, 24, 28)
            } else {
                val px = smoothed[i]
                out[i] = packRgb(
                    quantiseChannel((px shr 16) and 0xFF, step = 36),
                    quantiseChannel((px shr 8) and 0xFF, step = 36),
                    quantiseChannel(px and 0xFF, step = 36),
                )
            }
        }
        working.setPixels(out, 0, w, 0, 0, w, h)
        return rescaleToOriginalIfNeeded(working, bitmap.width, bitmap.height)
    }

    private fun createWorkingCopy(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }
        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(16)
        val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun rescaleToOriginalIfNeeded(working: Bitmap, targetW: Int, targetH: Int): Bitmap {
        if (working.width == targetW && working.height == targetH) {
            return working
        }
        val scaled = Bitmap.createScaledBitmap(working, targetW, targetH, true)
        if (scaled !== working) {
            working.recycle()
        }
        return scaled
    }

    private fun boxSmoothPixels(src: IntArray, width: Int, height: Int, radius: Int): IntArray {
        val out = IntArray(src.size)
        val area = (radius * 2 + 1) * (radius * 2 + 1)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var rAcc = 0
                var gAcc = 0
                var bAcc = 0
                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    val row = ny * width
                    for (dx in -radius..radius) {
                        val nx = (x + dx).coerceIn(0, width - 1)
                        val px = src[row + nx]
                        rAcc += (px shr 16) and 0xFF
                        gAcc += (px shr 8) and 0xFF
                        bAcc += px and 0xFF
                    }
                }
                out[y * width + x] = packRgb(rAcc / area, gAcc / area, bAcc / area)
            }
        }
        return out
    }

    private fun computeLumaEdgeMap(src: IntArray, width: Int, height: Int): IntArray {
        val edges = IntArray(src.size)
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val gx = abs(pixelLuma(src[row + x + 1]) - pixelLuma(src[row + x - 1]))
                val gy = abs(pixelLuma(src[(y + 1) * width + x]) - pixelLuma(src[(y - 1) * width + x]))
                edges[row + x] = (gx + gy).coerceIn(0, 255)
            }
        }
        return edges
    }

    private fun pixelLuma(px: Int): Int {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return ((77 * r + 150 * g + 29 * b) shr 8).coerceIn(0, 255)
    }

    private fun quantiseChannel(value: Int, step: Int): Int =
        ((value + step / 2) / step * step).coerceIn(0, 255)

    private fun packRgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)

    private fun warmFilmMatrix(): ColorMatrix = ColorMatrix(
        floatArrayOf(
            1.10f, 0.04f, 0f, 0f, 10f,
            0.02f, 1.02f, 0f, 0f, 4f,
            0f, 0f, 0.88f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    private fun polaroidMatrix(): ColorMatrix = ColorMatrix(
        floatArrayOf(
            1.12f, 0.03f, 0.02f, 0f, 12f,
            0f, 1.05f, 0.03f, 0f, 8f,
            0.02f, 0.04f, 0.92f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    private fun noirBwMatrix(): ColorMatrix {
        val bw = ColorMatrix().apply { setSaturation(0f) }
        val contrast = ColorMatrix(
            floatArrayOf(
                1.25f, 0f, 0f, 0f, -24f,
                0f, 1.25f, 0f, 0f, -24f,
                0f, 0f, 1.25f, 0f, -24f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        bw.postConcat(contrast)
        return bw
    }

    private fun sepiaMatrix(): ColorMatrix = ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    private fun crispHdrMatrix(): ColorMatrix {
        val contrast = ColorMatrix(
            floatArrayOf(
                1.20f, 0f, 0f, 0f, -18f,
                0f, 1.20f, 0f, 0f, -18f,
                0f, 0f, 1.20f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val saturation = ColorMatrix().apply { setSaturation(1.22f) }
        contrast.postConcat(saturation)
        return contrast
    }

    private fun gentleNaturalMatrix(): ColorMatrix = ColorMatrix(
        floatArrayOf(
            1.04f, 0.02f, 0f, 0f, 6f,
            0f, 1.03f, 0.01f, 0f, 4f,
            0f, 0.01f, 0.98f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { value ->
            if (cont.isActive) cont.resume(value)
        }
        addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
