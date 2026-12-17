package au.iris.local.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class VaultDecryptionException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Zero-dependency AES-256-GCM + PBKDF2WithHmacSHA256 encryption helper
 * for .irisvault full backups and .irisbackup single-chat exports.
 */
object VaultCrypto {
    private const val ENVELOPE_VERSION = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    private const val INCORRECT_PASSWORD_MSG = "Incorrect password or corrupted backup file"

    private val secureRandom = SecureRandom()
    private val versionRegex = Regex(""""version"\s*:\s*(\d+)""")
    private val saltRegex = Regex(""""salt"\s*:\s*"([^"]+)"""")
    private val ivRegex = Regex(""""iv"\s*:\s*"([^"]+)"""")
    private val ciphertextRegex = Regex(""""ciphertext"\s*:\s*"([^"]+)"""")

    fun encrypt(plaintext: String, password: String): String {
        require(password.isNotEmpty()) { "Password must not be empty." }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        val saltB64 = encoder.encodeToString(salt)
        val ivB64 = encoder.encodeToString(iv)
        val cipherB64 = encoder.encodeToString(ciphertext)

        return """{"version":$ENVELOPE_VERSION,"salt":"$saltB64","iv":"$ivB64","ciphertext":"$cipherB64"}"""
    }

    fun decrypt(envelopeJson: String, password: String): Result<String> {
        if (password.isEmpty()) {
            return Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG))
        }
        return try {
            val version = versionRegex.find(envelopeJson)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: return Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG))
            if (version != ENVELOPE_VERSION) {
                return Result.failure(
                    VaultDecryptionException("Unsupported backup version ($version).")
                )
            }

            val saltB64 = saltRegex.find(envelopeJson)?.groupValues?.getOrNull(1)
                ?: return Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG))
            val ivB64 = ivRegex.find(envelopeJson)?.groupValues?.getOrNull(1)
                ?: return Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG))
            val cipherB64 = ciphertextRegex.find(envelopeJson)?.groupValues?.getOrNull(1)
                ?: return Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG))

            val decoder = Base64.getDecoder()
            val salt = decoder.decode(saltB64)
            val iv = decoder.decode(ivB64)
            val ciphertext = decoder.decode(cipherB64)

            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintextBytes = cipher.doFinal(ciphertext)
            Result.success(String(plaintextBytes, Charsets.UTF_8))
        } catch (e: AEADBadTagException) {
            Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG, e))
        } catch (e: Exception) {
            Result.failure(VaultDecryptionException(INCORRECT_PASSWORD_MSG, e))
        }
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
