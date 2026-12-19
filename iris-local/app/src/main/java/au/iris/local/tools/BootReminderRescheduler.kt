package au.iris.local.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import au.iris.local.memory.NightlyBackupScheduler

private val REARM_ACTIONS = setOf(
    "android.intent.action.BOOT_COMPLETED",
    "android.intent.action.MY_PACKAGE_REPLACED",
    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
    "android.intent.action.TIME_SET",
    "android.intent.action.TIMEZONE_CHANGED",
)

/** Pure helper (JVM-testable): true for the events after which alarms must be set again. */
fun isRearmAction(action: String?): Boolean = action != null && action in REARM_ACTIONS

/**
 * Re-schedules pending offline reminders and the nightly backup alarm after device reboot,
 * app update, a clock or time-zone change, or when Android grants or revokes exact-alarm access,
 * since scheduled alarms are cleared, cancelled or shifted across those events.
 */
class BootReminderRescheduler : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (!isRearmAction(action)) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        Thread({
            try {
                try {
                    val reminders = LocalReminderStore(appContext).loadAll()
                    val eligible = filterRemindersToReschedule(
                        reminders = reminders,
                        nowMillis = System.currentTimeMillis(),
                    )
                    for (reminder in eligible) {
                        LocalReminderReceiver.schedule(appContext, reminder)
                    }
                } catch (_: Throwable) {
                    // Best-effort reschedule; never crash system broadcast handling.
                }
                try {
                    if (NightlyBackupScheduler.isEnabled(appContext)) {
                        NightlyBackupScheduler.scheduleDaily(appContext)
                    }
                } catch (_: Throwable) {
                    // Best-effort re-arm of the nightly backup alarm.
                }
            } finally {
                pendingResult.finish()
            }
        }, "iris-boot-reminder-rescheduler").start()
    }

    companion object {
        /**
         * Returns only reminders that are not marked done and whose trigger time is still in the future.
         */
        fun filterRemindersToReschedule(
            reminders: List<LocalReminder>,
            nowMillis: Long,
        ): List<LocalReminder> = reminders.filter { reminder ->
            !reminder.isDone && reminder.triggerAtMillis > nowMillis
        }
    }
}
