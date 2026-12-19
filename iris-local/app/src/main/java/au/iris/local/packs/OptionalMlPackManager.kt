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
    EMBEDDING_GEMMA_2_TEXT("embedding_gemma_2_text", "litertlm"),
    STUDIO_MIGAN_INPAINT("studio_migan_inpaint", "bin"),
    STUDIO_MOBILESR_UPSCALE("studio_mobilesr_upscale", "bin"),
    STUDIO_CARTOONGAN_STYLE("studio_cartoongan_style", "bin"),
}

/**
 * Whether a pack can be downloaded and used today. Every pack stays [COMING_LATER]
 * until a real, verified file, licence and SHA-256 exist and the app really uses it.
 */
enum class PackAvailability {
    COMING_LATER,
    AVAILABLE,
}

/** Stand-in hash for packs that have no verified file yet. It never matches a real download. */
const val PLACEHOLDER_SHA256_HEX = "0000000000000000000000000000000000000000000000000000000000000000"

private const val EMPTY_FILE_SHA256_HEX = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

/**
 * True when [hex] is not a real file hash: malformed, all zeros, or the SHA-256 of an empty file.
 */
fun isPlaceholderSha256(hex: String): Boolean {
    val normalised = hex.trim().lowercase()
    return normalised.length != 64 ||
        normalised.all { it == '0' } ||
        normalised == EMPTY_FILE_SHA256_HEX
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
    val availability: PackAvailability = PackAvailability.COMING_LATER,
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

/**
 * Every entry is [PackAvailability.COMING_LATER] with a placeholder hash. URLs, sizes and licences
 * here are NOT yet verified for the real downloads, so nothing is fetched until each pack is
 * verified, given a real SHA-256 and actually used by the app.
 */
object OptionalMlPackCatalog {
    val specs: List<OptionalMlPackSpec> = listOf(
        OptionalMlPackSpec(
            id = OptionalMlPackId.EMBEDDING_GEMMA_2_TEXT,
            displayName = "EmbeddingGemma 2 (Text)",
            description = "Coming later: optional offline semantic memory (256-dim output). Iris does not use this model yet.",
            approxDownloadMb = 165,
            downloadSizeLabel = "~165 MB",
            activeRamLabel = "RAM use not yet measured on this phone",
            licenceBadge = "Apache 2.0 (per model card)",
            formatNotes = "LiteRT-LM .litertlm · text-only 270M · 256-dim output",
            downloadUrl = "https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm/resolve/main/embeddinggemma-2-text-270m.litertlm",
            expectedSha256Hex = PLACEHOLDER_SHA256_HEX,
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_MIGAN_INPAINT,
            displayName = "MI-GAN Inpainting",
            description = "Coming later: optional neural object-removal inpainting for Iris Studio Magic Eraser.",
            approxDownloadMb = 38,
            downloadSizeLabel = "~30-45 MB (unverified)",
            activeRamLabel = "~150 MB RAM (unverified)",
            licenceBadge = "MIT",
            formatNotes = "On-device neural inpainting",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/migan_inpaint_int8.bin",
            expectedSha256Hex = PLACEHOLDER_SHA256_HEX,
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_MOBILESR_UPSCALE,
            displayName = "MobileSR / Real-ESRGAN",
            description = "Coming later: optional 256 px tiled super-resolution upscaling within 8 GB RAM.",
            approxDownloadMb = 20,
            downloadSizeLabel = "~15-25 MB (unverified)",
            activeRamLabel = "~300-500 MB tiled RAM (unverified)",
            licenceBadge = "BSD-3",
            formatNotes = "Tiled 256 px · 8 GB RAM safe",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/mobilesr_x2_fp16.bin",
            expectedSha256Hex = PLACEHOLDER_SHA256_HEX,
        ),
        OptionalMlPackSpec(
            id = OptionalMlPackId.STUDIO_CARTOONGAN_STYLE,
            displayName = "CartoonGAN / AnimeGANv2",
            description = "Coming later: optional artistic cartoon and anime style transfer filters for Iris Studio.",
            approxDownloadMb = 10,
            downloadSizeLabel = "~5-15 MB (unverified)",
            activeRamLabel = "~150-250 MB RAM (unverified)",
            licenceBadge = "Apache 2.0",
            formatNotes = "On-device style transfer",
            downloadUrl = "https://huggingface.co/ebenappel/iris-studio-packs/resolve/main/cartoongan_fp16.bin",
            expectedSha256Hex = PLACEHOLDER_SHA256_HEX,
        ),
    )

    fun specFor(id: OptionalMlPackId): OptionalMlPackSpec =
        specs.first { it.id == id }
}

/**
 * Manages optional downloadable ML packs under context.filesDir/packs/ml/<pack_id>.<ext>
 * with SHA-256 verification, 1-tap install/verify/remove, and safe offline fallback.
 * Packs that are still [PackAvailability.COMING_LATER] can never be installed.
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
        if (isPlaceholderSha256(expected)) return false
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
            val message = if (spec.availability == PackAvailability.AVAILABLE) {
                "Not installed (using 0 MB built-in fallback)"
            } else {
                "Coming later (using built-in mode)"
            }
            return OptionalMlPackStatus(
                spec = spec,
                installed = false,
                verified = false,
                sizeBytes = 0L,
                actualSha256Hex = null,
                statusMessage = message,
            )
        }
        val size = file.length()
        val actualSha = runCatching { computeFileSha256Hex(file) }.getOrNull()
        val expected = prefs.getString(keyExpectedSha(spec.id), null) ?: spec.expectedSha256Hex
        val verified = !isPlaceholderSha256(expected) &&
            actualSha != null &&
            actualSha.equals(expected, ignoreCase = true) &&
            size > 0L
        val msg = if (verified) {
            "Installed & SHA-256 verified (${formatMb(size)})"
        } else {
            "Verification failed - using built-in fallback"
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
            if (spec.availability != PackAvailability.AVAILABLE || isPlaceholderSha256(spec.expectedSha256Hex)) {
                throw IllegalStateException(
                    "${spec.displayName} isn't available yet. Iris keeps using the built-in version.",
                )
            }
            if (!spec.downloadUrl.startsWith("https://", ignoreCase = true)) {
                throw SecurityException("${spec.displayName} must be downloaded over HTTPS. Built-in fallback remains active.")
            }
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
                if (!conn.url.protocol.equals("https", ignoreCase = true)) {
                    throw SecurityException("Download for ${spec.displayName} was redirected away from HTTPS. Built-in fallback remains active.")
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
                    throw SecurityException("SHA-256 mismatch for ${spec.displayName}. Built-in fallback remains active.")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                prefs.edit().putString(keyExpectedSha(id), actualHex).apply()
            } catch (error: Throwable) {
                tempFile.delete()
                throw error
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
