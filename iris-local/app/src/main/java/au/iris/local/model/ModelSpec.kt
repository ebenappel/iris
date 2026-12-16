package au.iris.local.model

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

data class ModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val downloadUrl: String,
    val expectedSha256: String,
    val expectedSizeBytes: Long,
    val licence: String,
    val description: String,
) {
    companion object {
        val GEMMA_4_E2B_IT = ModelSpec(
            id = "gemma-4-e2b-it",
            displayName = "Gemma 4 E2B (QAT 4-bit)",
            fileName = "gemma-4-E2B-it.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            expectedSha256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415",
            expectedSizeBytes = 2_481_831_936L,
            licence = "Apache-2.0",
            description = "On-device Gemma 4 E2B instruction-tuned bundle (~2.5 GB) sized for 8 GB RAM devices.",
        )
    }
}

enum class ChecksumOutcome {
    MATCHES_PINNED,
    REQUIRES_USER_CONFIRMATION,
    REJECTED_CORRUPT_OR_INCOMPLETE,
}

object Sha256Verifier {
    fun computeSha256(file: File, onBytesRead: (Long) -> Unit = {}): String {
        FileInputStream(file).use { input ->
            return computeSha256(input, onBytesRead)
        }
    }

    fun computeSha256(input: InputStream, onBytesRead: (Long) -> Unit = {}): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var totalRead = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            totalRead += read
            onBytesRead(totalRead)
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(Locale.US, byte.toInt() and 0xff)
        }
    }

    fun isValidHex(value: String): Boolean {
        val norm = value.trim().lowercase(Locale.US)
        return norm.length == 64 && norm.all { it in '0'..'9' || it in 'a'..'f' }
    }

    fun verifyHex(actual: String, expected: String): Boolean {
        val normActual = actual.trim().lowercase(Locale.US)
        val normExpected = expected.trim().lowercase(Locale.US)
        return isValidHex(normActual) && normActual == normExpected
    }

    fun parseEtagSha256(etagHeader: String?): String? {
        if (etagHeader.isNullOrBlank()) return null
        var cleaned = etagHeader.trim()
        if (cleaned.startsWith("W/", ignoreCase = true)) {
            cleaned = cleaned.substring(2).trim()
        }
        cleaned = cleaned.trim().trim('"').trim().lowercase(Locale.US)
        return cleaned.takeIf { isValidHex(it) }
    }

    fun evaluateDownloadChecksum(
        actualSha256: String,
        pinnedSha256: String,
        fileSizeBytes: Long,
        expectedRemoteSizeBytes: Long? = null,
        upstreamSha256: String? = null,
        minValidSizeBytes: Long = 1_000_000L,
    ): ChecksumOutcome {
        if (!isValidHex(actualSha256)) return ChecksumOutcome.REJECTED_CORRUPT_OR_INCOMPLETE
        if (fileSizeBytes < minValidSizeBytes) return ChecksumOutcome.REJECTED_CORRUPT_OR_INCOMPLETE
        if (expectedRemoteSizeBytes != null && expectedRemoteSizeBytes > 0L && fileSizeBytes != expectedRemoteSizeBytes) {
            return ChecksumOutcome.REJECTED_CORRUPT_OR_INCOMPLETE
        }
        if (verifyHex(actualSha256, pinnedSha256)) return ChecksumOutcome.MATCHES_PINNED
        val validUpstream = upstreamSha256?.takeIf { isValidHex(it) }
        if (validUpstream != null && !verifyHex(actualSha256, validUpstream)) {
            return ChecksumOutcome.REJECTED_CORRUPT_OR_INCOMPLETE
        }
        return ChecksumOutcome.REQUIRES_USER_CONFIRMATION
    }

    fun formatMegabytes(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun formatGigabytes(bytes: Long): String {
        val gb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
