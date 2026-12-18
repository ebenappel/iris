package au.iris.local.llm

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class TargetImageDimensions(
    val width: Int,
    val height: Int,
    val sampleSize: Int,
)

data class ProcessedImageResult(
    val fileName: String,
    val file: File,
    val width: Int,
    val height: Int,
    val byteSize: Int,
)

/**
 * Downscales, EXIF-normalises, and compresses picked/captured images into
 * app-private JPEG storage to keep S23 Ultra (8 GB RAM) peak memory well
 * within budget during on-device Gemma 4 E2B multimodal inference.
 */
object ImagePreprocessor {
    const val STANDARD_MAX_EDGE_PX = 1024
    const val FINE_TEXT_MAX_EDGE_PX = 1536
    const val MAX_PERSISTED_BYTES = 350 * 1024
    const val FINE_TEXT_MAX_PERSISTED_BYTES = 500 * 1024
    const val CHAT_IMAGES_DIR = "chat_images"
    const val CAMERA_CAPTURES_DIR = "camera_captures"

    private val STANDARD_JPEG_QUALITY_STEPS = intArrayOf(88, 80, 72, 64, 55, 45)
    private val FINE_TEXT_JPEG_QUALITY_STEPS = intArrayOf(88, 80, 72, 64)

    fun maxEdgeForMode(fineTextMode: Boolean): Int =
        if (fineTextMode) FINE_TEXT_MAX_EDGE_PX else STANDARD_MAX_EDGE_PX

    fun maxPersistedBytesForMode(fineTextMode: Boolean): Int =
        if (fineTextMode) FINE_TEXT_MAX_PERSISTED_BYTES else MAX_PERSISTED_BYTES

    fun jpegQualityStepsForMode(fineTextMode: Boolean): IntArray =
        if (fineTextMode) FINE_TEXT_JPEG_QUALITY_STEPS.copyOf() else STANDARD_JPEG_QUALITY_STEPS.copyOf()

    fun calculateTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxLongestEdge: Int,
    ): TargetImageDimensions {
        if (srcWidth <= 0 || srcHeight <= 0 || maxLongestEdge <= 0) {
            return TargetImageDimensions(width = 1, height = 1, sampleSize = 1)
        }

        var sampleSize = 1
        while ((srcWidth / (sampleSize * 2)) >= maxLongestEdge ||
            (srcHeight / (sampleSize * 2)) >= maxLongestEdge
        ) {
            sampleSize *= 2
        }

        val longest = max(srcWidth, srcHeight)
        if (longest <= maxLongestEdge) {
            return TargetImageDimensions(
                width = srcWidth,
                height = srcHeight,
                sampleSize = sampleSize,
            )
        }

        val scale = maxLongestEdge.toDouble() / longest.toDouble()
        val targetWidth = (srcWidth * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (srcHeight * scale).roundToInt().coerceAtLeast(1)
        return TargetImageDimensions(
            width = targetWidth,
            height = targetHeight,
            sampleSize = sampleSize,
        )
    }

    fun chatImagesDir(context: Context): File =
        File(context.applicationContext.filesDir, CHAT_IMAGES_DIR)

    fun imageFileFor(context: Context, fileName: String): File {
        val safeName = File(fileName).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(chatImagesDir(context), safeName)
    }

    fun deleteChatImage(context: Context, fileName: String?) {
        val name = fileName?.trim()?.takeIf { it.isNotEmpty() } ?: return
        runCatching {
            val target = imageFileFor(context, name)
            if (target.exists()) {
                target.delete()
            }
        }
    }

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, CAMERA_CAPTURES_DIR).apply { mkdirs() }
        val tempFile = File(dir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            tempFile,
        )
        return uri to tempFile
    }

    fun cleanupStaleCameraCaptures(
        context: Context,
        excludePath: String? = null,
        maxAgeMs: Long = 0L,
    ) {
        val dir = File(context.applicationContext.cacheDir, CAMERA_CAPTURES_DIR)
        if (!dir.exists() || !dir.isDirectory) return
        val cutoff = if (maxAgeMs > 0L) System.currentTimeMillis() - maxAgeMs else Long.MAX_VALUE
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile &&
                    file.absolutePath != excludePath &&
                    file.lastModified() <= cutoff
                ) {
                    file.delete()
                }
            }
        }
    }

    fun readBase64Jpeg(context: Context, fileName: String): String? {
        val file = imageFileFor(context, fileName)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.isEmpty()) null else Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun preprocessToPrivateJpeg(
        context: Context,
        sourceUri: Uri,
        fineTextMode: Boolean,
    ): Result<ProcessedImageResult> = runCatching {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val maxEdge = maxEdgeForMode(fineTextMode)

        val finalBitmap = decodeScaledOrientedBitmap(appContext, resolver, sourceUri, maxEdge)
        try {
            val jpegBytes = compressWithinBudget(finalBitmap, fineTextMode)
            val fileName = "img_${UUID.randomUUID()}.jpg"
            val imagesDir = chatImagesDir(appContext).apply { mkdirs() }
            val outFile = File(imagesDir, fileName)
            val tempOut = File(imagesDir, "$fileName.tmp")
            tempOut.writeBytes(jpegBytes)
            if (!tempOut.renameTo(outFile)) {
                outFile.writeBytes(jpegBytes)
                tempOut.delete()
            }

            ProcessedImageResult(
                fileName = fileName,
                file = outFile,
                width = finalBitmap.width,
                height = finalBitmap.height,
                byteSize = jpegBytes.size,
            )
        } finally {
            if (!finalBitmap.isRecycled) {
                finalBitmap.recycle()
            }
        }
    }

    private fun decodeScaledOrientedBitmap(
        appContext: Context,
        resolver: ContentResolver,
        sourceUri: Uri,
        maxEdge: Int,
    ): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoderOrNull(resolver, sourceUri, maxEdge)?.let { return it }
        }
        return decodeWithBitmapFactory(appContext, resolver, sourceUri, maxEdge)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoderOrNull(
        resolver: ContentResolver,
        sourceUri: Uri,
        maxEdge: Int,
    ): Bitmap? {
        try {
            val source = ImageDecoder.createSource(resolver, sourceUri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val srcWidth = info.size.width
                val srcHeight = info.size.height
                if (srcWidth <= 0 || srcHeight <= 0) {
                    throw IllegalStateException("The selected file is not a valid or supported image format.")
                }
                val target = calculateTargetDimensions(srcWidth, srcHeight, maxEdge)
                decoder.setTargetSize(target.width, target.height)
            }
        } catch (e: SecurityException) {
            throw IllegalStateException("Permission denied while opening the selected image.", e)
        } catch (e: FileNotFoundException) {
            throw IllegalStateException(
                "Could not open the selected image (file not found or no longer accessible).",
                e,
            )
        } catch (_: ImageDecoder.DecodeException) {
            // Fall back to BitmapFactory via a single-pass temp file for edge-case streams.
            return null
        } catch (e: IOException) {
            throw IllegalStateException(
                "Could not read or decode the selected image (${e.message ?: "I/O error"}).",
                e,
            )
        }
    }

    private fun decodeWithBitmapFactory(
        appContext: Context,
        resolver: ContentResolver,
        sourceUri: Uri,
        maxEdge: Int,
    ): Bitmap {
        val tempFile = copyUriToTempFile(appContext.cacheDir, resolver, sourceUri)
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)

            val srcWidth = bounds.outWidth
            val srcHeight = bounds.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                error("The selected file is not a valid or supported image format.")
            }

            val orientation = readExifOrientation(tempFile)
            val initialDims = calculateTargetDimensions(srcWidth, srcHeight, maxEdge)

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = initialDims.sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                ?: error("Could not decode the selected image (unsupported or corrupt image format).")

            var oriented: Bitmap? = null
            var scaled: Bitmap? = null
            try {
                oriented = applyExifOrientation(decoded, orientation)
                if (oriented !== decoded && !decoded.isRecycled) {
                    decoded.recycle()
                }

                val orientedDims = calculateTargetDimensions(oriented.width, oriented.height, maxEdge)
                scaled = if (oriented.width != orientedDims.width || oriented.height != orientedDims.height) {
                    Bitmap.createScaledBitmap(oriented, orientedDims.width, orientedDims.height, true)
                } else {
                    oriented
                }
                if (scaled !== oriented && !oriented.isRecycled) {
                    oriented.recycle()
                }
                return scaled
            } catch (t: Throwable) {
                if (scaled != null && !scaled.isRecycled) {
                    scaled.recycle()
                }
                if (oriented != null && oriented !== scaled && !oriented.isRecycled) {
                    oriented.recycle()
                }
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
                throw t
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun copyUriToTempFile(
        cacheDir: File,
        resolver: ContentResolver,
        sourceUri: Uri,
    ): File {
        cacheDir.mkdirs()
        val tempFile = File.createTempFile("img_import_", ".tmp", cacheDir)
        try {
            val opened = try {
                resolver.openInputStream(sourceUri)
            } catch (e: SecurityException) {
                throw IllegalStateException("Permission denied while opening the selected image.", e)
            } catch (e: FileNotFoundException) {
                throw IllegalStateException(
                    "Could not open the selected image (file not found or no longer accessible).",
                    e,
                )
            }
            val input = opened ?: throw IllegalStateException(
                "Could not open the selected image (stream unavailable).",
            )
            input.use { stream ->
                tempFile.outputStream().use { out ->
                    stream.copyTo(out)
                }
            }
            return tempFile
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    private fun readExifOrientation(file: File): Int = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun compressWithinBudget(bitmap: Bitmap, fineTextMode: Boolean): ByteArray {
        val maxBytes = maxPersistedBytesForMode(fineTextMode)
        val qualitySteps = if (fineTextMode) FINE_TEXT_JPEG_QUALITY_STEPS else STANDARD_JPEG_QUALITY_STEPS
        var bestBytes = ByteArray(0)
        for (quality in qualitySteps) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bestBytes = baos.toByteArray()
            if (bestBytes.size <= maxBytes) {
                return bestBytes
            }
        }
        return bestBytes
    }
}
