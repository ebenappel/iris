package au.iris.local.briefing

import au.iris.local.bridge.CalendarEventItem
import au.iris.local.bridge.ExtractedBillOrReceipt
import au.iris.local.tools.LocalReminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WeatherSummary(
    val locationLabel: String,
    val temperatureC: Double? = null,
    val maxC: Double? = null,
    val minC: Double? = null,
    val rainChancePercent: Int? = null,
    val conditionLabel: String = "Offline",
    val isOfflineFallback: Boolean = false,
    val summaryText: String,
)

data class BriefingSection(
    val number: Int,
    val title: String,
    val lines: List<String>,
)

data class DailyBriefing(
    val weatherSummary: String,
    val sections: List<BriefingSection>,
    val generatedAtMs: Long,
) {
    fun toSpokenSummary(): String {
        val sb = StringBuilder()
        sb.append("Good day. Here is your calm daily briefing. ")
        sections.forEach { section ->
            sb.append("Section ").append(section.number).append(", ").append(section.title).append(". ")
            if (section.lines.isEmpty()) {
                sb.append("Nothing scheduled. ")
            } else {
                section.lines.forEach { line ->
                    sb.append(line.trim().trimEnd('.')).append(". ")
                }
            }
        }
        return sb.toString().trim()
    }
}

object DailyBriefingEngine {
    const val CANBERRA_WEATHER_URL =
        "https://api.open-meteo.com/v1/forecast?latitude=-35.41&longitude=149.06&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=Australia%2FSydney"

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    suspend fun fetchCanberraWeather(): WeatherSummary = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(CANBERRA_WEATHER_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "IrisLocalAU/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext offlineFallbackWeather()
                }
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseOpenMeteoWeatherJson(raw)
            } finally {
                conn.disconnect()
            }
        } catch (_: Throwable) {
            offlineFallbackWeather()
        }
    }

    fun offlineFallbackWeather(): WeatherSummary = WeatherSummary(
        locationLabel = "Greenway / Canberra ACT",
        isOfflineFallback = true,
        summaryText = "Weather unavailable offline",
    )

    fun parseOpenMeteoWeatherJson(rawJson: String): WeatherSummary {
        return try {
            val root = JSONObject(rawJson)
            val current = root.optJSONObject("current")
            val daily = root.optJSONObject("daily")
            val tempC = current?.optDouble("temperature_2m", Double.NaN)?.takeIf { !it.isNaN() }
            val code = current?.optInt("weather_code", -1) ?: -1
            val maxArr = daily?.optJSONArray("temperature_2m_max")
            val minArr = daily?.optJSONArray("temperature_2m_min")
            val rainArr = daily?.optJSONArray("precipitation_probability_max")
            val maxC = if (maxArr != null && maxArr.length() > 0) maxArr.optDouble(0, Double.NaN).takeIf { !it.isNaN() } else null
            val minC = if (minArr != null && minArr.length() > 0) minArr.optDouble(0, Double.NaN).takeIf { !it.isNaN() } else null
            val rainPct = if (rainArr != null && rainArr.length() > 0) rainArr.optInt(0, -1).takeIf { it >= 0 } else null
            val condition = weatherCodeToAustralianLabel(code)

            val parts = mutableListOf<String>()
            parts.add("Greenway / Canberra ACT: $condition")
            if (tempC != null) {
                parts.add("currently ${String.format(Locale.US, "%.1f", tempC)}°C")
            }
            if (minC != null && maxC != null) {
                parts.add("range ${minC.toInt()}°C to ${maxC.toInt()}°C")
            }
            if (rainPct != null) {
                parts.add("rain chance $rainPct%")
            }

            WeatherSummary(
                locationLabel = "Greenway / Canberra ACT",
                temperatureC = tempC,
                maxC = maxC,
                minC = minC,
                rainChancePercent = rainPct,
                conditionLabel = condition,
                isOfflineFallback = false,
                summaryText = parts.joinToString(" · "),
            )
        } catch (_: Throwable) {
            offlineFallbackWeather()
        }
    }

    fun weatherCodeToAustralianLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55, 56, 57 -> "Light drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mild conditions"
    }

    fun buildDailyBriefing(
        weatherSummary: String,
        upcomingEvents: List<CalendarEventItem>,
        activeReminders: List<LocalReminder>,
        pendingBills: List<ExtractedBillOrReceipt>,
        focusNote: String,
        nowMs: Long = System.currentTimeMillis(),
    ): DailyBriefing {
        val cleanWeather = weatherSummary.trim().ifBlank { "Weather unavailable offline" }
        val timeFormatter = SimpleDateFormat("EEE h:mm a", Locale("en", "AU"))

        val appointmentLines = if (upcomingEvents.isEmpty()) {
            listOf("No upcoming appointments on your calendar.")
        } else {
            upcomingEvents.take(4).map { ev ->
                val whenLabel = if (ev.startMs > 0L) {
                    timeFormatter.format(Date(ev.startMs))
                } else {
                    ev.startIso.ifBlank { "Upcoming" }
                }
                val loc = if (ev.location.isNotBlank()) " (${ev.location})" else ""
                "$whenLabel — ${ev.title}$loc"
            }
        }

        val taskAndBillLines = buildList {
            val openReminders = activeReminders.filterNot { it.isDone }
            if (openReminders.isEmpty()) {
                add("No active reminders waiting.")
            } else {
                openReminders.take(4).forEach { rem ->
                    add("Reminder: ${rem.message}")
                }
            }
            if (pendingBills.isNotEmpty()) {
                pendingBills.take(3).forEach { bill ->
                    val due = bill.dueDate?.takeIf { it.isNotBlank() } ?: "due soon"
                    val amt = bill.totalAud?.takeIf { it.isNotBlank() } ?: "amount TBC"
                    add("Bill (${bill.merchant}): $amt · $due")
                }
            }
        }

        val focusLines = if (focusNote.isBlank()) {
            listOf("Pick one gentle step for today and leave plenty of breathing room.")
        } else {
            listOf(focusNote.trim())
        }

        val sections = listOf(
            BriefingSection(number = 1, title = "Weather", lines = listOf(cleanWeather)),
            BriefingSection(number = 2, title = "Appointments", lines = appointmentLines),
            BriefingSection(number = 3, title = "Tasks & Bills", lines = taskAndBillLines),
            BriefingSection(number = 4, title = "Today's Focus", lines = focusLines),
        )

        return DailyBriefing(
            weatherSummary = cleanWeather,
            sections = sections,
            generatedAtMs = nowMs,
        )
    }
}
