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
        bridgeToken: String = "",
        chatId: String,
        title: String,
        updatedAt: Long,
        markdown: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedUrl = bridgeUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Wattle Bridge Web App URL is not configured.")
            )
        }
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("Wattle Bridge Web App URL must start with https://.")
            )
        }

        val trimmedToken = bridgeToken.trim()
        val payload = JSONObject().apply {
            put("action", ACTION_SAVE_LOCAL_CHAT)
            if (trimmedToken.isNotEmpty()) {
                put("token", trimmedToken)
            }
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
            val stream = if (code in 200..399) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code in 200..399) {
                parseBridgeResponse(body)
            } else {
                val parsedError = runCatching {
                    JSONObject(body).optString("error", "").trim()
                }.getOrNull().orEmpty()
                Result.failure(IOException(parsedError.ifBlank { "Drive bridge returned HTTP $code" }))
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

        fun parseBridgeResponse(responseBody: String): Result<Unit> {
            val trimmed = responseBody.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IOException("Drive bridge returned an empty response."))
            }
            return try {
                val json = JSONObject(trimmed)
                if (json.optBoolean("ok", false)) {
                    Result.success(Unit)
                } else {
                    val errorMsg = json.optString("error", "").trim()
                        .ifBlank { "Drive bridge returned ok=false." }
                    Result.failure(IOException(errorMsg))
                }
            } catch (e: Exception) {
                Result.failure(IOException("Drive bridge returned invalid JSON response.", e))
            }
        }
    }
}
