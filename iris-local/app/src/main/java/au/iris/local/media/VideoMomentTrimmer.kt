package au.iris.local.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

data class VideoMomentBookmark(
    val id: String,
    val timestampMs: Long,
    val label: String,
)

data class TrimRangeResult(
    val isValid: Boolean,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val message: String,
)

data class VideoTrimOutput(
    val outputUri: Uri,
    val displayPath: String,
    val durationMs: Long,
)

fun validateTrimRange(
    startMs: Long,
    endMs: Long,
    durationMs: Long,
): TrimRangeResult {
    if (durationMs <= 0L) {
        return TrimRangeResult(
            isValid = false,
            startMs = 0L,
            endMs = 0L,
            durationMs = 0L,
            message = "Video duration must be greater than 0 ms.",
        )
    }
    val clampedStart = startMs.coerceIn(0L, durationMs)
    val clampedEnd = endMs.coerceIn(0L, durationMs)
    if (clampedEnd <= clampedStart) {
        return TrimRangeResult(
            isValid = false,
            startMs = clampedStart,
            endMs = clampedEnd,
            durationMs = 0L,
            message = "End time must be after start time.",
        )
    }
    val trimmedDuration = clampedEnd - clampedStart
    return TrimRangeResult(
        isValid = true,
        startMs = clampedStart,
        endMs = clampedEnd,
        durationMs = trimmedDuration,
        message = "Ready to trim ${trimmedDuration / 1000.0}s (${clampedStart / 1000}s–${clampedEnd / 1000}s).",
    )
}

object VideoMomentTrimmer {
    private const val DEFAULT_BUFFER_SIZE = 1024 * 1024

    fun getVideoDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractVideoThumbnail(
        context: Context,
        uri: Uri,
        timeUs: Long,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(timeUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun trimVideoToIrisStudio(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        outputName: String = "iris_trim_${System.currentTimeMillis()}.mp4",
    ): Result<VideoTrimOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val totalDurationMs = getVideoDurationMs(context, sourceUri)
            val effectiveDuration = if (totalDurationMs > 0L) totalDurationMs else maxOf(endMs, startMs + 1000L)
            val range = validateTrimRange(startMs, endMs, effectiveDuration)
            require(range.isValid) { range.message }

            val safeFileName = outputName
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .let { if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4" }

            val tempOut = File(context.cacheDir, "trim_tmp_${System.currentTimeMillis()}.mp4")
            try {
                losslessTrimToTempFile(
                    context = context,
                    sourceUri = sourceUri,
                    tempFile = tempOut,
                    startUs = range.startMs * 1000L,
                    endUs = range.endMs * 1000L,
                )
                val savedUri = saveToMoviesIrisStudio(context, tempOut, safeFileName)
                VideoTrimOutput(
                    outputUri = savedUri,
                    displayPath = "Movies/Iris Studio/$safeFileName",
                    durationMs = range.durationMs,
                )
            } finally {
                runCatching { tempOut.delete() }
            }
        }
    }

    private fun losslessTrimToTempFile(
        context: Context,
        sourceUri: Uri,
        tempFile: File,
        startUs: Long,
        endUs: Long,
    ) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackCount = extractor.trackCount
            require(trackCount > 0) { "No media tracks found in selected video." }

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val indexMap = HashMap<Int, Int>(trackCount)
            var maxBufferSize = DEFAULT_BUFFER_SIZE

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstTrack = muxer.addTrack(format)
                    indexMap[i] = dstTrack
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val trackMax = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (trackMax > maxBufferSize) {
                            maxBufferSize = trackMax
                        }
                    }
                }
            }

            require(indexMap.isNotEmpty()) { "No supported video or audio tracks found." }

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, sourceUri)
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull()
                if (rotation != null) {
                    muxer.setOrientationHint(rotation)
                }
            } catch (_: Throwable) {
                // Keep default orientation if metadata is absent
            } finally {
                runCatching { retriever.release() }
            }

            muxer.start()
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0L) break
                if (sampleTimeUs > endUs) {
                    break
                }
                val trackIndex = extractor.sampleTrackIndex
                val dstIndex = indexMap[trackIndex]
                if (dstIndex != null && sampleTimeUs >= startUs) {
                    bufferInfo.presentationTimeUs = sampleTimeUs - startUs
                    @Suppress("DEPRECATION")
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstIndex, buffer, bufferInfo)
                }
                extractor.advance()
            }
            muxer.stop()
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun saveToMoviesIrisStudio(
        context: Context,
        tempFile: File,
        fileName: String,
    ): Uri {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Iris Studio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create destination video entry.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    tempFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open destination video stream.")
                val ready = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, ready, null, null)
                return uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "Iris Studio",
            )
            if (!moviesDir.exists()) {
                moviesDir.mkdirs()
            }
            val destFile = File(moviesDir, fileName)
            tempFile.copyTo(destFile, overwrite = false)
            return Uri.fromFile(destFile)
        }
    }
}
