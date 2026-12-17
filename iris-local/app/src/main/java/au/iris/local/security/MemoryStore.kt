package au.iris.local.security

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class MemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val enabled: Boolean = true,
)

/**
 * Persists personal memory facts atomically to [Context.getFilesDir]/iris_memory.json.
 */
class MemoryStore(context: Context) {
    private val memoryFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<MemoryItem> = synchronized(ioLock) {
        readAllLocked().sortedByDescending { it.createdAt }
    }

    fun enabledFacts(): List<String> = synchronized(ioLock) {
        readAllLocked()
            .filter { it.enabled && it.text.isNotBlank() }
            .sortedByDescending { it.createdAt }
            .map { it.text.trim() }
    }

    fun add(rawText: String): MemoryItem? = synchronized(ioLock) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return null
        val item = MemoryItem(
            id = UUID.randomUUID().toString(),
            text = cleaned,
            createdAt = System.currentTimeMillis(),
            enabled = true,
        )
        val current = readAllLocked().toMutableList()
        current.add(0, item)
        writeAllLocked(current)
        return item
    }

    fun update(id: String, rawText: String, enabled: Boolean): Boolean = synchronized(ioLock) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return false
        val current = readAllLocked().toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        current[idx] = current[idx].copy(text = cleaned, enabled = enabled)
        writeAllLocked(current)
        return true
    }

    fun setEnabled(id: String, enabled: Boolean): Boolean = synchronized(ioLock) {
        val current = readAllLocked().toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        current[idx] = current[idx].copy(enabled = enabled)
        writeAllLocked(current)
        return true
    }

    fun delete(id: String) = synchronized(ioLock) {
        val updated = readAllLocked().filterNot { it.id == id }
        writeAllLocked(updated)
    }

    fun importItems(items: List<MemoryItem>): Int = synchronized(ioLock) {
        if (items.isEmpty()) return 0
        val current = readAllLocked().toMutableList()
        val existingIds = current.map { it.id }.toMutableSet()
        val existingTexts = current.map { it.text.trim().lowercase() }.toMutableSet()
        var added = 0
        for (item in items) {
            val cleaned = item.text.trim()
            if (cleaned.isEmpty()) continue
            val norm = cleaned.lowercase()
            if (item.id in existingIds || norm in existingTexts) continue
            current.add(item.copy(text = cleaned))
            existingIds.add(item.id)
            existingTexts.add(norm)
            added++
        }
        if (added > 0) {
            writeAllLocked(current.sortedByDescending { it.createdAt })
        }
        return added
    }

    private fun readAllLocked(): List<MemoryItem> {
        if (!memoryFile.exists() || !memoryFile.isFile) return emptyList()
        return try {
            val raw = memoryFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            decodeItems(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeAllLocked(items: List<MemoryItem>) {
        try {
            memoryFile.parentFile?.mkdirs()
            val json = encodeItems(items)
            tempFile.writeText(json, Charsets.UTF_8)
            if (!tempFile.renameTo(memoryFile)) {
                memoryFile.writeText(json, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (_: Exception) {
            // Best-effort local persistence.
        }
    }

    internal fun encodeItems(items: List<MemoryItem>): String {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("createdAt", item.createdAt)
                put("enabled", item.enabled)
            }
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeItems(json: String): List<MemoryItem> {
        val array = JSONArray(json)
        val result = ArrayList<MemoryItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val text = obj.optString("text", "").trim()
            if (text.isEmpty()) continue
            result.add(
                MemoryItem(
                    id = id,
                    text = text,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    enabled = obj.optBoolean("enabled", true),
                )
            )
        }
        return result
    }

    companion object {
        private const val FILE_NAME = "iris_memory.json"
    }
}
