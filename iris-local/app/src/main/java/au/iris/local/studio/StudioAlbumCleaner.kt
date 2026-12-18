package au.iris.local.studio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

fun computeHammingDistance(hashA: Long, hashB: Long): Int =
    java.lang.Long.bitCount(hashA xor hashB)

fun isNearDuplicate(hashA: Long, hashB: Long, maxDistance: Int = 8): Boolean =
    computeHammingDistance(hashA, hashB) <= maxDistance

fun isBlurryScore(sharpnessVariance: Double, threshold: Double = 120.0): Boolean =
    sharpnessVariance < threshold

data class AlbumCleanCandidate(
    val uriString: String,
    val displayLabel: String,
    val reason: String,
    val isBlurry: Boolean,
    val isNearDuplicate: Boolean,
    val archived: Boolean = false,
)

object StudioAlbumCleaner {
    private const val ARCHIVE_LOG_FILE = "iris_studio_archive.json"

    fun scanPickedPhotos(context: Context, uris: List<Uri>): List<AlbumCleanCandidate> {
        if (uris.isEmpty()) return emptyList()
        val seenHashes = mutableListOf<Pair<Long, String>>()
        val candidates = mutableListOf<AlbumCleanCandidate>()

        uris.forEachIndexed { idx, uri ->
            val bitmap = runCatching { StudioImageProcessor.loadPhotoSafely(context, uri) }.getOrNull()
                ?: return@forEachIndexed
            try {
                val hash = computeDHash64(bitmap)
                val sharpness = computeSharpnessVariance(bitmap)
                val blurry = isBlurryScore(sharpness)
                val duplicateOf = seenHashes.firstOrNull { (prevHash, _) ->
                    isNearDuplicate(prevHash, hash)
                }?.second

                if (blurry || duplicateOf != null) {
                    val reasons = buildList {
                        if (duplicateOf != null) add("looks like a near-duplicate of $duplicateOf")
                        if (blurry) add("appears blurry (sharpness ${sharpness.toInt()})")
                    }
                    candidates.add(
                        AlbumCleanCandidate(
                            uriString = uri.toString(),
                            displayLabel = "Photo ${idx + 1}",
                            reason = reasons.joinToString(" and ").replaceFirstChar { it.uppercaseChar() } + ".",
                            isBlurry = blurry,
                            isNearDuplicate = duplicateOf != null,
                        ),
                    )
                } else {
                    seenHashes.add(hash to "Photo ${idx + 1}")
                }
            } finally {
                bitmap.recycle()
            }
        }
        return candidates
    }

    /**
     * Soft-archives a flagged item into [ARCHIVE_LOG_FILE] without deleting the original photo.
     */
    fun logMoveToIrisArchive(context: Context, candidate: AlbumCleanCandidate): Boolean {
        return runCatching {
            val file = File(context.applicationContext.filesDir, ARCHIVE_LOG_FILE)
            val arr = if (file.exists()) {
                runCatching { JSONArray(file.readText()) }.getOrElse { JSONArray() }
            } else {
                JSONArray()
            }
            val entry = JSONObject().apply {
                put("uri", candidate.uriString)
                put("label", candidate.displayLabel)
                put("reason", candidate.reason)
                put("archivedAtMillis", System.currentTimeMillis())
                put("action", "soft_archive_only")
            }
            arr.put(entry)
            file.writeText(arr.toString(2))
            true
        }.getOrDefault(false)
    }

    /**
     * 64-bit difference hash (dHash) over a 9x8 greyscale thumbnail.
     */
    private fun computeDHash64(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        return try {
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val leftLuma = pixelLuma(small.getPixel(x, y))
                    val rightLuma = pixelLuma(small.getPixel(x + 1, y))
                    if (leftLuma > rightLuma) {
                        hash = hash or (1L shl bit)
                    }
                    bit++
                }
            }
            hash
        } finally {
            if (small !== bitmap) small.recycle()
        }
    }

    /**
     * Estimates sharpness via average squared edge gradient on a 96px thumbnail.
     */
    private fun computeSharpnessVariance(bitmap: Bitmap): Double {
        val small = Bitmap.createScaledBitmap(bitmap, 96, 96, true)
        return try {
            val w = small.width
            val h = small.height
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            var sum = 0.0
            var count = 0
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val c = pixelLuma(pixels[row + x])
                    val lap = abs(
                        4 * c -
                            pixelLuma(pixels[row + x - 1]) -
                            pixelLuma(pixels[row + x + 1]) -
                            pixelLuma(pixels[(y - 1) * w + x]) -
                            pixelLuma(pixels[(y + 1) * w + x]),
                    )
                    sum += (lap * lap).toDouble()
                    count++
                }
            }
            if (count > 0) sum / count else 0.0
        } finally {
            if (small !== bitmap) small.recycle()
        }
    }

    private fun pixelLuma(px: Int): Int {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return (77 * r + 150 * g + 29 * b) shr 8
    }
}
