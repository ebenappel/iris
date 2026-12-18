package au.iris.local.bridge

import android.content.Context
import au.iris.local.tools.QuickNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class CalendarEventItem(
    val id: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val startIso: String,
    val endIso: String,
    val allDay: Boolean = false,
    val location: String = "",
    val description: String = "",
)

data class GoogleTaskItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val due: String = "",
    val completed: Boolean = false,
)

data class GmailSummaryItem(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val dateIso: String,
    val unread: Boolean,
    val snippet: String,
)

data class EmailDraftPreview(
    val draftId: String,
    val to: String,
    val subject: String,
    val preview: String,
    val gmailUrl: String,
)

data class CalendarClashReport(
    val hasOverlap: Boolean,
    val hasBufferWarning: Boolean,
    val conflictingEvents: List<CalendarEventItem>,
    val bufferWarnings: List<CalendarEventItem>,
    val summary: String,
)

data class AppointmentPrepCard(
    val event: CalendarEventItem,
    val travelBufferMinutes: Int,
    val suggestedLeaveTimeMs: Long,
    val relatedNotes: List<QuickNote>,
    val summary: String,
)

/**
 * Pure-Kotlin helper checking if a proposed event overlaps existing events or violates
 * a configurable rest/travel buffer (default 30 minutes).
 */
fun detectCalendarClashes(
    proposedStartMs: Long,
    proposedEndMs: Long,
    existingEvents: List<CalendarEventItem>,
    bufferMinutes: Int = 30,
): CalendarClashReport {
    val safeEndMs = if (proposedEndMs > proposedStartMs) proposedEndMs else proposedStartMs + 60L * 60_000L
    val bufferMs = bufferMinutes.coerceAtLeast(0) * 60_000L

    val overlaps = mutableListOf<CalendarEventItem>()
    val bufferHits = mutableListOf<CalendarEventItem>()

    for (ev in existingEvents) {
        if (ev.allDay) continue
        val evEnd = if (ev.endMs > ev.startMs) ev.endMs else ev.startMs + 60L * 60_000L
        val directOverlap = proposedStartMs < evEnd && safeEndMs > ev.startMs
        if (directOverlap) {
            overlaps.add(ev)
        } else if (bufferMs > 0L) {
            val bufferedStart = proposedStartMs - bufferMs
            val bufferedEnd = safeEndMs + bufferMs
            val bufferOverlap = bufferedStart < evEnd && bufferedEnd > ev.startMs
            if (bufferOverlap) {
                bufferHits.add(ev)
            }
        }
    }

    val summary = when {
        overlaps.isNotEmpty() ->
            "Clashes with ${overlaps.joinToString(", ") { it.title }}."
        bufferHits.isNotEmpty() ->
            "Within $bufferMinutes min travel/rest buffer of ${bufferHits.joinToString(", ") { it.title }}."
        else ->
            "No clashes found (with $bufferMinutes min buffer)."
    }

    return CalendarClashReport(
        hasOverlap = overlaps.isNotEmpty(),
        hasBufferWarning = bufferHits.isNotEmpty(),
        conflictingEvents = overlaps,
        bufferWarnings = bufferHits,
        summary = summary,
    )
}

/**
 * Combines an upcoming Calendar event, travel buffer, and matching Saved Notes
 * into a single calm preparation card.
 */
fun buildAppointmentPrepCard(
    event: CalendarEventItem,
    notes: List<QuickNote>,
    bufferMinutes: Int = 30,
): AppointmentPrepCard {
    val safeBuffer = bufferMinutes.coerceAtLeast(0)
    val leaveMs = event.startMs - safeBuffer * 60_000L
    val keywords = (event.title + " " + event.location)
        .lowercase()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 }
        .toSet()

    val related = if (keywords.isEmpty()) {
        emptyList()
    } else {
        notes.filter { note ->
            val hay = (note.title + " " + note.content).lowercase()
            keywords.any { kw -> hay.contains(kw) }
        }.take(3)
    }

    val parts = mutableListOf<String>()
    parts.add(event.title)
    if (event.location.isNotBlank()) parts.add("at ${event.location}")
    parts.add("allow $safeBuffer min travel")
    if (related.isNotEmpty()) {
        parts.add("${related.size} related note(s)")
    }

    return AppointmentPrepCard(
        event = event,
        travelBufferMinutes = safeBuffer,
        suggestedLeaveTimeMs = leaveMs,
        relatedNotes = related,
        summary = parts.joinToString(" • "),
    )
}

/**
 * HTTP client for Wattle Google Bridge actions (Calendar, Tasks, Gmail summaries, 2-step drafts).
 */
class BridgeClient {
    suspend fun listUpcomingEvents(
        bridgeUrl: String,
        bridgeToken: String,
        days: Int = 7,
    ): Result<List<CalendarEventItem>> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "list_upcoming_events",
        payload = JSONObject().put("days", days.coerceIn(1, 60)),
    ).map { root ->
        val arr = root.optJSONArray("events") ?: root.optJSONArray("items") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val startIso = obj.optString("startIso", "")
                val endIso = obj.optString("endIso", "")
                add(
                    CalendarEventItem(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", obj.optString("summary", "(Untitled event)")),
                        startMs = parseIsoMillis(startIso),
                        endMs = parseIsoMillis(endIso),
                        startIso = startIso,
                        endIso = endIso,
                        allDay = obj.optBoolean("allDay", false),
                        location = obj.optString("location", ""),
                        description = obj.optString("description", ""),
                    )
                )
            }
        }
    }

    suspend fun createCalendarEvent(
        bridgeUrl: String,
        bridgeToken: String,
        title: String,
        startIso: String,
        endIso: String = "",
        location: String = "",
        description: String = "",
    ): Result<CalendarEventItem> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "create_calendar_event",
        payload = JSONObject().apply {
            put("title", title)
            put("startIso", startIso)
            if (endIso.isNotBlank()) put("endIso", endIso)
            if (location.isNotBlank()) put("location", location)
            if (description.isNotBlank()) put("description", description)
        },
    ).map { obj ->
        val sIso = obj.optString("startIso", startIso)
        val eIso = obj.optString("endIso", endIso)
        CalendarEventItem(
            id = obj.optString("id", ""),
            title = obj.optString("title", title),
            startMs = parseIsoMillis(sIso),
            endMs = parseIsoMillis(eIso),
            startIso = sIso,
            endIso = eIso,
            allDay = obj.optBoolean("allDay", false),
            location = obj.optString("location", location),
            description = obj.optString("description", description),
        )
    }

    suspend fun listTasks(
        bridgeUrl: String,
        bridgeToken: String,
        limit: Int = 25,
    ): Result<List<GoogleTaskItem>> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "list_tasks",
        payload = JSONObject().put("limit", limit.coerceIn(1, 100)),
    ).map { root ->
        val arr = root.optJSONArray("tasks") ?: root.optJSONArray("items") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    GoogleTaskItem(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "(Untitled task)"),
                        notes = obj.optString("notes", ""),
                        due = obj.optString("due", ""),
                        completed = obj.optBoolean("completed", false),
                    )
                )
            }
        }
    }

    suspend fun searchGmailSummaries(
        bridgeUrl: String,
        bridgeToken: String,
        query: String = "in:inbox",
        limit: Int = 15,
    ): Result<List<GmailSummaryItem>> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "search_gmail_summaries",
        payload = JSONObject().apply {
            put("query", query.ifBlank { "in:inbox" })
            put("limit", limit.coerceIn(1, 30))
            put("includeBody", false)
        },
    ).map { root ->
        val arr = root.optJSONArray("messages") ?: root.optJSONArray("items") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    GmailSummaryItem(
                        id = obj.optString("id", ""),
                        threadId = obj.optString("threadId", ""),
                        subject = obj.optString("subject", "(No subject)"),
                        from = obj.optString("from", ""),
                        dateIso = obj.optString("dateIso", obj.optString("date", "")),
                        unread = obj.optBoolean("unread", false),
                        snippet = obj.optString("snippet", ""),
                    )
                )
            }
        }
    }

    suspend fun createEmailDraft(
        bridgeUrl: String,
        bridgeToken: String,
        to: String,
        subject: String,
        body: String,
    ): Result<EmailDraftPreview> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "create_email_draft",
        payload = JSONObject().apply {
            put("to", to.trim())
            put("subject", subject.trim())
            put("body", body)
        },
    ).map { obj ->
        EmailDraftPreview(
            draftId = obj.optString("draftId", obj.optString("id", "")),
            to = obj.optString("to", to.trim()),
            subject = obj.optString("subject", subject.trim()),
            preview = obj.optString("preview", body.take(200)),
            gmailUrl = obj.optString("gmailUrl", "https://mail.google.com/mail/u/0/#drafts"),
        )
    }

    suspend fun confirmSendDraft(
        bridgeUrl: String,
        bridgeToken: String,
        draftId: String,
    ): Result<Int> = postAction(
        bridgeUrl = bridgeUrl,
        bridgeToken = bridgeToken,
        action = "confirm_send_draft",
        payload = JSONObject().apply {
            put("draftId", draftId)
            put("confirmed", true)
        },
    ).map { obj ->
        obj.optInt("dailySendsRemaining", -1)
    }

    suspend fun postAction(
        bridgeUrl: String,
        bridgeToken: String,
        action: String,
        payload: JSONObject = JSONObject(),
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val trimmedUrl = bridgeUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Wattle Bridge URL is not configured.")
            )
        }
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("Wattle Bridge URL must start with https://.")
            )
        }

        val requestJson = JSONObject().apply {
            put("action", action)
            if (bridgeToken.trim().isNotEmpty()) {
                put("token", bridgeToken.trim())
            }
            put("payload", payload)
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            connection.outputStream.use { out ->
                out.write(requestJson.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = connection.responseCode
            val stream = if (code in 200..399) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..399) {
                return@withContext Result.failure(IOException("Wattle Bridge returned HTTP $code."))
            }
            val json = JSONObject(body)
            if (!json.optBoolean("ok", false)) {
                val err = json.optString("error", "").ifBlank { "Wattle Bridge returned ok=false." }
                return@withContext Result.failure(IOException(err))
            }
            Result.success(json)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        fun parseIsoMillis(iso: String): Long {
            if (iso.isBlank()) return 0L
            return runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)
        }
    }
}

/**
 * Offline cache for Calendar events, Google Tasks, and Gmail summaries.
 */
class WorkspaceCacheStore(context: Context) {
    private val cacheFile = File(context.applicationContext.filesDir, CACHE_FILE_NAME)

    data class CachedWorkspaceSnapshot(
        val events: List<CalendarEventItem> = emptyList(),
        val tasks: List<GoogleTaskItem> = emptyList(),
        val gmailSummaries: List<GmailSummaryItem> = emptyList(),
        val lastSyncedAtMs: Long = 0L,
    )

    fun load(): CachedWorkspaceSnapshot {
        if (!cacheFile.exists()) return CachedWorkspaceSnapshot()
        return runCatching {
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val eventsArr = root.optJSONArray("events") ?: JSONArray()
            val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
            val gmailArr = root.optJSONArray("gmailSummaries") ?: JSONArray()

            val events = buildList {
                for (i in 0 until eventsArr.length()) {
                    val o = eventsArr.optJSONObject(i) ?: continue
                    add(
                        CalendarEventItem(
                            id = o.optString("id", ""),
                            title = o.optString("title", ""),
                            startMs = o.optLong("startMs", 0L),
                            endMs = o.optLong("endMs", 0L),
                            startIso = o.optString("startIso", ""),
                            endIso = o.optString("endIso", ""),
                            allDay = o.optBoolean("allDay", false),
                            location = o.optString("location", ""),
                            description = o.optString("description", ""),
                        )
                    )
                }
            }
            val tasks = buildList {
                for (i in 0 until tasksArr.length()) {
                    val o = tasksArr.optJSONObject(i) ?: continue
                    add(
                        GoogleTaskItem(
                            id = o.optString("id", ""),
                            title = o.optString("title", ""),
                            notes = o.optString("notes", ""),
                            due = o.optString("due", ""),
                            completed = o.optBoolean("completed", false),
                        )
                    )
                }
            }
            val gmail = buildList {
                for (i in 0 until gmailArr.length()) {
                    val o = gmailArr.optJSONObject(i) ?: continue
                    add(
                        GmailSummaryItem(
                            id = o.optString("id", ""),
                            threadId = o.optString("threadId", ""),
                            subject = o.optString("subject", ""),
                            from = o.optString("from", ""),
                            dateIso = o.optString("dateIso", ""),
                            unread = o.optBoolean("unread", false),
                            snippet = o.optString("snippet", ""),
                        )
                    )
                }
            }
            CachedWorkspaceSnapshot(
                events = events,
                tasks = tasks,
                gmailSummaries = gmail,
                lastSyncedAtMs = root.optLong("lastSyncedAtMs", 0L),
            )
        }.getOrDefault(CachedWorkspaceSnapshot())
    }

    fun save(snapshot: CachedWorkspaceSnapshot) {
        val eventsArr = JSONArray().apply {
            for (ev in snapshot.events) {
                put(
                    JSONObject().apply {
                        put("id", ev.id)
                        put("title", ev.title)
                        put("startMs", ev.startMs)
                        put("endMs", ev.endMs)
                        put("startIso", ev.startIso)
                        put("endIso", ev.endIso)
                        put("allDay", ev.allDay)
                        put("location", ev.location)
                        put("description", ev.description)
                    }
                )
            }
        }
        val tasksArr = JSONArray().apply {
            for (t in snapshot.tasks) {
                put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("notes", t.notes)
                        put("due", t.due)
                        put("completed", t.completed)
                    }
                )
            }
        }
        val gmailArr = JSONArray().apply {
            for (m in snapshot.gmailSummaries) {
                put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("threadId", m.threadId)
                        put("subject", m.subject)
                        put("from", m.from)
                        put("dateIso", m.dateIso)
                        put("unread", m.unread)
                        put("snippet", m.snippet)
                    }
                )
            }
        }
        val root = JSONObject().apply {
            put("events", eventsArr)
            put("tasks", tasksArr)
            put("gmailSummaries", gmailArr)
            put("lastSyncedAtMs", snapshot.lastSyncedAtMs)
        }
        cacheFile.writeText(root.toString(), Charsets.UTF_8)
    }

    companion object {
        private const val CACHE_FILE_NAME = "iris_workspace_cache.json"
    }
}
