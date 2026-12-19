package au.iris.local.tools

import android.content.Context

enum class ScheduleMode { EXACT, INEXACT, UNAVAILABLE, NOT_SAVED }

data class ReminderSaveOutcome(
    val reminder: LocalReminder?,
    val mode: ScheduleMode,
    val warning: String?,
)

/**
 * One place that saves a reminder and arms its alarm, so no path can save without scheduling.
 * [describeOutcome] and [renewalCheckInMessage] are pure and JVM-testable.
 */
object ReminderScheduling {

    fun addAndSchedule(
        context: Context,
        store: LocalReminderStore,
        message: String,
        triggerAtMillis: Long,
    ): ReminderSaveOutcome {
        val saved = store.add(message, triggerAtMillis)
            ?: return ReminderSaveOutcome(null, ScheduleMode.NOT_SAVED, describeOutcome(ScheduleMode.NOT_SAVED, true))
        val mode = LocalReminderReceiver.schedule(context, saved)
        val allowed = LocalReminderReceiver.notificationsAllowed(context)
        return ReminderSaveOutcome(saved, mode, describeOutcome(mode, allowed))
    }

    fun updateAndReschedule(
        context: Context,
        store: LocalReminderStore,
        id: String,
        newMessage: String,
        newTriggerAtMillis: Long,
    ): ReminderSaveOutcome {
        val updated = store.update(id, newMessage, newTriggerAtMillis)
            ?: return ReminderSaveOutcome(null, ScheduleMode.NOT_SAVED, describeOutcome(ScheduleMode.NOT_SAVED, true))
        LocalReminderReceiver.cancel(context, id)
        val mode = LocalReminderReceiver.schedule(context, updated)
        val allowed = LocalReminderReceiver.notificationsAllowed(context)
        return ReminderSaveOutcome(updated, mode, describeOutcome(mode, allowed))
    }

    /** Returns a plain warning when the reminder may not alert on time, or null when all is well. */
    fun describeOutcome(mode: ScheduleMode, notificationsAllowed: Boolean): String? = when {
        mode == ScheduleMode.NOT_SAVED ->
            "Could not save that reminder."
        !notificationsAllowed ->
            "Notifications are off for Iris, so this reminder cannot alert you. Turn them on in Settings."
        mode == ScheduleMode.UNAVAILABLE ->
            "Saved, but Android's alarm service was unavailable, so it may not alert you."
        mode == ScheduleMode.INEXACT ->
            "Saved. Android may deliver it a few minutes late. Allow Alarms & reminders for Iris for exact timing."
        else -> null
    }

    /** Renewal templates schedule a check-in a set number of days from now, not from the real expiry. */
    fun renewalCheckInMessage(baseMessage: String, daysAhead: Int): String {
        val days = daysAhead.coerceAtLeast(1)
        val unit = if (days == 1) "day" else "days"
        return "${baseMessage.trim()} (check-in set for $days $unit from now)"
    }
}
