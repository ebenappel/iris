package au.iris.local.memory

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import au.iris.local.security.BackupManager
import au.iris.local.security.MemoryStore
import au.iris.local.security.SecurePrefs
import au.iris.local.ui.ChatHistoryStore
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.UUID

/**
 * BroadcastReceiver triggered by AlarmManager for daily non-destructive encrypted .irisvault snapshots.
 */
class NightlyBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        Thread {
            try {
                NightlyBackupScheduler.runBackupNow(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}

/**
 * Schedules and executes automatic nightly encrypted .irisvault snapshots
 * into context.filesDir/nightly_vaults/, keeping the last 7 daily snapshots.
 */
object NightlyBackupScheduler {
    private const val PREFS_NAME = "iris_nightly_backup"
    private const val KEY_ENABLED = "nightly_backup_enabled"
    private const val KEY_LAST_BACKUP_MS = "last_nightly_backup_ms"
    private const val KEY_VAULT_PASSPHRASE = "nightly_vault_passphrase"
    private const val DIR_NIGHTLY_VAULTS = "nightly_vaults"
    private const val MAX_SNAPSHOTS_TO_KEEP = 7
    private const val REQUEST_CODE = 9041

    fun isEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_ENABLED, false)
    }

    fun getLastBackupMs(context: Context): Long {
        return prefs(context).getLong(KEY_LAST_BACKUP_MS, 0L)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            scheduleDaily(context)
        } else {
            cancelDaily(context)
        }
    }

    fun scheduleDaily(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(appContext)
        val nextRun = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            nextRun.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi,
        )
    }

    fun cancelDaily(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent(appContext))
    }

    fun runBackupNow(context: Context): Result<File> = runCatching {
        val appContext = context.applicationContext
        val dir = File(appContext.filesDir, DIR_NIGHTLY_VAULTS).apply { mkdirs() }
        val passphrase = getOrCreatePassphrase(appContext)

        val securePrefs = SecurePrefs(appContext)
        val chatStore = ChatHistoryStore(appContext)
        val memoryStore = MemoryStore(appContext)
        val backupManager = BackupManager(appContext, securePrefs, chatStore, memoryStore)

        val encryptedVault = backupManager.createEncryptedVault(passphrase)
        val dateTag = LocalDate.now(ZoneId.systemDefault()).format(DateTimeFormatter.BASIC_ISO_DATE)
        val outFile = File(dir, "iris-nightly-$dateTag.irisvault")
        outFile.writeText(encryptedVault, Charsets.UTF_8)

        pruneOldSnapshots(dir, MAX_SNAPSHOTS_TO_KEEP)
        prefs(appContext).edit().putLong(KEY_LAST_BACKUP_MS, System.currentTimeMillis()).apply()
        outFile
    }

    fun listSnapshots(context: Context): List<File> {
        val dir = File(context.applicationContext.filesDir, DIR_NIGHTLY_VAULTS)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".irisvault") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    private fun pruneOldSnapshots(dir: File, keepCount: Int) {
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".irisvault") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > keepCount) {
            for (oldFile in files.drop(keepCount)) {
                oldFile.delete()
            }
        }
    }

    private fun getOrCreatePassphrase(context: Context): String {
        val p = prefs(context)
        val existing = p.getString(KEY_VAULT_PASSPHRASE, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = "iris-${UUID.randomUUID()}"
        p.edit().putString(KEY_VAULT_PASSPHRASE, generated).apply()
        return generated
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, NightlyBackupReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
