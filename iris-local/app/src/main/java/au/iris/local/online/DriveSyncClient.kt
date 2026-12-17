package au.iris.local.online

import au.iris.local.security.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Posts archived local chats as Markdown to a user-configured Wattle Google Bridge Web App URL
 * for saving into Google Drive (target folder: Apps/Iris/Local Chats/).
 */
class DriveSyncClient {
    suspend fun saveLocalChat(
        bridgeUrl: String,
        chatId: String,
        title: String,
        updatedAt: Long,
        markdown: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedUrl = bridgeUrl.trim()
        if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Wattle Bridge Web App URL is not configured.")
            )
        }

        val payload = JSONObject().apply {
            put("action", ACTION_SAVE_LOCAL_CHAT)
            put("targetFolder", TARGET_FOLDER)
            put("chatId", chatId)
            put("title", title)
            put("updatedAt", updatedAt)
            put("fileName", BackupManager.chatExportFileName(title, "md"))
            put("markdown", markdown)
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            val url = URL(trimmedUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            connection.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = connection.responseCode
            if (code in 200..399) {
                Result.success(Unit)
            } else {
                Result.failure(IOException("Drive bridge returned HTTP $code"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val ACTION_SAVE_LOCAL_CHAT = "save_local_chat"
        const val TARGET_FOLDER = "Apps/Iris/Local Chats/"
    }
}
