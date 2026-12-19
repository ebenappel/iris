package au.iris.local.tools

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class AppointmentTiming(
    val appointmentAtMillis: Long,
    val triggerAtMillis: Long,
)

/**
 * Pure helpers (JVM-testable) that turn the date and time text found in a photographed
 * appointment letter into real timestamps. Anything ambiguous returns null so the caller can
 * ask the user instead of guessing. Dates are read day-first (Australian format).
 */
object ReminderTiming {
    const val DEFAULT_APPOINTMENT_LEAD_MINUTES = 60
    private const val MIN_DELAY_MS = 60_000L

    private val FULL_MONTHS = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    private val WEEKDAYS = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
    )

    private val NAMED_DATE = Regex("""^(\d{1,2})\s+([a-z]+)(?:\s+(\d{2,4}))?$""")
    private val NUMERIC_DATE = Regex("""^(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})$""")
    private val CLOCK = Regex("""^(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$""")

    /**
     * Returns the appointment time and the moment the reminder should fire, or null when the
     * date or time cannot be read with confidence or the appointment is already in the past.
     * The reminder fires [leadMinutes] before the appointment, but never earlier than one minute
     * from now and never after the appointment itself.
     */
    fun appointmentTiming(
        dateText: String,
        timeText: String,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        leadMinutes: Int = DEFAULT_APPOINTMENT_LEAD_MINUTES,
    ): AppointmentTiming? {
        val time = parseTime(timeText) ?: return null
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = now.toLocalDate()
        val key = dateText.trim().lowercase()
        val weekday = WEEKDAYS[key]

        val appointment: LocalDateTime = if (weekday != null) {
            var date = today
            while (date.dayOfWeek != weekday) {
                date = date.plusDays(1)
            }
            var candidate = LocalDateTime.of(date, time)
            if (!candidate.atZone(zone).toInstant().isAfter(now.toInstant())) {
                candidate = candidate.plusDays(7)
            }
            candidate
        } else {
            val date = parseDate(key, today) ?: return null
            LocalDateTime.of(date, time)
        }

        val appointmentMs = appointment.atZone(zone).toInstant().toEpochMilli()
        if (appointmentMs <= nowMillis) return null

        val leadMs = leadMinutes.coerceIn(0, 24 * 60) * 60_000L
        val triggerMs = (appointmentMs - leadMs)
            .coerceAtLeast(nowMillis + MIN_DELAY_MS)
            .coerceAtMost(appointmentMs)
        return AppointmentTiming(appointmentAtMillis = appointmentMs, triggerAtMillis = triggerMs)
    }

    /** Parses "24 Dec 2026", "24 December", "24/12/26", "24-12-2026" or "tomorrow". */
    fun parseDate(text: String, today: LocalDate): LocalDate? {
        val key = text.trim().lowercase()
        if (key == "tomorrow") return today.plusDays(1)

        val numeric = NUMERIC_DATE.matchEntire(key)
        if (numeric != null) {
            val day = numeric.groupValues[1].toInt()
            val month = numeric.groupValues[2].toInt()
            val year = expandYear(numeric.groupValues[3]) ?: return null
            return safeDate(year, month, day)
        }

        val named = NAMED_DATE.matchEntire(key)
        if (named != null) {
            val day = named.groupValues[1].toInt()
            val month = monthFromName(named.groupValues[2]) ?: return null
            val yearText = named.groupValues[3]
            if (yearText.isNotEmpty()) {
                val year = expandYear(yearText) ?: return null
                return safeDate(year, month, day)
            }
            val thisYear = safeDate(today.year, month, day) ?: return null
            return if (thisYear.isBefore(today)) safeDate(today.year + 1, month, day) else thisYear
        }
        return null
    }

    /**
     * Parses "10:30 AM", "8 am", "6:05pm" and 24-hour times such as "14:30". A bare clock time
     * with no am/pm in the 1 to 12 range, such as "10:30", is ambiguous and returns null.
     */
    fun parseTime(text: String): LocalTime? {
        val match = CLOCK.matchEntire(text.trim().lowercase()) ?: return null
        var hour = match.groupValues[1].toInt()
        val minuteText = match.groupValues[2]
        val minute = if (minuteText.isEmpty()) 0 else minuteText.toInt()
        val meridiem = match.groupValues[3]
        if (minute !in 0..59) return null

        if (meridiem.isEmpty()) {
            if (minuteText.isEmpty()) return null
            if (hour != 0 && hour !in 13..23) return null
        } else {
            if (hour !in 1..12) return null
            hour = hour % 12 + if (meridiem == "pm") 12 else 0
        }
        return LocalTime.of(hour, minute)
    }

    private fun expandYear(raw: String): Int? = when (raw.length) {
        2 -> 2000 + raw.toInt()
        4 -> raw.toInt()
        else -> null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }

    private fun monthFromName(name: String): Int? {
        if (name.length < 3) return null
        val index = FULL_MONTHS.indexOfFirst { it.startsWith(name) }
        return if (index >= 0) index + 1 else null
    }
}
