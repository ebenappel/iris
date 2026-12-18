package au.iris.local.tools

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class QuickPrompt(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
)

/**
 * Persists custom offline quick prompts into [Context.getFilesDir]/iris_quick_prompts.json.
 */
class QuickPromptStore(context: Context) {
    private val promptsFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun loadAll(): List<QuickPrompt> = synchronized(ioLock) {
        if (!promptsFile.exists()) {
            val defaults = defaultPrompts()
            writeAllLocked(defaults)
            return defaults
        }
        val raw = runCatching { promptsFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodePrompts(raw)
    }

    fun add(rawText: String): QuickPrompt? = synchronized(ioLock) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return null
        val current = if (!promptsFile.exists()) {
            defaultPrompts().toMutableList()
        } else {
            readExistingLocked().toMutableList()
        }
        val prompt = QuickPrompt(
            id = UUID.randomUUID().toString(),
            text = cleaned,
        )
        current.add(prompt)
        writeAllLocked(current)
        return prompt
    }

    fun delete(id: String): List<QuickPrompt> = synchronized(ioLock) {
        val current = if (!promptsFile.exists()) defaultPrompts() else readExistingLocked()
        val updated = current.filterNot { it.id == id }
        writeAllLocked(updated)
        return updated
    }

    fun resetToDefaults(): List<QuickPrompt> = synchronized(ioLock) {
        val defaults = defaultPrompts()
        writeAllLocked(defaults)
        return defaults
    }

    private fun readExistingLocked(): List<QuickPrompt> {
        if (!promptsFile.exists()) return emptyList()
        val raw = runCatching { promptsFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodePrompts(raw)
    }

    private fun writeAllLocked(prompts: List<QuickPrompt>) {
        val encoded = encodePrompts(prompts)
        promptsFile.parentFile?.mkdirs()
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(promptsFile)) {
            promptsFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val FILE_NAME = "iris_quick_prompts.json"

        fun defaultPrompts(): List<QuickPrompt> = listOf(
            QuickPrompt(id = "default_plan_afternoon", text = "Help me plan my afternoon"),
            QuickPrompt(id = "default_summarise_thoughts", text = "Summarise my thoughts clearly"),
            QuickPrompt(id = "default_grounding_reset", text = "5-minute grounding reset"),
        )

        fun encodePrompts(prompts: List<QuickPrompt>): String {
            val array = JSONArray()
            for (prompt in prompts) {
                array.put(
                    JSONObject().apply {
                        put("id", prompt.id)
                        put("text", prompt.text)
                    }
                )
            }
            return array.toString(2)
        }

        fun decodePrompts(rawJson: String): List<QuickPrompt> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val text = obj.optString("text").trim()
                        if (id.isEmpty() || text.isEmpty()) continue
                        add(QuickPrompt(id = id, text = text))
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
