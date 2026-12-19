package au.iris.local

import au.iris.local.memory.PassphraseSource
import au.iris.local.memory.isNightlySnapshotFile
import au.iris.local.memory.isNightlyTempFile
import au.iris.local.memory.newNightlyPassphrase
import au.iris.local.memory.nightlyTempFileName
import au.iris.local.memory.resolvePassphraseSource
import au.iris.local.security.BackupManager
import au.iris.local.security.VaultCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NightlyBackupHonestyTest {

    private fun jsonValue(value: String?): String = if (value == null) "null" else "\"$value\""

    private fun fakeVaultJson(apiKey: String?, bridgeToken: String?): String =
        "{\"version\":1,\"settings\":{\"geminiApiKey\":${jsonValue(apiKey)},\"bridgeToken\":${jsonValue(bridgeToken)}},\"chats\":[{\"id\":\"c1\",\"title\":\"Hello\"}]}"

    @Test
    fun vaultRoundTripsWithTheRightPassphrase() {
        val passphrase = newNightlyPassphrase()
        val plain = fakeVaultJson(null, null)
        val envelope = VaultCrypto.encrypt(plain, passphrase)
        val restored = VaultCrypto.decrypt(envelope, passphrase)
        assertTrue(restored.isSuccess)
        assertEquals(plain, restored.getOrNull())
    }

    @Test
    fun vaultDoesNotOpenWithAWrongPassphrase() {
        val envelope = VaultCrypto.encrypt(fakeVaultJson(null, null), "iris-correct")
        assertTrue(VaultCrypto.decrypt(envelope, "iris-wrong").isFailure)
        assertTrue(VaultCrypto.decrypt(envelope, "").isFailure)
    }

    @Test
    fun secretsAreLeftOutWhenNotIncluded() {
        assertNull(BackupManager.secretForVault("AIza-test-key", includeSecrets = false))
        assertEquals("AIza-test-key", BackupManager.secretForVault("AIza-test-key", includeSecrets = true))

        val withoutSecrets = fakeVaultJson(
            BackupManager.secretForVault("AIza-test-key", false),
            BackupManager.secretForVault("bridge-test-token", false),
        )
        assertFalse(withoutSecrets.contains("AIza-test-key"))
        assertFalse(withoutSecrets.contains("bridge-test-token"))

        val envelope = VaultCrypto.encrypt(withoutSecrets, "iris-pass")
        assertFalse(envelope.contains("AIza-test-key"))
        val restored = VaultCrypto.decrypt(envelope, "iris-pass").getOrNull().orEmpty()
        assertFalse(restored.contains("AIza-test-key"))
        assertTrue(restored.contains("\"id\":\"c1\""))
    }

    @Test
    fun passphraseSourceOrderIsEncryptedThenLegacyThenGenerate() {
        assertEquals(PassphraseSource.ENCRYPTED, resolvePassphraseSource("enc", "legacy"))
        assertEquals(PassphraseSource.ENCRYPTED, resolvePassphraseSource("enc", null))
        assertEquals(PassphraseSource.MIGRATE_LEGACY, resolvePassphraseSource(null, "legacy"))
        assertEquals(PassphraseSource.MIGRATE_LEGACY, resolvePassphraseSource("  ", "legacy"))
        assertEquals(PassphraseSource.GENERATE, resolvePassphraseSource(null, null))
        assertEquals(PassphraseSource.GENERATE, resolvePassphraseSource("", " "))
    }

    @Test
    fun generatedPassphrasesAreUniqueAndPrefixed() {
        val a = newNightlyPassphrase()
        val b = newNightlyPassphrase()
        assertTrue(a.startsWith("iris-"))
        assertNotEquals(a, b)
    }

    @Test
    fun tempFilesNeverCountAsSnapshots() {
        val finalName = "iris-nightly-20261219.irisvault"
        val tempName = nightlyTempFileName(finalName)
        assertEquals("iris-nightly-20261219.irisvault.tmp", tempName)
        assertTrue(isNightlyTempFile(tempName))
        assertFalse(isNightlySnapshotFile(tempName))
        assertTrue(isNightlySnapshotFile(finalName))
        assertFalse(isNightlyTempFile(finalName))
    }
}
