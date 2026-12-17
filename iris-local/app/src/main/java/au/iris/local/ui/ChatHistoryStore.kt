package au.iris.local.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Persists chat messages as a local JSON file in [Context.getFilesDir]
 * so conversations survive app switches and process restarts.
 */
class ChatHistoryStore(context: Context) {
    private val historyFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
    private val ioLock = Any()

    fun load(): List<ChatMessage>? = synchronized(ioLock) {
        if (!historyFile.exists() || !historyFile.isFile) return null
        return try {
            val raw = historyFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            decodeMessages(raw).takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun save(messages: List<ChatMessage>) = synchronized(ioLock) {
        try {
            historyFile.parentFile?.mkdirs()
            val json = encodeMessages(messages)
            tempFile.writeText(json, Charsets.UTF_8)
            if (!tempFile.renameTo(historyFile)) {
                historyFile.writeText(json, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (_: Exception) {
            // Best-effort local persistence; never crash the UI on storage errors.
        }
    }

    internal fun encodeMessages(messages: List<ChatMessage>): String {
        val array = JSONArray()
        for (msg in messages) {
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.name)
                put("text", msg.text)
                put("thoughtText", msg.thoughtText)
                put("isOnlineGemini", msg.isOnlineGemini)
                put("backendBadge", msg.backendBadge ?: JSONObject.NULL)
                put("sourcePromptForOnline", msg.sourcePromptForOnline ?: JSONObject.NULL)
            }
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeMessages(json: String): List<ChatMessage> {
        val array = JSONArray(json)
        val result = ArrayList<ChatMessage>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val roleName = obj.optString("role", ChatRole.ASSISTANT.name)
            val role = runCatching { ChatRole.valueOf(roleName) }.getOrDefault(ChatRole.ASSISTANT)
            val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val text = obj.optString("text", "")
            val thoughtText = obj.optString("thoughtText", "")
            val isOnlineGemini = obj.optBoolean("isOnlineGemini", false)
            val backendBadge = if (obj.isNull("backendBadge")) {
                null
            } else {
                obj.optString("backendBadge", "").takeIf { it.isNotEmpty() }
            }
            val sourcePromptForOnline = if (obj.isNull("sourcePromptForOnline")) {
                null
            } else {
                obj.optString("sourcePromptForOnline", "").takeIf { it.isNotEmpty() }
            }
            result.add(
                ChatMessage(
                    id = id,
                    role = role,
                    text = text,
                    thoughtText = thoughtText,
                    isStreaming = false,
                    isOnlineGemini = isOnlineGemini,
                    backendBadge = backendBadge,
                    sourcePromptForOnline = sourcePromptForOnline,
                )
            )
        }
        return result
    }

    companion object {
        private const val FILE_NAME = "iris_chat_history.json"
    }
}
