package au.iris.local.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import au.iris.local.system.SamsungBatteryGuide
import au.iris.local.system.reminderReadinessMessage

/**
 * One calm card: are notifications and exact reminder timing allowed, with one button per fix,
 * plus a collapsed Samsung battery guide. Re-checks every time the user returns to the app.
 */
@Composable
fun ReliabilityChecksCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var showBattery by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey += 1
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    val notificationsOn = remember(refreshKey) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val exactAllowed = remember(refreshKey) { canUseExactAlarms(context) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Reminder reliability",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = reminderReadinessMessage(notificationsOn, exactAllowed),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!notificationsOn) {
                Button(
                    onClick = { openNotificationSettings(context) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Turn on notifications")
                }
            }
            if (!exactAllowed) {
                Button(
                    onClick = { openExactAlarmSettings(context) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Allow exact reminders")
                }
            }
            OutlinedButton(
                onClick = { showBattery = !showBattery },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (showBattery) "Hide battery steps" else "Battery steps for Samsung")
            }
            if (showBattery) {
                Text(
                    text = SamsungBatteryGuide.TITLE,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(SamsungBatteryGuide.WHY, style = MaterialTheme.typography.bodySmall)
                SamsungBatteryGuide.STEPS.forEachIndexed { index, step ->
                    Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = SamsungBatteryGuide.MENU_NAMES_NOTE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { openAppInfo(context) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Open Iris app info")
                }
            }
        }
    }
}

private fun canUseExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
    return manager.canScheduleExactAlarms()
}

private fun startSettings(context: Context, intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure { openAppInfo(context) }
}

private fun openAppInfo(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    startSettings(context, intent)
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        )
        startSettings(context, intent)
    } else {
        openAppInfo(context)
    }
}
