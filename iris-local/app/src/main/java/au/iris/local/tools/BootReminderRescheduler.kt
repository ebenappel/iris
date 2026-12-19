package au.iris.local.tools

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-schedules pending offline reminders with [android.app.AlarmManager] after device reboot,
 * app update, or when Android grants or revokes exact-alarm access, since scheduled alarms are
 * cleared or cancelled across those events.
 */
class BootReminderRescheduler : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in RESCHEDULE_ACTIONS) {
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
        private val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )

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
