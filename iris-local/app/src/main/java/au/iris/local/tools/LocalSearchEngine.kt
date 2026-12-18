package au.iris.local.tools

import au.iris.local.ui.ArchivedChat

enum class SearchResultKind {
    CHAT,
    NOTE,
    REMINDER,
}

data class LocalSearchResult(
    val kind: SearchResultKind,
    val id: String,
    val title: String,
    val snippet: String,
    val timestampMillis: Long,
)

/**
 * Pure-Kotlin offline full-text search across archived chats, quick notes, and local reminders.
 */
object LocalSearchEngine {

    fun search(
        query: String,
        chats: List<ArchivedChat>,
        notes: List<QuickNote>,
        reminders: List<LocalReminder>,
        maxResults: Int = 40,
    ): List<LocalSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || maxResults <= 0) return emptyList()

        val results = mutableListOf<LocalSearchResult>()

        for (chat in chats) {
            val titleMatches = chat.summary.title.contains(trimmed, ignoreCase = true)
            val matchingMessage = chat.messages.firstOrNull { msg ->
                msg.text.contains(trimmed, ignoreCase = true)
            }
            if (titleMatches || matchingMessage != null) {
                val rawSource = matchingMessage?.text
                    ?: chat.summary.preview.ifBlank {
                        chat.messages.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
                    }
                results.add(
                    LocalSearchResult(
                        kind = SearchResultKind.CHAT,
                        id = chat.summary.id,
                        title = chat.summary.title.ifBlank { "Untitled conversation" },
                        snippet = buildSnippet(rawSource, trimmed),
                        timestampMillis = chat.summary.updatedAt,
                    )
                )
            }
        }

        for (note in notes) {
            if (note.text.contains(trimmed, ignoreCase = true)) {
                results.add(
                    LocalSearchResult(
                        kind = SearchResultKind.NOTE,
                        id = note.id,
                        title = "Quick Note",
                        snippet = buildSnippet(note.text, trimmed),
                        timestampMillis = note.createdAt,
                    )
                )
            }
        }

        for (reminder in reminders) {
            if (reminder.message.contains(trimmed, ignoreCase = true)) {
                results.add(
                    LocalSearchResult(
                        kind = SearchResultKind.REMINDER,
                        id = reminder.id,
                        title = if (reminder.isDone) "Reminder (Done)" else "Reminder",
                        snippet = buildSnippet(reminder.message, trimmed),
                        timestampMillis = reminder.triggerAtMillis,
                    )
                )
            }
        }

        return results
            .sortedByDescending { it.timestampMillis }
            .take(maxResults)
    }

    internal fun buildSnippet(
        text: String,
        query: String,
        radius: Int = 48,
    ): String {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) return ""
        val matchIdx = normalized.indexOf(query, ignoreCase = true)
        if (matchIdx < 0) {
            val limit = radius * 2
            return if (normalized.length > limit) {
                normalized.take(limit).trimEnd() + "…"
            } else {
                normalized
            }
        }
        val start = (matchIdx - radius).coerceAtLeast(0)
        val end = (matchIdx + query.length + radius).coerceAtMost(normalized.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < normalized.length) "…" else ""
        return prefix + normalized.substring(start, end).trim() + suffix
    }
}
