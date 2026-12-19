package au.iris.local.tools

import kotlin.math.abs

/** Pure helpers (JVM-testable) for the reminder edit dialog. */
object ReminderEditing {
    private const val MINUTE_MS = 60_000L

    val SHIFT_STEPS_MINUTES: List<Long> = listOf(-60L, -15L, 15L, 60L, 1440L)

    fun shift(currentMillis: Long, deltaMinutes: Long): Long = currentMillis + deltaMinutes * MINUTE_MS

    /** Starts from the saved time when it is still ahead, otherwise one hour from now. */
    fun startingPoint(triggerAtMillis: Long, nowMillis: Long): Long =
        if (triggerAtMillis > nowMillis) triggerAtMillis else nowMillis + 60L * MINUTE_MS

    fun isValid(message: String, triggerAtMillis: Long, nowMillis: Long): Boolean =
        message.isNotBlank() && triggerAtMillis > nowMillis

    fun stepLabel(deltaMinutes: Long): String {
        val size = abs(deltaMinutes)
        val unit = when {
            size % 1440L == 0L -> "${size / 1440L} day"
            size % 60L == 0L -> "${size / 60L} hour"
            else -> "$size min"
        }
        val direction = if (deltaMinutes < 0) "earlier" else "later"
        return "$unit $direction"
    }
}
