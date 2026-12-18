package au.iris.local.packs

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class OptionalMlPackId(
    val id: String,
    val fileExtension: String,
) {
    EMBEDDING_GEMMA_2_TEXT("embedding_gemma_2_text", "bin"),
    STUDIO_MIGAN_INPAINT("studio_migan_inpaint", "bin"),
    STUDIO_MOBILESR_UPSCALE("studio_mobilesr_upscale", "bin"),
    STUDIO_CARTOONGAN_STYLE("studio_cartoongan_style", "bin"),
}

data class OptionalMlPackSpec(
    val id: OptionalMlPackId,
    val displayName: String,
    val description: String,
    val approxDownloadMb: Int,
    val downloadSizeLabel: String,
    val activeRamLabel: String,
    val licenceBadge: String,
    val formatNotes: String,
    val downloadUrl: String,
    val expectedSha256Hex: String,
)

data class OptionalMlPackStatus(
    val spec: OptionalMlPackSpec,
    val installed: Boolean,
    val verified: Boolean,
    val sizeBytes: Long,
    val actualSha256Hex: String?,
    val statusMessage: String,
)

/**
 * Pure-Kotlin SHA-256 hex digest helper (reusable in JVM unit tests).
 */
fun computePackSha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}

/**
 * Pure-Kotlin SHA-256 verification helper (reusable in JVM unit tests).
 * Returns true only when [expectedHex] is non-blank and matches the SHA-256 of [bytes].
 */
fun verifyPackSha256(bytes: ByteArray, expectedHex: String): Boolean {
    val normalisedExpected = expectedHex.trim().lowercase()
    if (normalisedExpected.length != 64) return false
    return computePackSha256Hex(bytes) == normalisedExpected
}

/**
 * Pure-Kotlin total pack storage helper in megabytes (MiB).
 */
fun computeTotalInstalledPackMb(installedSizesBytes: Collection<Long>): Double {
    val totalBytes = installedSizesBytes.filter { it > 0L }.sum()
    return totalBytes.toDouble() / (1024.0 * 1024.0)
}

object OptionalMlPackCatalog {
    val specs: List<OptionalMlPackSpec> = listOf(
        OptionalMlPackSpec(
            id = OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT,
            displayName = "EmbeddingGemma 2 (Text)",
            description = "Optional 256-dim MRL semantic memory embedder for deeper recall across chats, notes, and documents.",
            approxDownloadMb = 378,
            downloadSizeLabel = "~378 MB",
            activeRamLabel = "~191–280 MB active RAM",
            licenceBadge = "Apache 2.0",
            formatNotes = "BF16/FP32 quantised · 256-dim MRL",
            downloadUrl = "https://huggingface.co/litert-community/EmbeddingGemma-300M/resolve/main/embeddinggemma-300M_seq1024_mixed-precision.tflite",
            expectedSha256Hex = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_MIGAN_INPAINT,
            displayName = "MI-GAN Inpainting",
            description = "Optional neural object-removal inpainting for Iris Studio Magic Eraser.",
            approxDownloadMb = 38,
            downloadSizeLabel = "~30–45 MB",
            activeRamLabel = "~150 MB RAM",
            licenceBadge = "MIT",
            formatNotes = "On-device neural inpainting",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/migan_inpaint_int8.bin",
            expectedSha256Hex = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_MOBILESR_UPSCALE,
            displayName = "MobileSR / Real-ESRGAN",
            description = "Optional 256 px tiled super-resolution upscaling for sharp photo restoration within 8 GB RAM.",
            approxDownloadMb = 20,
            downloadSizeLabel = "~15–25 MB",
            activeRamLabel = "~300–500 MB tiled RAM",
            licenceBadge = "BSD-3",
            formatNotes = "Tiled 256 px · 8 GB RAM safe",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/mobilesr_x2_fp16.bin",
            expectedSha256Hex = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_CARTOONGAN_STYLE,
            displayName = "CartoonGAN / AnimeGANv2",
            description = "Optional artistic cartoon and anime style transfer filters for Iris Studio.",
            approxDownloadMb = 10,
            downloadSizeLabel = "~5–15 MB",
            activeRamLabel = "~150–250 MB RAM",
            licenceBadge = "Apache 2.0",
            formatNotes = "On-device style transfer",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/cartoongan_fp16.bin",
            expectedSha256Hex = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
    )

    fun specFor(id: OptionalMlPackId): OptionalMlPackSpec =
        specs.first { it.id == id }
}

/**
 * Manages optional downloadable ML packs under context.filesDir/packs/ml/<pack_id>.bin
 * with SHA-256 verification, 1-tap install/verify/remove, and safe offline fallback.
 */
class OptionalMlPackManager(context: Context) {
    private val appContext = context.applicationContext
    private val packsDir = File(appContext.filesDir, "packs/ml")
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun packFileFor(id: OptionalMlPackId): File =
        File(packsDir, "${id.id}.${id.fileExtension}")

    fun isPackInstalledAndVerified(id: OptionalMlPackId): Boolean {
        val file = packFileFor(id)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return false
        val expected = prefs.getString(keyExpectedSha(id), null)
            ?: OptionalMlPackCatalog.specFor(id).expectedSha256Hex
        val actual = runCatching { computeFileSha256Hex(file) }.getOrNull() ?: return false
        return actual.equals(expected, ignoreCase = true)
    }

    fun listPackStatuses(): List<OptionalMlPackStatus> {
        return OptionalMlPackCatalog.specs.map { spec ->
            inspectPack(spec)
        }
    }

    fun inspectPack(spec: OptionalMlPackSpec): OptionalMlPackStatus {
        val file = packFileFor(spec.id)
        if (!file.exists() || !file.isFile) {
            return OptionalMlPackStatus(
                spec = spec,
                installed = false,
                verified = false,
                sizeBytes = 0L,
                actualSha256Hex = null,
                statusMessage = "Not installed (using 0 MB built-in fallback)",
            )
        }
        val size = file.length()
        val actualSha = runCatching { computeFileSha256Hex(file) }.getOrNull()
        val expected = prefs.getString(keyExpectedSha(spec.id), null) ?: spec.expectedSha256Hex
        val verified = actualSha != null && actualSha.equals(expected, ignoreCase = true) && size > 0L
        val msg = if (verified) {
            "Installed & SHA-256 verified (${formatMb(size)})"
        } else {
            "Verification failed — using built-in fallback"
        }
        return OptionalMlPackStatus(
            spec = spec,
            installed = true,
            verified = verified,
            sizeBytes = size,
            actualSha256Hex = actualSha,
            statusMessage = msg,
        )
    }

    fun totalInstalledPackMb(): Double {
        val sizes = OptionalMlPackCatalog.specs.map { spec ->
            val file = packFileFor(spec.id)
            if (file.exists() && file.isFile) file.length() else 0L
        }
        return computeTotalInstalledPackMb(sizes)
    }

    suspend fun installPack(id: OptionalMlPackId): Result<OptionalMlPackStatus> = withContext(Dispatchers.IO) {
        val spec = OptionalMlPackCatalog.specFor(id)
        runCatching {
            packsDir.mkdirs()
            val targetFile = packFileFor(id)
            val tempFile = File(packsDir, "${id.id}.part")

            val conn = (URL(spec.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Download returned HTTP $code for ${spec.displayName}. Built-in fallback remains active.")
                }
                val digest = MessageDigest.getInstance("SHA-256")
                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                        }
                    }
                }
                val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHex.equals(spec.expectedSha256Hex, ignoreCase = true)) {
                    tempFile.delete()
                    throw SecurityException("SHA-256 mismatch for ${spec.displayName}. Built-in fallback remains active.")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                prefs.edit().putString(keyExpectedSha(id), actualHex).apply()
            } finally {
                conn.disconnect()
            }
            inspectPack(spec)
        }
    }

    fun verifyPack(id: OptionalMlPackId): OptionalMlPackStatus {
        return inspectPack(OptionalMlPackCatalog.specFor(id))
    }

    fun removePack(id: OptionalMlPackId): OptionalMlPackStatus {
        val file = packFileFor(id)
        if (file.exists()) {
            file.delete()
        }
        prefs.edit().remove(keyExpectedSha(id)).apply()
        return inspectPack(OptionalMlPackCatalog.specFor(id))
    }

    private fun computeFileSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun keyExpectedSha(id: OptionalMlPackId): String = "expected_sha_${id.id}"

    private fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(java.util.Locale.ENGLISH, "%.1f MB", mb)
    }

    companion object {
        private const val PREFS_NAME = "iris_optional_ml_packs"
    }
}
