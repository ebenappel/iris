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
            expectedSha256 = "794339191f0e1dc8353b7f84fb205af5e62870ed5647a315eddbf7a9a9c90f06",
            expectedSizeBytes = 2_600_000_000L,
            licence = "Apache-2.0",
            description = "On-device Gemma 4 E2B instruction-tuned bundle (~2.6 GB) sized for 8 GB RAM devices.",
        )
    }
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

    fun verifyHex(actual: String, expected: String): Boolean {
        val normActual = actual.trim().lowercase(Locale.US)
        val normExpected = expected.trim().lowercase(Locale.US)
        return normActual.length == 64 && normActual == normExpected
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
