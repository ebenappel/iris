package au.iris.local.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val tagName: String,
    val releaseName: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val notesPreview: String,
)

/**
 * Optional, offline-first GitHub release update checker + Obtainium helper + "What Changed" tracker.
 * Queries GitHub at most once per 24 hours and fails silently when offline.
 */
object UpdateChecker {
    const val REPO_URL = "https://github.com/ebenappel/iris"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/ebenappel/iris/releases/latest"
    const val OBTAINIUM_URL = "https://obtainium.imranr.dev/"
    const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    private const val PREFS_NAME = "iris_update_checker"
    private const val KEY_LAST_CHECK_MS = "last_update_check_ms"
    private const val KEY_LAST_SEEN_VERSION = "last_seen_version"

    fun shouldCheckForUpdates(lastCheckedMs: Long, nowMs: Long): Boolean {
        if (lastCheckedMs <= 0L) return true
        return (nowMs - lastCheckedMs) >= CHECK_INTERVAL_MS
    }

    fun isNewerReleaseTag(currentVersion: String, latestTag: String): Boolean {
        val currentParts = parseSemverTuple(currentVersion) ?: return false
        val latestParts = parseSemverTuple(latestTag) ?: return false
        for (i in 0 until 3) {
            if (latestParts[i] > currentParts[i]) return true
            if (latestParts[i] < currentParts[i]) return false
        }
        val currentIsPre = currentVersion.contains('-')
        val latestIsPre = latestTag.contains('-')
        return currentIsPre && !latestIsPre
    }

    private fun parseSemverTuple(raw: String): IntArray? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val core = cleaned.substringBefore('-').substringBefore('+')
        val parts = core.split('.')
        if (parts.isEmpty()) return null
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return intArrayOf(major, minor, patch)
    }

    fun shouldShowWhatsNew(lastSeenVersion: String?, currentVersion: String): Boolean {
        val cleanCurrent = currentVersion.trim()
        if (cleanCurrent.isEmpty()) return false
        val cleanSeen = lastSeenVersion?.trim().orEmpty()
        return cleanSeen != cleanCurrent
    }

    fun whatsNewBulletsFor(version: String): List<String> = listOf(
        "Today home screen with one clear next action and a persistent 56 dp mic button.",
        "RAM budget guard automatically frees memory before opening Camera or Iris Studio.",
        "Guilt-free daily routines, Photo-to-Reminder, Safe Mode recovery, and 1-tap Call now support.",
    )

    fun readLastCheckedMs(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK_MS, 0L)
    }

    fun markCheckedNow(context: Context, nowMs: Long = System.currentTimeMillis()) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECK_MS, nowMs)
            .apply()
    }

    fun readLastSeenVersion(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SEEN_VERSION, null)
    }

    fun markVersionSeen(context: Context, version: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SEEN_VERSION, version.trim())
            .apply()
    }

    suspend fun fetchLatestGitHubRelease(currentVersion: String): Result<ReleaseUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "IrisLocalAU/1.0")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        return@runCatching null
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "").trim()
                    if (tag.isEmpty() || !isNewerReleaseTag(currentVersion, tag)) {
                        return@runCatching null
                    }
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                                break
                            }
                        }
                    }
                    ReleaseUpdateInfo(
                        tagName = tag,
                        releaseName = json.optString("name", tag).ifBlank { tag },
                        htmlUrl = json.optString("html_url", "$REPO_URL/releases/latest"),
                        apkDownloadUrl = apkUrl,
                        notesPreview = json.optString("body", "").lineSequence().take(3).joinToString("\n").trim(),
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    fun openUrl(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }
}
