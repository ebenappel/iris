package au.iris.local.memory

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

/** Pure helpers (JVM-testable). */
fun nightlyTempFileName(finalName: String): String = "$finalName.tmp"

fun isNightlyTempFile(name: String): Boolean = name.endsWith(".irisvault.tmp")

fun isNightlySnapshotFile(name: String): Boolean = name.endsWith(".irisvault")

fun newNightlyPassphrase(): String = "iris-${UUID.randomUUID()}"

/**
 * Decides where the nightly passphrase comes from.
 * Encrypted value wins; otherwise a legacy plain-text value is migrated; otherwise generate a new one.
 */
enum class PassphraseSource { ENCRYPTED, MIGRATE_LEGACY, GENERATE }

fun resolvePassphraseSource(encrypted: String?, legacyPlain: String?): PassphraseSource = when {
    !encrypted.isNullOrBlank() -> PassphraseSource.ENCRYPTED
    !legacyPlain.isNullOrBlank() -> PassphraseSource.MIGRATE_LEGACY
    else -> PassphraseSource.GENERATE
}

/**
 * Keeps the nightly vault passphrase in Keystore-backed encrypted prefs. A legacy plain-text
 * copy is moved across once and then removed.
 */
class NightlyPassphraseStore(context: Context) {
    private val appContext = context.applicationContext
    private val legacyPrefs: SharedPreferences =
        appContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)

    private fun openEncrypted(): SharedPreferences {
        fun create(): SharedPreferences {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                appContext,
                SECURE_PREFS,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
        return try {
            create()
        } catch (_: Exception) {
            // Keystore key invalidated (restore or reinstall): start fresh. Older nightly
            // snapshots cannot be opened after this; they are for this phone only.
            appContext.deleteSharedPreferences(SECURE_PREFS)
            create()
        }
    }

    fun getOrCreate(): String {
        val secure = openEncrypted()
        val encrypted = secure.getString(KEY_PASSPHRASE, null)
        val legacy = legacyPrefs.getString(KEY_PASSPHRASE, null)
        val passphrase = when (resolvePassphraseSource(encrypted, legacy)) {
            PassphraseSource.ENCRYPTED -> encrypted!!
            PassphraseSource.MIGRATE_LEGACY -> legacy!!
            PassphraseSource.GENERATE -> newNightlyPassphrase()
        }
        if (encrypted.isNullOrBlank()) {
            secure.edit().putString(KEY_PASSPHRASE, passphrase).apply()
        }
        if (legacy != null) {
            legacyPrefs.edit().remove(KEY_PASSPHRASE).apply()
        }
        return passphrase
    }

    companion object {
        private const val LEGACY_PREFS = "iris_nightly_backup"
        private const val SECURE_PREFS = "iris_nightly_backup_secure"
        private const val KEY_PASSPHRASE = "nightly_vault_passphrase"
    }
}
