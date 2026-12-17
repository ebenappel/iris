package au.iris.local.ui

import android.content.Context
import au.iris.local.llm.ImagePreprocessor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ChatSummary(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int,
    val preview: String,
    val syncedToDrive: Boolean = false,
)

data class ArchivedChat(
    val summary: ChatSummary,
    val messages: List<ChatMessage>,
)

data class ChatRecallSnippet(
    val chatId: String,
    val chatTitle: String,
    val snippet: String,
)

/**
 * Persists multiple chat sessions under [Context.getFilesDir]/chats/
 * with an atomic chats_index.json manifest, migrating any legacy
 * iris_chat_history.json file on first load.
 */
class ChatHistoryStore(context: Context) {
    private val appContext = context.applicationContext
    private val chatsDir = File(appContext.filesDir, CHATS_DIR_NAME)
    private val indexFile = File(chatsDir, INDEX_FILE_NAME)
    private val legacyHistoryFile = File(appContext.filesDir, LEGACY_FILE_NAME)
    private val ioLock = Any()

    fun loadIndex(): List<ChatSummary> = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        return readIndexLocked().sortedByDescending { it.updatedAt }
    }

    fun loadChat(chatId: String): List<ChatMessage>? = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        return readChatFileLocked(chatId)
    }

    fun saveChat(
        chatId: String,
        messages: List<ChatMessage>,
        createdAt: Long? = null,
        updatedAt: Long? = null,
    ): ChatSummary = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        val now = System.currentTimeMillis()
        val existingIndex = readIndexLocked().toMutableList()
        val existingIdx = existingIndex.indexOfFirst { it.id == chatId }
        val resolvedCreatedAt = if (existingIdx >= 0) {
            existingIndex[existingIdx].createdAt
        } else {
            createdAt ?: now
        }
        val resolvedUpdatedAt = updatedAt ?: now
        val summary = ChatSummary(
            id = chatId,
            title = deriveTitle(messages),
            createdAt = resolvedCreatedAt,
            updatedAt = resolvedUpdatedAt,
            messageCount = messages.size,
            preview = derivePreview(messages),
            syncedToDrive = false,
        )

        try {
            chatsDir.mkdirs()
            val chatFile = chatFileFor(chatId)
            writeAtomically(chatFile, encodeMessages(messages))

            if (existingIdx >= 0) {
                existingIndex[existingIdx] = summary
            } else {
                existingIndex.add(summary)
            }
            writeAtomically(indexFile, encodeIndex(existingIndex.sortedByDescending { it.updatedAt }))
        } catch (_: Exception) {
            // Best-effort local persistence; never crash the UI on storage errors.
        }
        return summary
    }

    fun deleteChat(chatId: String) = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        try {
            val existingMessages = readChatFileLocked(chatId).orEmpty()
            for (msg in existingMessages) {
                ImagePreprocessor.deleteChatImage(appContext, msg.imageFileName)
            }
            chatFileFor(chatId).delete()
            val updated = readIndexLocked().filterNot { it.id == chatId }
            chatsDir.mkdirs()
            writeAtomically(indexFile, encodeIndex(updated.sortedByDescending { it.updatedAt }))
        } catch (_: Exception) {
            // Best-effort local persistence.
        }
    }

    fun markSyncedToDrive(chatId: String, synced: Boolean = true) = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        try {
            val current = readIndexLocked().toMutableList()
            val idx = current.indexOfFirst { it.id == chatId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(syncedToDrive = synced)
                chatsDir.mkdirs()
                writeAtomically(indexFile, encodeIndex(current.sortedByDescending { it.updatedAt }))
            }
        } catch (_: Exception) {
            // Best-effort local persistence.
        }
    }

    fun recallRelevantSnippets(
        query: String,
        excludeChatId: String? = null,
        maxResults: Int = 2,
    ): List<ChatRecallSnippet> {
        val chats = exportAllChats()
        return searchArchivedChats(
            chats = chats,
            query = query,
            excludeChatId = excludeChatId,
            maxResults = maxResults,
        )
    }

    fun exportAllChats(): List<ArchivedChat> = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        val summaries = readIndexLocked().sortedByDescending { it.updatedAt }
        summaries.mapNotNull { summary ->
            val msgs = readChatFileLocked(summary.id) ?: return@mapNotNull null
            ArchivedChat(summary = summary, messages = msgs)
        }
    }

    fun importChats(chats: List<ArchivedChat>): Int = synchronized(ioLock) {
        migrateLegacyIfNeededLocked()
        if (chats.isEmpty()) return 0
        chatsDir.mkdirs()
        val indexMap = readIndexLocked().associateBy { it.id }.toMutableMap()
        var importedCount = 0

        for (chat in chats) {
            if (chat.messages.isEmpty()) continue
            val existing = indexMap[chat.summary.id]
            if (existing != null && existing.updatedAt > chat.summary.updatedAt) {
                continue
            }
            val summary = chat.summary.copy(
                title = chat.summary.title.ifBlank { deriveTitle(chat.messages) },
                messageCount = chat.messages.size,
                preview = chat.summary.preview.ifBlank { derivePreview(chat.messages) },
            )
            writeAtomically(chatFileFor(summary.id), encodeMessages(chat.messages))
            indexMap[summary.id] = summary
            importedCount++
        }

        val sorted = indexMap.values.sortedByDescending { it.updatedAt }
        writeAtomically(indexFile, encodeIndex(sorted))
        return importedCount
    }

    private fun migrateLegacyIfNeededLocked() {
        if (!legacyHistoryFile.exists() || !legacyHistoryFile.isFile) return
        try {
            val raw = legacyHistoryFile.readText(Charsets.UTF_8)
            if (raw.isNotBlank()) {
                val messages = decodeMessages(raw)
                if (messages.isNotEmpty() && messages.any { it.role == ChatRole.USER }) {
                    val timestamp = legacyHistoryFile.lastModified().takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                    val chatId = UUID.randomUUID().toString()
                    chatsDir.mkdirs()
                    writeAtomically(chatFileFor(chatId), encodeMessages(messages))
                    val existing = readIndexLocked().toMutableList()
                    existing.add(
                        ChatSummary(
                            id = chatId,
                            title = deriveTitle(messages),
                            createdAt = timestamp,
                            updatedAt = timestamp,
                            messageCount = messages.size,
                            preview = derivePreview(messages),
                        )
                    )
                    writeAtomically(indexFile, encodeIndex(existing.sortedByDescending { it.updatedAt }))
                }
            }
            legacyHistoryFile.delete()
        } catch (_: Exception) {
            // Leave legacy file intact if migration fails unexpectedly.
        }
    }

    private fun readIndexLocked(): List<ChatSummary> {
        if (!indexFile.exists() || !indexFile.isFile) return emptyList()
        return try {
            val raw = indexFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            decodeIndex(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readChatFileLocked(chatId: String): List<ChatMessage>? {
        val file = chatFileFor(chatId)
        if (!file.exists() || !file.isFile) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            decodeMessages(raw).takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun chatFileFor(chatId: String): File {
        val safeId = chatId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(chatsDir, "$safeId.json")
    }

    private fun writeAtomically(target: File, content: String) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeText(content, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            temp.delete()
        }
    }

    internal fun encodeIndex(summaries: List<ChatSummary>): String {
        val array = JSONArray()
        for (item in summaries) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
                put("messageCount", item.messageCount)
                put("preview", item.preview)
                put("syncedToDrive", item.syncedToDrive)
            }
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeIndex(json: String): List<ChatSummary> {
        val array = JSONArray(json)
        val result = ArrayList<ChatSummary>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").ifBlank { continue }
            result.add(
                ChatSummary(
                    id = id,
                    title = obj.optString("title", "Conversation"),
                    createdAt = obj.optLong("createdAt", 0L),
                    updatedAt = obj.optLong("updatedAt", 0L),
                    messageCount = obj.optInt("messageCount", 0),
                    preview = obj.optString("preview", ""),
                    syncedToDrive = obj.optBoolean("syncedToDrive", false),
                )
            )
        }
        return result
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
                put("imageFileName", msg.imageFileName ?: JSONObject.NULL)
                put("sourceImageFileNameForOnline", msg.sourceImageFileNameForOnline ?: JSONObject.NULL)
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
            val imageFileName = if (obj.isNull("imageFileName")) {
                null
            } else {
                obj.optString("imageFileName", "").takeIf { it.isNotEmpty() }
            }
            val sourceImageFileNameForOnline = if (obj.isNull("sourceImageFileNameForOnline")) {
                null
            } else {
                obj.optString("sourceImageFileNameForOnline", "").takeIf { it.isNotEmpty() }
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
                    imageFileName = imageFileName,
                    sourceImageFileNameForOnline = sourceImageFileNameForOnline,
                )
            )
        }
        return result
    }

    companion object {
        private const val CHATS_DIR_NAME = "chats"
        private const val INDEX_FILE_NAME = "chats_index.json"
        private const val LEGACY_FILE_NAME = "iris_chat_history.json"

        fun deriveTitle(messages: List<ChatMessage>): String {
            val firstUserMsg = messages.firstOrNull {
                it.role == ChatRole.USER && (it.text.isNotBlank() || !it.imageFileName.isNullOrBlank())
            } ?: return "Conversation"
            val firstUser = firstUserMsg.text
                .trim()
                .replace(Regex("\\s+"), " ")
                .ifBlank { "Photo question" }
            return if (firstUser.length <= 48) firstUser else firstUser.take(45).trimEnd() + "..."
        }

        fun derivePreview(messages: List<ChatMessage>): String {
            val lastMsg = messages.lastOrNull {
                it.text.isNotBlank() || !it.imageFileName.isNullOrBlank()
            } ?: return ""
            val lastText = lastMsg.text
                .trim()
                .replace(Regex("\\s+"), " ")
                .ifBlank { "Photo attached" }
            return if (lastText.length <= 80) lastText else lastText.take(77).trimEnd() + "..."
        }

        private val RECALL_CUES = listOf(
            "earlier",
            "last time",
            "previously",
            "before",
            "remember",
            "we talked about",
            "we discussed",
            "you said",
            "i mentioned",
            "what did i",
            "what did we",
        )

        private val STOP_WORDS = setOf(
            "that", "this", "with", "from", "have", "what", "when", "where", "which",
            "about", "would", "could", "should", "there", "their", "they", "them",
            "your", "here", "just", "like", "some", "more", "very", "calm", "help",
            "please", "iris", "earlier", "last", "time", "before", "remember", "talked",
            "discussed", "mentioned", "said", "been", "were", "will", "into", "then",
        )

        fun searchArchivedChats(
            chats: List<ArchivedChat>,
            query: String,
            excludeChatId: String? = null,
            maxResults: Int = 2,
        ): List<ChatRecallSnippet> {
            if (chats.isEmpty() || maxResults <= 0) return emptyList()
            val normalizedQuery = query.trim().lowercase()
            if (normalizedQuery.length < 3) return emptyList()

            val hasRecallCue = RECALL_CUES.any { normalizedQuery.contains(it) }
            val keywords = Regex("[a-z0-9]{4,}")
                .findAll(normalizedQuery)
                .map { it.value }
                .filterNot { it in STOP_WORDS }
                .distinct()
                .toList()

            if (!hasRecallCue && keywords.isEmpty()) return emptyList()

            val candidates = chats
                .filter { it.summary.id != excludeChatId && it.messages.isNotEmpty() }
                .sortedByDescending { it.summary.updatedAt }

            if (candidates.isEmpty()) return emptyList()

            data class ScoredMatch(
                val chat: ArchivedChat,
                val score: Int,
                val bestMessage: String,
            )

            val scored = mutableListOf<ScoredMatch>()
            for (chat in candidates) {
                if (keywords.isEmpty()) {
                    // Pure recall cue with no specific keywords -> surface most recent chats
                    val fallbackText = chat.messages.lastOrNull {
                        it.role != ChatRole.NOTICE && it.text.isNotBlank()
                    }?.text ?: continue
                    scored.add(ScoredMatch(chat = chat, score = 1, bestMessage = fallbackText))
                    continue
                }

                var bestMsgScore = 0
                var bestMsgText = ""
                val titleLower = chat.summary.title.lowercase()
                val titleHits = keywords.count { titleLower.contains(it) }

                for (msg in chat.messages) {
                    if (msg.role == ChatRole.NOTICE || msg.text.isBlank()) continue
                    val msgLower = msg.text.lowercase()
                    val msgHits = keywords.count { msgLower.contains(it) }
                    val combined = msgHits + titleHits
                    if (combined > bestMsgScore) {
                        bestMsgScore = combined
                        bestMsgText = msg.text
                    }
                }

                val minRequired = if (hasRecallCue) 1 else 2
                if (bestMsgScore >= minRequired && bestMsgText.isNotBlank()) {
                    scored.add(ScoredMatch(chat = chat, score = bestMsgScore, bestMessage = bestMsgText))
                }
            }

            return scored
                .sortedWith(
                    compareByDescending<ScoredMatch> { it.score }
                        .thenByDescending { it.chat.summary.updatedAt }
                )
                .take(maxResults)
                .map { match ->
                    val compact = match.bestMessage.trim().replace(Regex("\\s+"), " ")
                    val clipped = if (compact.length <= 180) compact else compact.take(177).trimEnd() + "..."
                    ChatRecallSnippet(
                        chatId = match.chat.summary.id,
                        chatTitle = match.chat.summary.title,
                        snippet = clipped,
                    )
                }
        }
    }
}
