package au.iris.local.tools

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed class LocalToolAction {
    data class SetAlarm(
        val hour: Int,
        val minute: Int,
        val label: String,
    ) : LocalToolAction()

    data class SetTimer(
        val durationSeconds: Int,
        val label: String,
    ) : LocalToolAction()

    data class CreateCalendarEvent(
        val title: String,
        val startTimeMillis: Long?,
        val description: String,
    ) : LocalToolAction()

    data class SaveQuickNote(
        val text: String,
    ) : LocalToolAction()

    data class SetReminder(
        val message: String,
        val triggerAtMillis: Long,
    ) : LocalToolAction()

    data class OpenApp(
        val appName: String,
        val packageHint: String?,
    ) : LocalToolAction()

    fun summaryLabel(): String = when (this) {
        is SetAlarm -> {
            val timeText = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
            if (label.isNotBlank()) "Set alarm for $timeText — $label" else "Set alarm for $timeText"
        }
        is SetTimer -> {
            val durationText = formatDuration(durationSeconds)
            if (label.isNotBlank()) "Set timer for $durationText — $label" else "Set timer for $durationText"
        }
        is CreateCalendarEvent -> {
            val whenText = startTimeMillis?.let { millis ->
                val formatter = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.getDefault())
                Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
            }
            if (whenText != null) {
                "Add calendar event: $title ($whenText)"
            } else {
                "Add calendar event: $title"
            }
        }
        is SaveQuickNote -> "Save quick note: \"$text\""
        is SetReminder -> {
            val formatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())
            val whenText = Instant.ofEpochMilli(triggerAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(formatter)
            "Set reminder: \"$message\" ($whenText)"
        }
        is OpenApp -> "Open $appName"
    }

    companion object {
        internal fun formatDuration(totalSeconds: Int): String {
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            val parts = buildList {
                if (hours > 0) add(if (hours == 1) "1 hour" else "$hours hours")
                if (minutes > 0) add(if (minutes == 1) "1 minute" else "$minutes minutes")
                if (seconds > 0) add(if (seconds == 1) "1 second" else "$seconds seconds")
            }
            return if (parts.isEmpty()) "0 seconds" else parts.joinToString(" ")
        }
    }
}

object LocalToolParser {
    private val leadingPolitePrefix = Regex(
        "^(?:hey\\s+iris[,\\s]+)?(?:please\\s+|can\\s+you\\s+|could\\s+you\\s+)?",
        RegexOption.IGNORE_CASE,
    )

    private val alarmPrefix = Regex(
        "^(?:set(?:\\s+an?)?\\s+alarm|add(?:\\s+an?)?\\s+alarm|create(?:\\s+an?)?\\s+alarm|alarm|wake\\s+me(?:\\s+up)?)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val timerPrefix = Regex(
        "^(?:set(?:\\s+a)?\\s+(?:countdown\\s+)?timer|start(?:\\s+a)?\\s+timer|timer|countdown)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val compactTimerPrefix = Regex(
        "^(?:set|start)\\s+(?:a\\s+)?(.+?)\\s+timer\\b(.*)$",
        RegexOption.IGNORE_CASE,
    )

    private val calendarPrefix = Regex(
        "^(?:add|create|schedule|make|put)(?:\\s+a)?\\s+(?:calendar\\s+)?event\\b",
        RegexOption.IGNORE_CASE,
    )

    private val putOnCalendarRegex = Regex(
        "^put\\s+(.+?)\\s+on\\s+(?:my\\s+)?calendar\\b(.*)$",
        RegexOption.IGNORE_CASE,
    )

    private val notePrefix = Regex(
        "^(?:save(?:\\s+a)?\\s+(?:quick\\s+)?note|take(?:\\s+a)?\\s+(?:quick\\s+)?note|add(?:\\s+a)?\\s+(?:quick\\s+)?note|quick\\s+note|note\\s+to\\s+self)\\s*[:\\-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val rememberPrefix = Regex(
        "^remember\\s+to\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val remindInRegex = Regex(
        "^remind\\s+me\\s+in\\s+(.+?)\\s+to\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val remindAtRegex = Regex(
        "^remind\\s+me\\s+(?:(today|tomorrow)\\s+)?at\\s+(\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?)\\s*(?:(today|tomorrow)\\s+)?to\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val remindToInRegex = Regex(
        "^remind\\s+me\\s+to\\s+(.+?)\\s+in\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val remindToAtRegex = Regex(
        "^remind\\s+me\\s+to\\s+(.+?)\\s+(?:(today|tomorrow)\\s+)?at\\s+(\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?)(?:\\s+(today|tomorrow))?[.!?]*$",
        RegexOption.IGNORE_CASE,
    )

    private val openAppPrefix = Regex(
        "^(?:open|launch|start)\\s+(?:the\\s+)?([a-z0-9\\s\\-]+?)(?:\\s+app)?[.!?]*$",
        RegexOption.IGNORE_CASE,
    )

    private val timeRegex = Regex(
        "(?:\\b(?:at|for)\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?(?=\\s|$|[,.!?])",
        RegexOption.IGNORE_CASE,
    )

    private val durationUnitRegex = Regex(
        "(\\d+)\\s*[-\\s]?(hours?|hrs?|hr|h|minutes?|mins?|min|m|seconds?|secs?|sec|s)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val labelConnectorRegex = Regex(
        "^\\s*(?:called|named|labelled|labeled|for|about)\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val knownApps = mapOf(
        "wattlewrite" to ("WattleWrite" to "au.wattlewrite.app"),
        "fileworks" to ("FileWorks" to "au.fileworks.app"),
        "cinevault" to ("CineVault" to "au.cinevault.app"),
        "clock" to ("Clock" to "com.google.android.deskclock"),
        "calendar" to ("Calendar" to "com.google.android.calendar"),
        "settings" to ("Settings" to "com.android.settings"),
    )

    fun parse(
        input: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): LocalToolAction? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val normalised = leadingPolitePrefix.replace(trimmed, "").trim()
        if (normalised.isEmpty()) return null

        // Avoid triggering tools on questions like "How do alarms work?" or "What time is my alarm?"
        if (trimmed.endsWith("?") && !trimmed.lowercase(Locale.ROOT).startsWith("can you") &&
            !trimmed.lowercase(Locale.ROOT).startsWith("could you")
        ) {
            return null
        }

        parseReminder(normalised, nowMillis)?.let { return it }
        parseAlarm(normalised)?.let { return it }
        parseTimer(normalised)?.let { return it }
        parseCalendarEvent(normalised, nowMillis)?.let { return it }
        parseQuickNote(normalised)?.let { return it }
        parseOpenApp(normalised)?.let { return it }

        return null
    }

    private fun parseAlarm(text: String): LocalToolAction.SetAlarm? {
        val prefixMatch = alarmPrefix.find(text) ?: return null
        val remainder = text.substring(prefixMatch.range.last + 1).trim()
        if (remainder.isEmpty()) return null

        val timeMatch = timeRegex.find(remainder) ?: return null
        val parsedTime = extractTime(timeMatch) ?: return null

        val afterTime = remainder.substring(timeMatch.range.last + 1).trim()
        val label = extractLabel(afterTime)

        return LocalToolAction.SetAlarm(
            hour = parsedTime.hour,
            minute = parsedTime.minute,
            label = label,
        )
    }

    private fun parseTimer(text: String): LocalToolAction.SetTimer? {
        val compactMatch = compactTimerPrefix.find(text)
        if (compactMatch != null) {
            val durationPart = compactMatch.groupValues[1]
            val trailingPart = compactMatch.groupValues[2].trim()
            val durationSeconds = sumDurationSeconds(durationPart)
            if (durationSeconds > 0) {
                return LocalToolAction.SetTimer(
                    durationSeconds = durationSeconds,
                    label = extractLabel(trailingPart),
                )
            }
        }

        val prefixMatch = timerPrefix.find(text) ?: return null
        val remainder = text.substring(prefixMatch.range.last + 1).trim()
            .removePrefix("for ")
            .trim()
        if (remainder.isEmpty()) return null

        val matches = durationUnitRegex.findAll(remainder).toList()
        if (matches.isEmpty()) return null

        var totalSeconds = 0
        var lastEnd = -1
        for (match in matches) {
            val amount = match.groupValues[1].toIntOrNull() ?: continue
            val unit = match.groupValues[2].lowercase(Locale.ROOT)
            val multiplier = when {
                unit.startsWith("h") -> 3600
                unit.startsWith("m") -> 60
                unit.startsWith("s") -> 1
                else -> 0
            }
            if (multiplier > 0) {
                totalSeconds += amount * multiplier
                lastEnd = match.range.last + 1
            }
        }
        if (totalSeconds <= 0 || lastEnd < 0) return null

        val trailing = remainder.substring(lastEnd).trim()
        val label = extractLabel(trailing)

        return LocalToolAction.SetTimer(
            durationSeconds = totalSeconds,
            label = label,
        )
    }

    private fun parseCalendarEvent(
        text: String,
        nowMillis: Long,
    ): LocalToolAction.CreateCalendarEvent? {
        var body: String? = null
        val prefixMatch = calendarPrefix.find(text)
        if (prefixMatch != null) {
            body = text.substring(prefixMatch.range.last + 1).trim()
                .removePrefix(":")
                .removePrefix("-")
                .trim()
        } else {
            val putMatch = putOnCalendarRegex.find(text)
            if (putMatch != null) {
                body = "${putMatch.groupValues[1].trim()} ${putMatch.groupValues[2].trim()}".trim()
            }
        }
        if (body.isNullOrBlank()) return null

        val zone = ZoneId.systemDefault()
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        var targetDate: LocalDate? = null
        var workingTitle = body

        val tomorrowRegex = Regex("\\btomorrow\\b", RegexOption.IGNORE_CASE)
        val todayRegex = Regex("\\btoday\\b", RegexOption.IGNORE_CASE)
        when {
            tomorrowRegex.containsMatchIn(workingTitle) -> {
                targetDate = nowZdt.toLocalDate().plusDays(1)
                workingTitle = tomorrowRegex.replace(workingTitle, " ")
            }
            todayRegex.containsMatchIn(workingTitle) -> {
                targetDate = nowZdt.toLocalDate()
                workingTitle = todayRegex.replace(workingTitle, " ")
            }
        }

        val explicitTimeMatch = Regex(
            "(?:\\bat\\s+)(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?(?=\\s|$|[,.!?])",
            RegexOption.IGNORE_CASE,
        ).find(workingTitle)

        var parsedTime: LocalTime? = null
        if (explicitTimeMatch != null) {
            parsedTime = extractTime(explicitTimeMatch)
            if (parsedTime != null) {
                workingTitle = workingTitle.removeRange(explicitTimeMatch.range)
            }
        }

        val startTimeMillis = when {
            targetDate != null && parsedTime != null ->
                ZonedDateTime.of(targetDate, parsedTime, zone).toInstant().toEpochMilli()
            targetDate != null ->
                ZonedDateTime.of(targetDate, LocalTime.of(9, 0), zone).toInstant().toEpochMilli()
            parsedTime != null ->
                ZonedDateTime.of(nowZdt.toLocalDate(), parsedTime, zone).toInstant().toEpochMilli()
            else -> null
        }

        val cleanedTitle = workingTitle
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim(',', '.', '-', ':')
            .trim()
        if (cleanedTitle.isEmpty()) return null

        return LocalToolAction.CreateCalendarEvent(
            title = cleanedTitle,
            startTimeMillis = startTimeMillis,
            description = "",
        )
    }

    private fun parseReminder(
        text: String,
        nowMillis: Long,
    ): LocalToolAction.SetReminder? {
        remindInRegex.find(text)?.let { match ->
            val durationSeconds = sumDurationSeconds(match.groupValues[1])
            val message = cleanReminderMessage(match.groupValues[2])
            if (durationSeconds > 0 && message.isNotEmpty()) {
                return LocalToolAction.SetReminder(
                    message = message,
                    triggerAtMillis = nowMillis + durationSeconds * 1000L,
                )
            }
        }

        remindToInRegex.find(text)?.let { match ->
            val message = cleanReminderMessage(match.groupValues[1])
            val durationSeconds = sumDurationSeconds(match.groupValues[2])
            if (durationSeconds > 0 && message.isNotEmpty()) {
                return LocalToolAction.SetReminder(
                    message = message,
                    triggerAtMillis = nowMillis + durationSeconds * 1000L,
                )
            }
        }

        remindAtRegex.find(text)?.let { match ->
            val dayHint = match.groupValues[1].ifBlank { match.groupValues[3] }
            val timeStr = match.groupValues[2]
            val message = cleanReminderMessage(match.groupValues[4])
            val triggerMillis = resolveReminderTimeMillis(timeStr, dayHint, nowMillis)
            if (triggerMillis != null && message.isNotEmpty()) {
                return LocalToolAction.SetReminder(
                    message = message,
                    triggerAtMillis = triggerMillis,
                )
            }
        }

        remindToAtRegex.find(text)?.let { match ->
            val message = cleanReminderMessage(match.groupValues[1])
            val dayHint = match.groupValues[2].ifBlank { match.groupValues[4] }
            val timeStr = match.groupValues[3]
            val triggerMillis = resolveReminderTimeMillis(timeStr, dayHint, nowMillis)
            if (triggerMillis != null && message.isNotEmpty()) {
                return LocalToolAction.SetReminder(
                    message = message,
                    triggerAtMillis = triggerMillis,
                )
            }
        }

        return null
    }

    private fun resolveReminderTimeMillis(
        timeStr: String,
        dayHint: String,
        nowMillis: Long,
    ): Long? {
        val timeMatch = timeRegex.find(timeStr.trim()) ?: return null
        val parsedTime = extractTime(timeMatch) ?: return null
        val zone = ZoneId.systemDefault()
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val baseDate = when (dayHint.lowercase(Locale.ROOT)) {
            "tomorrow" -> nowZdt.toLocalDate().plusDays(1)
            "today" -> nowZdt.toLocalDate()
            else -> {
                val candidate = ZonedDateTime.of(nowZdt.toLocalDate(), parsedTime, zone)
                if (candidate.toInstant().toEpochMilli() <= nowMillis) {
                    nowZdt.toLocalDate().plusDays(1)
                } else {
                    nowZdt.toLocalDate()
                }
            }
        }
        return ZonedDateTime.of(baseDate, parsedTime, zone).toInstant().toEpochMilli()
    }

    private fun cleanReminderMessage(raw: String): String =
        raw.trim().trimEnd('.', '!', '?').trim()

    private fun parseQuickNote(text: String): LocalToolAction.SaveQuickNote? {
        val noteMatch = notePrefix.find(text)
        if (noteMatch != null) {
            val noteText = noteMatch.groupValues[1].trim()
            if (noteText.isNotEmpty()) {
                return LocalToolAction.SaveQuickNote(text = noteText)
            }
        }
        val rememberMatch = rememberPrefix.find(text)
        if (rememberMatch != null) {
            val noteText = rememberMatch.groupValues[1].trim()
            if (noteText.isNotEmpty()) {
                return LocalToolAction.SaveQuickNote(text = noteText)
            }
        }
        return null
    }

    private fun parseOpenApp(text: String): LocalToolAction.OpenApp? {
        val match = openAppPrefix.find(text) ?: return null
        val rawName = match.groupValues[1].trim()
        if (rawName.isEmpty()) return null
        val key = rawName.lowercase(Locale.ROOT).replace(Regex("[\\s\\-_]+"), "")
        val known = knownApps[key] ?: return null
        return LocalToolAction.OpenApp(
            appName = known.first,
            packageHint = known.second,
        )
    }

    private fun sumDurationSeconds(text: String): Int {
        var total = 0
        for (match in durationUnitRegex.findAll(text)) {
            val amount = match.groupValues[1].toIntOrNull() ?: continue
            val unit = match.groupValues[2].lowercase(Locale.ROOT)
            val multiplier = when {
                unit.startsWith("h") -> 3600
                unit.startsWith("m") -> 60
                unit.startsWith("s") -> 1
                else -> 0
            }
            total += amount * multiplier
        }
        return total
    }

    private fun extractTime(match: MatchResult): LocalTime? {
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val rawMinute = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        val meridiem = match.groupValues[3].lowercase(Locale.ROOT).replace(".", "")

        if (rawMinute !in 0..59) return null
        val hour24 = when {
            meridiem == "am" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 0 else rawHour
            }
            meridiem == "pm" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 12 else rawHour + 12
            }
            else -> {
                if (rawHour !in 0..23) return null
                rawHour
            }
        }
        return LocalTime.of(hour24, rawMinute)
    }

    private fun extractLabel(trailing: String): String {
        if (trailing.isBlank()) return ""
        val match = labelConnectorRegex.find(trailing)
        val raw = (match?.groupValues?.get(1) ?: trailing)
            .trim()
            .trim('"', '\'', '.', ',', '!', '?')
            .trim()
        if (raw.isEmpty()) return ""
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }
}
