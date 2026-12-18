package au.iris.local.companion

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ActivityLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionTitle: String,
    val plainDetail: String,
    val tierLabel: String,
    val status: String,
)

class ActivityLogStore(context: Context) {
    private val logFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<ActivityLogEntry> = synchronized(ioLock) {
        readAllLocked().sortedByDescending { it.timestampMillis }
    }

    fun record(
        actionTitle: String,
        plainDetail: String,
        tierLabel: String,
        status: String,
        timestampMillis: Long = System.currentTimeMillis(),
    ): ActivityLogEntry = synchronized(ioLock) {
        val entry = ActivityLogEntry(
            id = UUID.randomUUID().toString(),
            timestampMillis = timestampMillis,
            actionTitle = actionTitle.trim(),
            plainDetail = plainDetail.trim(),
            tierLabel = tierLabel.trim(),
            status = status.trim(),
        )
        val updated = appendEntry(readAllLocked(), entry)
        writeAllLocked(updated)
        entry
    }

    fun clearAll() = synchronized(ioLock) {
        writeAllLocked(emptyList())
    }

    private fun readAllLocked(): List<ActivityLogEntry> {
        if (!logFile.exists()) return emptyList()
        val raw = runCatching { logFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeEntries(raw)
    }

    private fun writeAllLocked(entries: List<ActivityLogEntry>) {
        val encoded = encodeEntries(entries)
        logFile.parentFile?.mkdirs()
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(logFile)) {
            logFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        const val MAX_ENTRIES = 200
        private const val FILE_NAME = "iris_activity_log.json"

        fun appendEntry(
            existing: List<ActivityLogEntry>,
            entry: ActivityLogEntry,
        ): List<ActivityLogEntry> {
            return (listOf(entry) + existing)
                .sortedByDescending { it.timestampMillis }
                .take(MAX_ENTRIES)
        }

        fun encodeEntries(entries: List<ActivityLogEntry>): String {
            val array = JSONArray()
            for (entry in entries.take(MAX_ENTRIES)) {
                array.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("timestampMillis", entry.timestampMillis)
                        put("actionTitle", entry.actionTitle)
                        put("plainDetail", entry.plainDetail)
                        put("tierLabel", entry.tierLabel)
                        put("status", entry.status)
                    }
                )
            }
            return array.toString(2)
        }

        fun decodeEntries(rawJson: String): List<ActivityLogEntry> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val actionTitle = obj.optString("actionTitle").trim()
                        if (id.isEmpty() || actionTitle.isEmpty()) continue
                        add(
                            ActivityLogEntry(
                                id = id,
                                timestampMillis = obj.optLong("timestampMillis", 0L),
                                actionTitle = actionTitle,
                                plainDetail = obj.optString("plainDetail").trim(),
                                tierLabel = obj.optString("tierLabel").trim(),
                                status = obj.optString("status").trim(),
                            )
                        )
                    }
                }.take(MAX_ENTRIES)
            }.getOrDefault(emptyList())
        }
    }
}
