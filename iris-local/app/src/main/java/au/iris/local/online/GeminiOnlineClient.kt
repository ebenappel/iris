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

/**
 * Pure helper (JVM-testable): the output token budget. Low-Energy replies are still trimmed to a
 * few sentences afterwards, but the budget must leave room so the model never runs out before
 * writing any text (which showed up as an empty reply).
 */
fun geminiOutputTokenBudget(lowEnergyMode: Boolean): Int = if (lowEnergyMode) 1024 else 2048

class GeminiOnlineClient {
    suspend fun askGeminiOnline(
        apiKey: String,
        userPrompt: String,
        lowEnergyMode: Boolean,
        imageBase64Jpeg: String? = null,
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
        val userParts = JSONArray().apply {
            if (!imageBase64Jpeg.isNullOrBlank()) {
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject().apply {
                            put("mimeType", "image/jpeg")
                            put("data", imageBase64Jpeg)
                        },
                    )
                )
            }
            put(JSONObject().put("text", userPrompt))
        }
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
                        put("parts", userParts)
                    }
                ),
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.6)
                    put("maxOutputTokens", geminiOutputTokenBudget(lowEnergyMode))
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
                val apiDetail = extractApiErrorMessage(errorBody)
                if ((code == 429 || code == 503) && attempt < maxAttempts) {
                    val backoffMs = (1000L shl (attempt - 1)).coerceAtMost(8000L)
                    lastError = IOException(
                        "HTTP $code (rate limited or temporarily unavailable)${apiDetail?.let { ": $it" } ?: ""}"
                    )
                    connection.disconnect()
                    connection = null
                    delay(backoffMs)
                    continue
                }

                val detailSuffix = apiDetail?.let { ": $it" } ?: ""
                val safeMessage = when (code) {
                    400 -> "Gemini request was rejected (HTTP 400$detailSuffix)."
                    401, 403 -> "Gemini API key was not accepted (HTTP $code$detailSuffix). Check your key in Settings."
                    404 -> "Gemini model or endpoint not found (HTTP 404$detailSuffix)."
                    429 -> "Gemini free-tier quota limit reached (HTTP 429$detailSuffix). Please wait and try again later."
                    503 -> "Gemini service is temporarily busy (HTTP 503$detailSuffix)."
                    else -> "Gemini returned HTTP $code$detailSuffix."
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

    internal fun extractApiErrorMessage(errorBody: String): String? {
        if (errorBody.isBlank()) return null
        return try {
            val root = JSONObject(errorBody)
            val err = root.optJSONObject("error")
            val msg = err?.optString("message", "")?.takeIf { it.isNotBlank() }
            val status = err?.optString("status", "")?.takeIf { it.isNotBlank() }
            when {
                msg != null && status != null -> "$status - $msg"
                msg != null -> msg
                else -> errorBody.trim().take(180)
            }
        } catch (_: Exception) {
            errorBody.trim().take(180)
        }
    }

    internal fun extractCandidateText(jsonBody: String): String {
        val root = JSONObject(jsonBody)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")
                ?.optString("blockReason", "")
                ?.takeIf { it.isNotBlank() }
            if (blockReason != null) {
                throw IOException("Gemini could not answer this prompt (blocked: $blockReason).")
            }
            return ""
        }
        val firstCandidate = candidates.optJSONObject(0) ?: return ""
        val content = firstCandidate.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val sb = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val partText = part.optString("text", "")
                if (partText.isNotEmpty()) {
                    sb.append(partText)
                }
            }
        }
        val result = sb.toString().trim()
        if (result.isEmpty()) {
            val finishReason = firstCandidate.optString("finishReason", "")
                .takeIf { it.isNotBlank() && it != "STOP" }
            if (finishReason != null) {
                throw IOException("Gemini returned no text (finishReason: $finishReason).")
            }
        }
        return result
    }

    companion object {
        const val MODEL_NAME = "gemini-3.5-flash-lite"
        const val ENDPOINT_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"
    }
}
