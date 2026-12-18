package au.iris.local.life

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class RoutineKind(val label: String) {
    MEDICATION("Medication"),
    APPOINTMENT("Appointment"),
    GENTLE_CHECK("Daily care"),
}

data class DailyRoutineItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val timeLabel: String,
    val kind: RoutineKind = RoutineKind.GENTLE_CHECK,
    val snoozedUntilMs: Long = 0L,
    val completedToday: Boolean = false,
)

data class GentleCatchUpDigest(
    val headline: String,
    val summary: String,
    val gentleNextStep: String,
)

data class AppointmentDraft(
    val title: String,
    val dateText: String,
    val timeText: String,
    val clinicOrLocation: String,
)

/**
 * Guilt-free daily care engine:
 * - Gentle Catch-Up after Pause Iris or Low-Energy days
 * - Photo-to-Reminder appointment text extraction
 * - Medication & appointment routines with gentle snooze (no streak counters)
 */
object DailyCareEngine {
    const val NON_CLINICAL_NOTE =
        "Organisational helper only — Iris Local is not a medical or clinical service. Always follow your clinician's guidance."

    fun buildGentleCatchUp(
        pausedHours: Long,
        missedReminders: List<String>,
        upcomingEvents: List<String>,
    ): GentleCatchUpDigest {
        val cleanMissed = missedReminders.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanUpcoming = upcomingEvents.map { it.trim() }.filter { it.isNotEmpty() }

        val headline = if (pausedHours > 0L) {
            "Welcome back — take your time"
        } else {
            "Gentle catch-up for today"
        }

        val summary = buildString {
            if (pausedHours > 0L) {
                append("Iris was paused for $pausedHours hour${if (pausedHours == 1L) "" else "s"}. ")
            }
            when {
                cleanMissed.isEmpty() && cleanUpcoming.isEmpty() ->
                    append("Nothing urgent is waiting right now.")
                cleanMissed.isEmpty() ->
                    append("${cleanUpcoming.size} upcoming item${if (cleanUpcoming.size == 1) "" else "s"} ahead.")
                else ->
                    append("${cleanMissed.size} earlier reminder${if (cleanMissed.size == 1) "" else "s"} can be picked up whenever you feel ready, or skipped without worry.")
            }
        }

        val nextStep = when {
            cleanUpcoming.isNotEmpty() -> "Next up: ${cleanUpcoming.first()}"
            cleanMissed.isNotEmpty() -> "If you have energy for one thing: ${cleanMissed.first()}"
            else -> "Enjoy a calm moment — no catch-up needed."
        }

        return GentleCatchUpDigest(
            headline = headline,
            summary = summary.trim(),
            gentleNextStep = nextStep,
        )
    }

    fun extractAppointmentDraftFromText(ocrOrModelText: String): AppointmentDraft? {
        val cleaned = ocrOrModelText.trim()
        if (cleaned.isEmpty()) return null

        val dateRegex = Regex(
            "(?i)\\b(\\d{1,2}\\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:\\s+\\d{2,4})?|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b"
        )
        val timeRegex = Regex(
            "(?i)\\b(\\d{1,2}:\\d{2}\\s*(?:am|pm)?|\\d{1,2}\\s*(?:am|pm))\\b"
        )
        val clinicRegex = Regex(
            "(?im)(?:clinic|hospital|doctor|dr\\.?|dentist|physio|appointment at|location|centre|medical)\\s*[:\\-]?\\s*([^\\n,;]+)"
        )

        val dateMatch = dateRegex.find(cleaned)?.value?.trim().orEmpty()
        val timeMatch = timeRegex.find(cleaned)?.value?.trim().orEmpty()
        if (dateMatch.isEmpty() && timeMatch.isEmpty()) return null

        val clinicMatch = clinicRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val firstLine = cleaned.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.take(60)
            .orEmpty()

        val title = when {
            clinicMatch.isNotEmpty() -> "Appointment: $clinicMatch"
            firstLine.isNotEmpty() -> firstLine
            else -> "Appointment reminder"
        }

        return AppointmentDraft(
            title = title,
            dateText = dateMatch.ifEmpty { "Upcoming" },
            timeText = timeMatch.ifEmpty { "Time to confirm" },
            clinicOrLocation = clinicMatch,
        )
    }

    fun computeSnoozeUntilMs(nowMs: Long, snoozeMinutes: Int): Long {
        val safeMinutes = snoozeMinutes.coerceIn(5, 240)
        return nowMs + safeMinutes * 60_000L
    }

    fun isRoutineDueNow(item: DailyRoutineItem, nowMs: Long): Boolean {
        if (item.completedToday) return false
        return item.snoozedUntilMs <= 0L || nowMs >= item.snoozedUntilMs
    }
}

class DailyRoutineStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "iris_daily_routines.json")

    fun loadAll(): List<DailyRoutineItem> {
        if (!file.exists()) return emptyList()
        return try {
            decodeRoutinesJson(file.readText(Charsets.UTF_8))
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveAll(items: List<DailyRoutineItem>) {
        file.writeText(encodeRoutinesJson(items).toString(), Charsets.UTF_8)
    }

    fun importFromVault(items: List<DailyRoutineItem>) {
        saveAll(items)
    }

    companion object {
        fun encodeRoutinesJson(items: List<DailyRoutineItem>): JSONArray {
            val arr = JSONArray()
            for (item in items) {
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("timeLabel", item.timeLabel)
                        put("kind", item.kind.name)
                        put("snoozedUntilMs", item.snoozedUntilMs)
                        put("completedToday", item.completedToday)
                    }
                )
            }
            return arr
        }

        fun decodeRoutinesJson(raw: String): List<DailyRoutineItem> {
            val arr = JSONArray(raw)
            val out = mutableListOf<DailyRoutineItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val kind = RoutineKind.entries.firstOrNull {
                    it.name == obj.optString("kind", RoutineKind.GENTLE_CHECK.name)
                } ?: RoutineKind.GENTLE_CHECK
                out.add(
                    DailyRoutineItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = title,
                        timeLabel = obj.optString("timeLabel", "Anytime"),
                        kind = kind,
                        snoozedUntilMs = obj.optLong("snoozedUntilMs", 0L),
                        completedToday = obj.optBoolean("completedToday", false),
                    )
                )
            }
            return out
        }
    }
}
