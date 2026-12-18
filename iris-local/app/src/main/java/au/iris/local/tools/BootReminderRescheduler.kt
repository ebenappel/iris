package au.iris.local.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-schedules pending offline reminders with [android.app.AlarmManager] after device reboot
 * or app update, since Android clears scheduled alarms across those events.
 */
class BootReminderRescheduler : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        Thread({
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
                // Best-effort reschedule on boot; never crash system broadcast handling.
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
