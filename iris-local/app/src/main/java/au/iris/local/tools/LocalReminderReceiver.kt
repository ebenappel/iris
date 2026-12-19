package au.iris.local.tools

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import au.iris.local.MainActivity
import au.iris.local.R

/**
 * Receives offline reminder alarms from [AlarmManager] and posts a calm local notification.
 */
class LocalReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID).orEmpty()
        val message = intent.getStringExtra(EXTRA_REMINDER_MESSAGE)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return

        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_QUICK_ACTION, MainActivity.ACTION_NOTES)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Iris Local Reminder")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(reminderId.hashCode(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "iris_local_reminders"
        const val CHANNEL_NAME = "Iris Local Reminders"
        const val EXTRA_REMINDER_ID = "iris_reminder_id"
        const val EXTRA_REMINDER_MESSAGE = "iris_reminder_message"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = "Calm offline reminders scheduled with Iris Local."
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        /** True when Iris may post notifications (runtime permission granted and not switched off). */
        fun notificationsAllowed(context: Context): Boolean {
            val appContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }

        /** True when Android lets Iris set exact alarms (Alarms & reminders access). */
        fun canScheduleExactAlarms(context: Context): Boolean {
            val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return false
            return canScheduleExact(alarmManager)
        }

        /**
         * Arms the alarm. Uses an exact alarm when Android allows it and falls back to an inexact
         * one otherwise, and reports which was used so callers can tell the user.
         */
        fun schedule(context: Context, reminder: LocalReminder): ScheduleMode {
            val appContext = context.applicationContext
            ensureChannel(appContext)
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return ScheduleMode.UNAVAILABLE
            val pendingIntent = buildPendingIntent(appContext, reminder.id, reminder.message)
            if (canScheduleExact(alarmManager)) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerAtMillis,
                        pendingIntent,
                    )
                    return ScheduleMode.EXACT
                } catch (_: SecurityException) {
                    // Access was revoked between the check and the call; use the inexact fallback.
                }
            }
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerAtMillis,
                pendingIntent,
            )
            return ScheduleMode.INEXACT
        }

        fun cancel(context: Context, reminderId: String) {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildPendingIntent(appContext, reminderId, "")
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        private fun canScheduleExact(alarmManager: AlarmManager): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

        private fun buildPendingIntent(
            context: Context,
            reminderId: String,
            message: String,
        ): PendingIntent {
            val intent = Intent(context, LocalReminderReceiver::class.java).apply {
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_REMINDER_MESSAGE, message)
            }
            return PendingIntent.getBroadcast(
                context,
                reminderId.hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
