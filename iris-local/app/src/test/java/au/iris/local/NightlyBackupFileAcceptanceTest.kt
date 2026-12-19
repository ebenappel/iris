package au.iris.local

import au.iris.local.memory.isNightlySnapshotFile
import au.iris.local.memory.isNightlyTempFile
import au.iris.local.memory.newNightlyPassphrase
import au.iris.local.memory.nightlyTempFileName
import au.iris.local.security.VaultCrypto
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Acceptance test for the nightly backup file on disk.
 * It follows the same file names and temp-then-rename steps as NightlyBackupScheduler.runBackupNow,
 * then restores using ONLY the file text and the passphrase string (no Keystore, no app state).
 * It does not run the Android scheduler itself; that needs a device or Robolectric.
 */
class NightlyBackupFileAcceptanceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val vaultJson =
        "{\"version\":1,\"settings\":{\"geminiApiKey\":null,\"bridgeToken\":\"\"}," +
            "\"chats\":[{\"id\":\"c1\",\"title\":\"Hello\"}]}"

    private fun writeLikeScheduler(dir: File, passphrase: String, dateTag: String): File {
        val finalFile = File(dir, "iris-nightly-$dateTag.irisvault")
        val tempFile = File(dir, nightlyTempFileName(finalFile.name))
        tempFile.writeText(VaultCrypto.encrypt(vaultJson, passphrase), Charsets.UTF_8)
        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }
        return finalFile
    }

    @Test
    fun nightlyFileRestoresWithOnlyFileAndPassphrase() {
        val dir = folder.newFolder("nightly_vaults")
        val passphrase = newNightlyPassphrase()
        val written = writeLikeScheduler(dir, passphrase, "20261219")

        val found = dir.listFiles().orEmpty().filter { it.isFile && isNightlySnapshotFile(it.name) }
        assertEquals(listOf(written.name), found.map { it.name })
        assertTrue(dir.listFiles().orEmpty().none { isNightlyTempFile(it.name) })

        // Restore side: only the file text and the passphrase string are used.
        val fileText = found.single().readText(Charsets.UTF_8)
        val restored = VaultCrypto.decrypt(fileText, passphrase)
        assertTrue(restored.isSuccess)
        assertEquals(vaultJson, restored.getOrNull())
    }

    @Test
    fun nightlyFileHoldsNoSecretsOrReadablePlainText() {
        val dir = folder.newFolder("nightly_vaults")
        val written = writeLikeScheduler(dir, newNightlyPassphrase(), "20261219")
        val text = written.readText(Charsets.UTF_8)
        assertFalse(text.contains("Hello"))
        assertFalse(text.contains("geminiApiKey"))
    }

    @Test
    fun wrongPassphraseAndDamagedFileAreRejected() {
        val dir = folder.newFolder("nightly_vaults")
        val passphrase = newNightlyPassphrase()
        val text = writeLikeScheduler(dir, passphrase, "20261219").readText(Charsets.UTF_8)

        assertTrue(VaultCrypto.decrypt(text, newNightlyPassphrase()).isFailure)
        assertTrue(VaultCrypto.decrypt(text.dropLast(text.length / 2), passphrase).isFailure)
        assertTrue(VaultCrypto.decrypt("", passphrase).isFailure)
    }

    @Test
    fun halfWrittenTempFileIsNeverTreatedAsASnapshot() {
        val dir = folder.newFolder("nightly_vaults")
        val passphrase = newNightlyPassphrase()
        val good = writeLikeScheduler(dir, passphrase, "20261218")
        val stray = File(dir, nightlyTempFileName("iris-nightly-20261219.irisvault"))
        stray.writeText("{half written", Charsets.UTF_8)

        val snapshots = dir.listFiles().orEmpty().filter { it.isFile && isNightlySnapshotFile(it.name) }
        assertEquals(listOf(good.name), snapshots.map { it.name })
        assertTrue(isNightlyTempFile(stray.name))
    }

    @Test
    fun sameDayRerunReplacesTheFileAndStillRestores() {
        val dir = folder.newFolder("nightly_vaults")
        val passphrase = newNightlyPassphrase()
        writeLikeScheduler(dir, passphrase, "20261219")
        val second = writeLikeScheduler(dir, passphrase, "20261219")

        assertEquals(1, dir.listFiles().orEmpty().count { isNightlySnapshotFile(it.name) })
        val restored = VaultCrypto.decrypt(second.readText(Charsets.UTF_8), passphrase)
        assertEquals(vaultJson, restored.getOrNull())
    }
}
