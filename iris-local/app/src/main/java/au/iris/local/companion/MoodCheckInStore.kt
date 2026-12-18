package au.iris.local.companion

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class MoodCheckInStore(context: Context) {
    private val moodFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<MoodCheckIn> = synchronized(ioLock) {
        readAllLocked().sortedByDescending { it.timestampMillis }
    }

    fun add(
        levelLabel: String,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
    ): MoodCheckIn? = synchronized(ioLock) {
        val cleanedLabel = levelLabel.trim()
        if (cleanedLabel.isEmpty()) return null
        val entry = MoodCheckIn(
            id = UUID.randomUUID().toString(),
            timestampMillis = timestampMillis,
            levelLabel = cleanedLabel,
            note = note.trim(),
        )
        val updated = (listOf(entry) + readAllLocked())
            .sortedByDescending { it.timestampMillis }
            .take(MAX_ENTRIES)
        writeAllLocked(updated)
        entry
    }

    fun delete(id: String) = synchronized(ioLock) {
        val updated = readAllLocked().filterNot { it.id == id }
        writeAllLocked(updated)
    }

    private fun readAllLocked(): List<MoodCheckIn> {
        if (!moodFile.exists()) return emptyList()
        val raw = runCatching { moodFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeCheckIns(raw)
    }

    private fun writeAllLocked(entries: List<MoodCheckIn>) {
        val encoded = encodeCheckIns(entries)
        moodFile.parentFile?.mkdirs()
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(moodFile)) {
            moodFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val MAX_ENTRIES = 200
        private const val FILE_NAME = "iris_mood_log.json"

        fun encodeCheckIns(entries: List<MoodCheckIn>): String {
            val array = JSONArray()
            for (entry in entries.take(MAX_ENTRIES)) {
                array.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("timestampMillis", entry.timestampMillis)
                        put("levelLabel", entry.levelLabel)
                        put("note", entry.note)
                    }
                )
            }
            return array.toString(2)
        }

        fun decodeCheckIns(rawJson: String): List<MoodCheckIn> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val levelLabel = obj.optString("levelLabel").trim()
                        if (id.isEmpty() || levelLabel.isEmpty()) continue
                        add(
                            MoodCheckIn(
                                id = id,
                                timestampMillis = obj.optLong("timestampMillis", 0L),
                                levelLabel = levelLabel,
                                note = obj.optString("note").trim(),
                            )
                        )
                    }
                }.take(MAX_ENTRIES)
            }.getOrDefault(emptyList())
        }
    }
}
