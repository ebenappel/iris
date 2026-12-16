package au.iris.local.online

import au.iris.local.safety.PromptPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GeminiReply(
    val text: String,
    val modelName: String = GeminiOnlineClient.MODEL_NAME,
    val attempts: Int = 1,
)

class GeminiOnlineClient {
    suspend fun askGeminiOnline(
        apiKey: String,
        userPrompt: String,
        lowEnergyMode: Boolean,
    ): Result<GeminiReply> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Gemini API key is saved in Settings.")
            )
        }

        val safety = PromptPolicy.evaluateSafetyBoundary(userPrompt)
        if (safety.blocked && safety.safeResponse != null) {
            return@withContext Result.success(
                GeminiReply(
                    text = safety.safeResponse,
                    modelName = "local-safety-guard",
                    attempts = 1,
                )
            )
        }

        val systemPrompt = PromptPolicy.buildSystemPrompt(lowEnergyMode)
        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt)),
                ),
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                ),
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.6)
                    put("maxOutputTokens", if (lowEnergyMode) 200 else 600)
                },
            )
        }.toString()

        var lastError: Throwable? = null
        val maxAttempts = 4
        for (attempt in 1..maxAttempts) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(ENDPOINT_URL)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", trimmedKey)
                }

                connection.outputStream.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                    out.flush()
                }

                val code = connection.responseCode
                if (code in 200..299) {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val rawText = extractCandidateText(body)
                    val formatted = if (lowEnergyMode) {
                        PromptPolicy.enforceLowEnergySentenceCap(rawText)
                    } else {
                        PromptPolicy.normaliseCalmCopy(rawText)
                    }
                    return@withContext Result.success(
                        GeminiReply(
                            text = formatted.ifBlank { "Gemini returned an empty response." },
                            modelName = MODEL_NAME,
                            attempts = attempt,
                        )
                    )
                }

                val errorBody = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if ((code == 429 || code == 503) && attempt < maxAttempts) {
                    val backoffMs = (1000L shl (attempt - 1)).coerceAtMost(8000L)
                    lastError = IOException("HTTP $code (rate limited or temporarily unavailable)")
                    connection.disconnect()
                    connection = null
                    delay(backoffMs)
                    continue
                }

                val safeMessage = when (code) {
                    400 -> "Gemini request was rejected (HTTP 400)."
                    401, 403 -> "Gemini API key was not accepted (HTTP $code). Check your key in Settings."
                    429 -> "Gemini free-tier quota limit reached (HTTP 429). Please wait and try again later."
                    503 -> "Gemini service is temporarily busy (HTTP 503)."
                    else -> "Gemini returned HTTP $code${if (errorBody.isNotBlank()) " (${errorBody.take(120)})" else ""}."
                }
                return@withContext Result.failure(IOException(safeMessage))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxAttempts) {
                    delay((1000L shl (attempt - 1)).coerceAtMost(8000L))
                }
            } finally {
                connection?.disconnect()
            }
        }

        Result.failure(lastError ?: IOException("Unable to reach Gemini online."))
    }

    internal fun extractCandidateText(jsonBody: String): String {
        val root = JSONObject(jsonBody)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
            if (partText.isNotEmpty()) {
                sb.append(partText)
            }
        }
        return sb.toString().trim()
    }

    companion object {
        const val MODEL_NAME = "gemini-2.5-flash-lite"
        const val ENDPOINT_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent"
    }
}
