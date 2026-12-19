package au.iris.local.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class QuickNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ToolExecutionResult(
    val success: Boolean,
    val message: String,
)

/**
 * Persists offline quick notes into [Context.getFilesDir]/iris_quick_notes.json.
 */
class QuickNoteStore(context: Context) {
    private val notesFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<QuickNote> = synchronized(ioLock) {
        readAllLocked().sortedByDescending { it.createdAt }
    }

    fun add(rawText: String): QuickNote? = synchronized(ioLock) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return null
        val note = QuickNote(
            id = UUID.randomUUID().toString(),
            text = cleaned,
            createdAt = System.currentTimeMillis(),
        )
        val current = readAllLocked().toMutableList()
        current.add(0, note)
        writeAllLocked(current)
        return note
    }

    fun delete(id: String) = synchronized(ioLock) {
        val updated = readAllLocked().filterNot { it.id == id }
        writeAllLocked(updated)
    }

    fun importNotes(items: List<QuickNote>): Int = synchronized(ioLock) {
        if (items.isEmpty()) return 0
        val existing = readAllLocked()
        val existingIds = existing.mapTo(HashSet()) { it.id }
        val toAdd = items.filter { it.id.isNotBlank() && it.text.isNotBlank() && it.id !in existingIds }
        if (toAdd.isEmpty()) return 0
        writeAllLocked(existing + toAdd)
        return toAdd.size
    }

    private fun readAllLocked(): List<QuickNote> {
        if (!notesFile.exists()) return emptyList()
        val raw = runCatching { notesFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeNotes(raw)
    }

    private fun writeAllLocked(notes: List<QuickNote>) {
        val encoded = encodeNotes(notes)
        notesFile.parentFile?.mkdirs()
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(notesFile)) {
            notesFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val FILE_NAME = "iris_quick_notes.json"

        fun encodeNotes(notes: List<QuickNote>): String {
            val array = JSONArray()
            for (note in notes) {
                array.put(
                    JSONObject().apply {
                        put("id", note.id)
                        put("text", note.text)
                        put("createdAt", note.createdAt)
                    }
                )
            }
            return array.toString(2)
        }

        fun decodeNotes(rawJson: String): List<QuickNote> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val text = obj.optString("text").trim()
                        if (id.isEmpty() || text.isEmpty()) continue
                        add(
                            QuickNote(
                                id = id,
                                text = text,
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Executes confirmation-gated [LocalToolAction]s using Android intents or on-device storage.
 */
class LocalToolExecutor(
    private val context: Context,
    private val quickNoteStore: QuickNoteStore = QuickNoteStore(context),
    private val localReminderStore: LocalReminderStore = LocalReminderStore(context),
    private val deviceControlExecutor: DeviceControlExecutor = DeviceControlExecutor(context),
) {
    fun execute(action: LocalToolAction): ToolExecutionResult {
        return when (action) {
            is LocalToolAction.SetAlarm -> executeSetAlarm(action)
            is LocalToolAction.SetTimer -> executeSetTimer(action)
            is LocalToolAction.CreateCalendarEvent -> executeCreateCalendarEvent(action)
            is LocalToolAction.SaveQuickNote -> executeSaveQuickNote(action)
            is LocalToolAction.SetReminder -> executeSetReminder(action)
            is LocalToolAction.OpenApp -> executeOpenApp(action)
            is LocalToolAction.SetTorch -> deviceControlExecutor.setTorch(action.enabled)
            is LocalToolAction.SetDoNotDisturb -> deviceControlExecutor.setDoNotDisturb(action.enabled)
            is LocalToolAction.SetMediaVolume -> deviceControlExecutor.setMediaVolume(action.levelPercent)
            is LocalToolAction.SetScreenBrightness -> deviceControlExecutor.setScreenBrightness(action.levelPercent)
            is LocalToolAction.DialPhone -> deviceControlExecutor.openDialer(action.phoneNumber, action.displayLabel)
            is LocalToolAction.NavigateMaps -> deviceControlExecutor.navigateMaps(action.destination)
            LocalToolAction.ShowActivityLog -> ToolExecutionResult(
                success = true,
                message = "Opened Activity Log.",
            )
        }
    }

    private fun executeSetAlarm(action: LocalToolAction.SetAlarm): ToolExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, action.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
            if (action.label.isNotBlank()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                success = true,
                message = "Opened Clock to confirm: ${action.summaryLabel()}.",
            )
        } catch (_: ActivityNotFoundException) {
            ToolExecutionResult(
                success = false,
                message = "No Clock app was found to set that alarm.",
            )
        }
    }

    private fun executeSetTimer(action: LocalToolAction.SetTimer): ToolExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, action.durationSeconds)
            if (action.label.isNotBlank()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                success = true,
                message = "Opened Clock to start: ${action.summaryLabel()}.",
            )
        } catch (_: ActivityNotFoundException) {
            ToolExecutionResult(
                success = false,
                message = "No Clock app was found to start that timer.",
            )
        }
    }

    private fun executeCreateCalendarEvent(
        action: LocalToolAction.CreateCalendarEvent,
    ): ToolExecutionResult {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, action.title)
            if (action.description.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, action.description)
            }
            action.startTimeMillis?.let { startMillis ->
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                success = true,
                message = "Opened Calendar pre-filled with \"${action.title}\".",
            )
        } catch (_: ActivityNotFoundException) {
            ToolExecutionResult(
                success = false,
                message = "No Calendar app was found to create that event.",
            )
        }
    }

    private fun executeSaveQuickNote(action: LocalToolAction.SaveQuickNote): ToolExecutionResult {
        val saved = quickNoteStore.add(action.text)
        return if (saved != null) {
            ToolExecutionResult(
                success = true,
                message = "Saved quick note offline: \"${saved.text}\".",
            )
        } else {
            ToolExecutionResult(
                success = false,
                message = "Could not save an empty quick note.",
            )
        }
    }

    private fun executeSetReminder(action: LocalToolAction.SetReminder): ToolExecutionResult {
        val outcome = ReminderScheduling.addAndSchedule(
            context = context,
            store = localReminderStore,
            message = action.message,
            triggerAtMillis = action.triggerAtMillis,
        )
        val saved = outcome.reminder
            ?: return ToolExecutionResult(
                success = false,
                message = "Could not save an empty reminder.",
            )
        val formatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())
        val whenText = Instant.ofEpochMilli(saved.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
        val base = "Reminder scheduled offline for $whenText: \"${saved.message}\"."
        return ToolExecutionResult(
            success = true,
            message = outcome.warning?.let { "$base $it" } ?: base,
        )
    }

    private fun executeOpenApp(action: LocalToolAction.OpenApp): ToolExecutionResult {
        val pm = context.packageManager
        val launchIntent = action.packageHint?.let { pkg ->
            pm.getLaunchIntentForPackage(pkg)
        } ?: fallbackAppIntent(action.appName)

        val resolvedIntent = launchIntent ?: fallbackAppIntent(action.appName)
        if (resolvedIntent == null) {
            return ToolExecutionResult(
                success = false,
                message = "${action.appName} is not installed on this device.",
            )
        }
        resolvedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(resolvedIntent)
            ToolExecutionResult(
                success = true,
                message = "Opened ${action.appName}.",
            )
        } catch (_: ActivityNotFoundException) {
            ToolExecutionResult(
                success = false,
                message = "${action.appName} could not be opened on this device.",
            )
        }
    }

    private fun fallbackAppIntent(appName: String): Intent? = when (appName.lowercase()) {
        "settings" -> Intent(Settings.ACTION_SETTINGS)
        "clock" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
        "calendar" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
        else -> null
    }
}
