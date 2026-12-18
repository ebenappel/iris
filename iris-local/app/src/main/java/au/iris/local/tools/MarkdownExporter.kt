package au.iris.local.tools

import au.iris.local.ui.ChatMessage
import au.iris.local.ui.ChatRole
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure-Kotlin Markdown formatters for exporting chats and saved quick notes.
 */
object MarkdownExporter {

    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

    private val fileDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)

    fun formatChatAsMarkdown(
        title: String,
        messages: List<ChatMessage>,
        createdAt: Long? = null,
        exportedAt: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val sb = StringBuilder()
        sb.append("# ").append(title.ifBlank { "Iris Local Conversation" }).append("\n\n")
        if (createdAt != null && createdAt > 0L) {
            val startedStr = Instant.ofEpochMilli(createdAt)
                .atZone(zoneId)
                .format(timestampFormatter)
            sb.append("- **Started:** ").append(startedStr).append("\n")
        }
        val exportedStr = Instant.ofEpochMilli(exportedAt)
            .atZone(zoneId)
            .format(timestampFormatter)
        sb.append("- **Exported:** ").append(exportedStr).append("\n\n")
        sb.append("---\n\n")

        for (msg in messages) {
            val hasImage = !msg.imageFileName.isNullOrBlank()
            if (msg.text.isBlank() && !hasImage) continue
            val speakerLabel = when (msg.role) {
                ChatRole.USER -> "**You:**"
                ChatRole.ASSISTANT -> "**Iris:**"
                ChatRole.NOTICE -> "**Notice:**"
            }
            sb.append(speakerLabel).append("\n\n")
            if (hasImage) {
                sb.append("*[Photo attached: ").append(msg.imageFileName).append("]*\n\n")
            }
            if (msg.text.isNotBlank()) {
                sb.append(msg.text.trim()).append("\n\n")
            }
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun formatNotesAsMarkdown(
        notes: List<QuickNote>,
        exportedAt: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val sb = StringBuilder()
        sb.append("# Iris Local — Saved Notes\n\n")
        val exportedStr = Instant.ofEpochMilli(exportedAt)
            .atZone(zoneId)
            .format(timestampFormatter)
        sb.append("- **Exported:** ").append(exportedStr).append("\n\n")

        if (notes.isEmpty()) {
            sb.append("No saved notes yet.\n")
            return sb.toString()
        }

        for (note in notes) {
            val noteTime = Instant.ofEpochMilli(note.createdAt)
                .atZone(zoneId)
                .format(timestampFormatter)
            val cleanBody = note.text.trim().replace("\n", "\n  ")
            sb.append("- **").append(noteTime).append(":** ").append(cleanBody).append("\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun suggestedNotesFileName(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val date = Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .format(fileDateFormatter)
        return "iris-notes-$date.md"
    }
}
