package au.iris.local.tools

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalReminder(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val triggerAtMillis: Long,
    val isDone: Boolean = false,
)

/**
 * Persists offline local reminders into [Context.getFilesDir]/iris_local_reminders.json.
 */
class LocalReminderStore(context: Context) {
    private val remindersFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<LocalReminder> = synchronized(ioLock) {
        readAllLocked().sortedWith(
            compareBy<LocalReminder> { it.isDone }
                .thenBy { it.triggerAtMillis }
        )
    }

    fun add(rawMessage: String, triggerAtMillis: Long): LocalReminder? = synchronized(ioLock) {
        val cleaned = rawMessage.trim()
        if (cleaned.isEmpty()) return null
        val reminder = LocalReminder(
            id = UUID.randomUUID().toString(),
            message = cleaned,
            triggerAtMillis = triggerAtMillis,
            isDone = false,
        )
        val current = readAllLocked().toMutableList()
        current.add(0, reminder)
        writeAllLocked(current)
        return reminder
    }

    /**
     * Changes the message and time of an existing reminder and marks it pending again.
     * Returns null when the id is unknown or the new values are invalid. The caller must
     * cancel the old alarm and schedule the new one.
     */
    fun update(id: String, newMessage: String, newTriggerAtMillis: Long): LocalReminder? = synchronized(ioLock) {
        val cleaned = newMessage.trim()
        if (cleaned.isEmpty() || newTriggerAtMillis <= 0L) return null
        val current = readAllLocked()
        var updatedItem: LocalReminder? = null
        val updated = current.map { item ->
            if (item.id == id) {
                item.copy(message = cleaned, triggerAtMillis = newTriggerAtMillis, isDone = false)
                    .also { updatedItem = it }
            } else {
                item
            }
        }
        if (updatedItem != null) {
            writeAllLocked(updated)
        }
        return updatedItem
    }

    fun markDone(id: String): LocalReminder? = synchronized(ioLock) {
        val current = readAllLocked()
        var updatedItem: LocalReminder? = null
        val updated = current.map { item ->
            if (item.id == id) {
                item.copy(isDone = true).also { updatedItem = it }
            } else {
                item
            }
        }
        if (updatedItem != null) {
            writeAllLocked(updated)
        }
        return updatedItem
    }

    fun delete(id: String) = synchronized(ioLock) {
        val updated = readAllLocked().filterNot { it.id == id }
        writeAllLocked(updated)
    }

    fun importReminders(items: List<LocalReminder>): Int = synchronized(ioLock) {
        if (items.isEmpty()) return 0
        val existing = readAllLocked()
        val existingIds = existing.mapTo(HashSet()) { it.id }
        val toAdd = items.filter { it.id.isNotBlank() && it.message.isNotBlank() && it.id !in existingIds }
        if (toAdd.isEmpty()) return 0
        writeAllLocked(existing + toAdd)
        return toAdd.size
    }

    private fun readAllLocked(): List<LocalReminder> {
        if (!remindersFile.exists()) return emptyList()
        val raw = runCatching { remindersFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeReminders(raw)
    }

    private fun writeAllLocked(reminders: List<LocalReminder>) {
        val encoded = encodeReminders(reminders)
        remindersFile.parentFile?.mkdirs()
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(remindersFile)) {
            remindersFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val FILE_NAME = "iris_local_reminders.json"

        fun encodeReminders(reminders: List<LocalReminder>): String {
            val array = JSONArray()
            for (reminder in reminders) {
                array.put(
                    JSONObject().apply {
                        put("id", reminder.id)
                        put("message", reminder.message)
                        put("triggerAtMillis", reminder.triggerAtMillis)
                        put("isDone", reminder.isDone)
                    }
                )
            }
            return array.toString(2)
        }

        fun decodeReminders(rawJson: String): List<LocalReminder> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val message = obj.optString("message").trim()
                        val triggerAt = obj.optLong("triggerAtMillis", 0L)
                        if (id.isEmpty() || message.isEmpty() || triggerAt <= 0L) continue
                        add(
                            LocalReminder(
                                id = id,
                                message = message,
                                triggerAtMillis = triggerAt,
                                isDone = obj.optBoolean("isDone", false),
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
