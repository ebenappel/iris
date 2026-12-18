package au.iris.local.tools

import au.iris.local.companion.AutonomyActionKeys
import au.iris.local.companion.AutonomyTier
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

    data class SetTorch(
        val enabled: Boolean,
    ) : LocalToolAction()

    data class SetDoNotDisturb(
        val enabled: Boolean,
    ) : LocalToolAction()

    data class SetMediaVolume(
        val levelPercent: Int,
    ) : LocalToolAction()

    data class SetScreenBrightness(
        val levelPercent: Int,
    ) : LocalToolAction()

    data class DialPhone(
        val phoneNumber: String,
        val displayLabel: String = phoneNumber,
    ) : LocalToolAction()

    data class NavigateMaps(
        val destination: String,
    ) : LocalToolAction()

    data object ShowActivityLog : LocalToolAction()

    fun autonomyTier(): AutonomyTier = when (this) {
        is SetTorch,
        is SetMediaVolume,
        is SetScreenBrightness,
        ShowActivityLog -> AutonomyTier.TIER_A_AUTO
        is SetDoNotDisturb,
        is NavigateMaps,
        is SetAlarm,
        is SetTimer,
        is CreateCalendarEvent,
        is SaveQuickNote,
        is SetReminder,
        is OpenApp -> AutonomyTier.TIER_B_CONFIRM_OR_ALWAYS
        is DialPhone -> AutonomyTier.TIER_C_ALWAYS_CONFIRM
    }

    fun autonomyKey(): String = when (this) {
        is SetTorch -> AutonomyActionKeys.DEVICE_TORCH
        is SetDoNotDisturb -> AutonomyActionKeys.DEVICE_DND
        is SetMediaVolume -> AutonomyActionKeys.DEVICE_VOLUME
        is SetScreenBrightness -> AutonomyActionKeys.DEVICE_BRIGHTNESS
        is DialPhone -> AutonomyActionKeys.DEVICE_DIAL
        is NavigateMaps -> AutonomyActionKeys.DEVICE_MAPS
        ShowActivityLog -> AutonomyActionKeys.ACTIVITY_LOG
        is SetAlarm -> AutonomyActionKeys.LOCAL_ALARM
        is SetTimer -> AutonomyActionKeys.LOCAL_TIMER
        is CreateCalendarEvent -> AutonomyActionKeys.LOCAL_CALENDAR
        is SaveQuickNote -> AutonomyActionKeys.LOCAL_NOTE
        is SetReminder -> AutonomyActionKeys.LOCAL_REMINDER
        is OpenApp -> AutonomyActionKeys.LOCAL_OPEN_APP
    }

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
        is SetTorch -> if (enabled) "Turn on torch" else "Turn off torch"
        is SetDoNotDisturb -> if (enabled) "Turn on Do Not Disturb" else "Turn off Do Not Disturb"
        is SetMediaVolume -> if (levelPercent == 0) "Mute media volume" else "Set media volume to $levelPercent%"
        is SetScreenBrightness -> "Set screen brightness to $levelPercent%"
        is DialPhone -> "Pre-fill phone dialler with $displayLabel"
        is NavigateMaps -> "Navigate to $destination"
        ShowActivityLog -> "Open Activity Log"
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

        // Check activity log query before general question guard
        parseActivityLogQuery(normalised)?.let { return it }

        // Avoid triggering tools on questions like "How do alarms work?" or "What time is my alarm?"
        if (trimmed.endsWith("?") && !trimmed.lowercase(Locale.ROOT).startsWith("can you") &&
            !trimmed.lowercase(Locale.ROOT).startsWith("could you")
        ) {
            return null
        }

        parseTorch(normalised)?.let { return it }
        parseDoNotDisturb(normalised)?.let { return it }
        parseMediaVolume(normalised)?.let { return it }
        parseScreenBrightness(normalised)?.let { return it }
        parseDialPhone(normalised)?.let { return it }
        parseNavigateMaps(normalised)?.let { return it }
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

    private fun parseActivityLogQuery(text: String): LocalToolAction.ShowActivityLog? {
        val cleaned = text.lowercase(Locale.ROOT).trim('?', '.', '!', ' ')
        val isMatch = cleaned == "what did you just do" ||
            cleaned == "what did you do" ||
            cleaned == "show activity log" ||
            cleaned == "open activity log" ||
            cleaned == "activity log"
        return if (isMatch) LocalToolAction.ShowActivityLog else null
    }

    private fun parseTorch(text: String): LocalToolAction.SetTorch? {
        val lower = text.lowercase(Locale.ROOT).trim('.', '!', ' ')
        if (!lower.contains("torch") && !lower.contains("flashlight")) return null
        return when {
            Regex("\\b(on|enable|activate|start)\\b").containsMatchIn(lower) ->
                LocalToolAction.SetTorch(enabled = true)
            Regex("\\b(off|disable|deactivate|stop)\\b").containsMatchIn(lower) ->
                LocalToolAction.SetTorch(enabled = false)
            else -> null
        }
    }

    private fun parseDoNotDisturb(text: String): LocalToolAction.SetDoNotDisturb? {
        val lower = text.lowercase(Locale.ROOT).trim('.', '!', ' ')
        if (!lower.contains("do not disturb") && !Regex("\\bdnd\\b").containsMatchIn(lower)) {
            return null
        }
        return when {
            Regex("\\b(on|enable|activate|start)\\b").containsMatchIn(lower) ->
                LocalToolAction.SetDoNotDisturb(enabled = true)
            Regex("\\b(off|disable|deactivate|stop)\\b").containsMatchIn(lower) ->
                LocalToolAction.SetDoNotDisturb(enabled = false)
            else -> null
        }
    }

    private fun parseMediaVolume(text: String): LocalToolAction.SetMediaVolume? {
        val lower = text.lowercase(Locale.ROOT).trim('.', '!', ' ')
        if (Regex("^mute(?:\\s+(?:the\\s+)?(?:media\\s+)?volume)?$").matches(lower)) {
            return LocalToolAction.SetMediaVolume(levelPercent = 0)
        }
        if (!lower.contains("volume")) return null
        if (lower.contains("mute") || lower.contains("silent")) {
            return LocalToolAction.SetMediaVolume(levelPercent = 0)
        }
        val percentMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: return null
            return LocalToolAction.SetMediaVolume(levelPercent = pct)
        }
        return when {
            lower.contains("quiet") || lower.contains("low") || lower.contains("down") ->
                LocalToolAction.SetMediaVolume(levelPercent = 25)
            lower.contains("medium") || lower.contains("half") ->
                LocalToolAction.SetMediaVolume(levelPercent = 50)
            lower.contains("loud") || lower.contains("max") || lower.contains("full") || lower.contains("up") ->
                LocalToolAction.SetMediaVolume(levelPercent = 85)
            else -> null
        }
    }

    private fun parseScreenBrightness(text: String): LocalToolAction.SetScreenBrightness? {
        val lower = text.lowercase(Locale.ROOT).trim('.', '!', ' ')
        if (Regex("^(?:dim|lower)\\s+(?:the\\s+)?screen$").matches(lower)) {
            return LocalToolAction.SetScreenBrightness(levelPercent = 20)
        }
        if (Regex("^(?:brighten|raise)\\s+(?:the\\s+)?screen$").matches(lower)) {
            return LocalToolAction.SetScreenBrightness(levelPercent = 85)
        }
        if (!lower.contains("brightness") && !lower.contains("screen")) return null
        val percentMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toIntOrNull()?.coerceIn(5, 100) ?: return null
            return LocalToolAction.SetScreenBrightness(levelPercent = pct)
        }
        return when {
            lower.contains("dim") || lower.contains("low") ->
                LocalToolAction.SetScreenBrightness(levelPercent = 20)
            lower.contains("bright") || lower.contains("high") || lower.contains("max") ->
                LocalToolAction.SetScreenBrightness(levelPercent = 85)
            else -> null
        }
    }

    private fun parseDialPhone(text: String): LocalToolAction.DialPhone? {
        val match = Regex(
            "^(?:call|dial|phone|ring)\\s+([+0-9][0-9\\s\\-()*#]{2,})$",
            RegexOption.IGNORE_CASE,
        ).find(text.trim().trimEnd('.', '!', '?')) ?: return null
        val display = match.groupValues[1].trim()
        val sanitised = DeviceControlExecutor.sanitisePhoneNumber(display)
        if (sanitised.length < 3) return null
        return LocalToolAction.DialPhone(
            phoneNumber = sanitised,
            displayLabel = display,
        )
    }

    private fun parseNavigateMaps(text: String): LocalToolAction.NavigateMaps? {
        val match = Regex(
            "^(?:navigate(?:\\s+to)?|directions\\s+to|take\\s+me\\s+to|route\\s+to)\\s+(.+)$",
            RegexOption.IGNORE_CASE,
        ).find(text.trim().trimEnd('.', '!', '?')) ?: return null
        val destination = match.groupValues[1].trim()
        if (destination.isEmpty()) return null
        return LocalToolAction.NavigateMaps(destination = destination)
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
