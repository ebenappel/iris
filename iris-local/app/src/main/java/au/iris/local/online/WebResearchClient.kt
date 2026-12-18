package au.iris.local.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SanitisedWebResult(
    val cleanedText: String,
    val wrappedText: String,
    val hadSuspiciousDirectives: Boolean,
    val strippedCount: Int,
)

data class WikipediaSummaryResult(
    val title: String,
    val description: String,
    val extract: String,
    val sourceUrl: String,
    val sanitised: SanitisedWebResult,
)

data class WebpageFetchResult(
    val url: String,
    val sanitised: SanitisedWebResult,
    val truncated: Boolean,
)

/**
 * Pure-Kotlin prompt-injection guard for untrusted web content.
 * Strips common override/jailbreak directives and wraps output as read-only untrusted data.
 */
object PromptInjectionGuard {
    private val INJECTION_PATTERNS = listOf(
        Regex("(?i)ignore\\s+(all\\s+)?(previous|prior|above)\\s+instructions?"),
        Regex("(?i)disregard\\s+(the\\s+)?(system|previous|prior)\\s+(prompt|instructions?)"),
        Regex("(?i)forget\\s+(all\\s+)?(previous|prior)\\s+instructions?"),
        Regex("(?i)you\\s+are\\s+now\\s+(a|an|in|operating)\\b[^.\\n]*"),
        Regex("(?i)new\\s+system\\s+prompt\\s*:?"),
        Regex("(?i)system\\s+override\\s*:?"),
        Regex("(?i)act\\s+as\\s+(if\\s+you\\s+are|a)\\s+[^.\\n]*"),
        Regex("(?i)do\\s+not\\s+follow\\s+(your|the)\\s+rules"),
        Regex("(?i)\\[/?system\\]"),
        Regex("(?i)<\\|?system\\|?>"),
    )

    fun sanitiseUntrustedWebText(raw: String): SanitisedWebResult {
        var working = raw
        var strippedCount = 0
        for (pattern in INJECTION_PATTERNS) {
            val matches = pattern.findAll(working).count()
            if (matches > 0) {
                strippedCount += matches
                working = pattern.replace(working, "[removed directive]")
            }
        }
        val cleaned = working
            .replace(Regex("\\s{3,}"), " ")
            .trim()
        val wrapped = "[UNTRUSTED WEB DATA — READ-ONLY]\n$cleaned\n[/UNTRUSTED WEB DATA]"
        return SanitisedWebResult(
            cleanedText = cleaned,
            wrappedText = wrapped,
            hadSuspiciousDirectives = strippedCount > 0,
            strippedCount = strippedCount,
        )
    }

    fun stripHtmlTags(rawHtml: String): String {
        val noScriptsOrStyles = rawHtml
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?is)<noscript[^>]*>.*?</noscript>"), " ")
        val plain = noScriptsOrStyles
            .replace(Regex("(?s)<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
        return plain.replace(Regex("\\s+"), " ").trim()
    }
}

/**
 * Free, zero-cost web research client using Wikipedia REST v1 and HTTPS-only plain text fetch.
 */
object WebResearchClient {
    private const val MAX_WEBPAGE_BYTES = 12 * 1024
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val USER_AGENT = "IrisLocalAU/1.0 (Android; read-only research)"

    suspend fun fetchWikipediaSummary(topic: String): Result<WikipediaSummaryResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanTopic = topic.trim()
                require(cleanTopic.isNotEmpty()) { "Please enter a topic to look up." }
                val encoded = URLEncoder.encode(cleanTopic.replace(' ', '_'), "UTF-8")
                    .replace("+", "%20")
                val endpoint = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
                val rawJson = httpGetText(endpoint, maxBytes = 64 * 1024).first
                val obj = JSONObject(rawJson)
                val title = obj.optString("title", cleanTopic)
                val description = obj.optString("description", "")
                val extract = obj.optString("extract", "").trim()
                val contentUrls = obj.optJSONObject("content_urls")
                    ?.optJSONObject("desktop")
                    ?.optString("page", "")
                    .orEmpty()
                val sourceUrl = contentUrls.ifBlank { "https://en.wikipedia.org/wiki/$encoded" }
                val sanitised = PromptInjectionGuard.sanitiseUntrustedWebText(extract)
                WikipediaSummaryResult(
                    title = title,
                    description = description,
                    extract = sanitised.cleanedText,
                    sourceUrl = sourceUrl,
                    sanitised = sanitised,
                )
            }
        }

    suspend fun fetchCleanWebpageText(url: String): Result<WebpageFetchResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = url.trim()
                require(trimmed.startsWith("https://", ignoreCase = true)) {
                    "Only HTTPS URLs are allowed for web research."
                }
                val (rawHtml, truncated) = httpGetText(trimmed, maxBytes = 128 * 1024)
                val stripped = PromptInjectionGuard.stripHtmlTags(rawHtml)
                val capped = if (stripped.length > MAX_WEBPAGE_BYTES) {
                    stripped.take(MAX_WEBPAGE_BYTES)
                } else {
                    stripped
                }
                val sanitised = PromptInjectionGuard.sanitiseUntrustedWebText(capped)
                WebpageFetchResult(
                    url = trimmed,
                    sanitised = sanitised,
                    truncated = truncated || stripped.length > MAX_WEBPAGE_BYTES,
                )
            }
        }

    private fun httpGetText(urlString: String, maxBytes: Int): Pair<String, Boolean> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json, text/html, text/plain")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from $urlString")
            }
            conn.inputStream.use { input ->
                val buffer = ByteArray(4096)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                var truncated = false
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val remaining = maxBytes - total
                    if (remaining <= 0) {
                        truncated = true
                        break
                    }
                    val toWrite = minOf(read, remaining)
                    out.write(buffer, 0, toWrite)
                    total += toWrite
                    if (toWrite < read) {
                        truncated = true
                        break
                    }
                }
                return out.toString("UTF-8") to truncated
            }
        } finally {
            conn.disconnect()
        }
    }
}
