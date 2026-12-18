package au.iris.local.companion

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import au.iris.local.MainActivity
import au.iris.local.R
import au.iris.local.security.SecurePrefs

private const val WATCH_CHANNEL_ID = "iris_watch_quick_actions"
private const val WATCH_CHANNEL_NAME = "Galaxy Watch Quick Actions"
private const val WATCH_NOTIFICATION_ID = 12042

object WatchQuickActionConstants {
    const val ACTION_TOGGLE_BEDTIME = "au.iris.local.action.WATCH_TOGGLE_BEDTIME"
    const val ACTION_TOGGLE_PAUSE = "au.iris.local.action.WATCH_TOGGLE_PAUSE"
    const val ACTION_READ_BRIEFING = "au.iris.local.action.WATCH_READ_BRIEFING"
}

/**
 * Handles 1-tap actions tapped from the persistent Galaxy Watch Ultra companion card.
 */
class WatchQuickActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val prefs = SecurePrefs(appContext)
        val logStore = ActivityLogStore(appContext)
        val current = prefs.loadPreferences()

        when (intent.action) {
            WatchQuickActionConstants.ACTION_TOGGLE_BEDTIME -> {
                val nextBedtime = !current.lowEnergyMode
                prefs.saveLowEnergyMode(nextBedtime)
                logStore.record(
                    actionTitle = "Watch Bedtime Mode",
                    plainDetail = if (nextBedtime) {
                        "Bedtime Mode turned on from Galaxy Watch"
                    } else {
                        "Bedtime Mode turned off from Galaxy Watch"
                    },
                    tierLabel = "Watch Companion",
                    status = "Applied",
                )
                if (prefs.loadPreferences().watchQuickActionsEnabled) {
                    postWatchQuickActionNotification(appContext)
                }
            }

            WatchQuickActionConstants.ACTION_TOGGLE_PAUSE -> {
                val nextPaused = !current.irisPaused
                prefs.saveIrisPaused(nextPaused)
                logStore.record(
                    actionTitle = "Watch Pause / Resume",
                    plainDetail = if (nextPaused) {
                        "Iris paused from Galaxy Watch"
                    } else {
                        "Iris resumed from Galaxy Watch"
                    },
                    tierLabel = "Watch Companion",
                    status = "Applied",
                )
                requestPauseTileRefresh(appContext)
                if (prefs.loadPreferences().watchQuickActionsEnabled) {
                    postWatchQuickActionNotification(appContext)
                }
            }

            WatchQuickActionConstants.ACTION_READ_BRIEFING -> {
                val openIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_QUICK_ACTION, MainActivity.ACTION_BRIEFING)
                }
                runCatching { appContext.startActivity(openIntent) }
            }
        }
    }
}

/**
 * Android Quick Settings tile for 1-tap Pause / Resume Iris from the notification shade.
 */
class IrisPauseTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val prefs = SecurePrefs(applicationContext)
        val nextPaused = !prefs.loadPreferences().irisPaused
        prefs.saveIrisPaused(nextPaused)
        ActivityLogStore(applicationContext).record(
            actionTitle = "Quick Settings Tile",
            plainDetail = if (nextPaused) {
                "Iris paused from Quick Settings tile"
            } else {
                "Iris resumed from Quick Settings tile"
            },
            tierLabel = "Companion Control",
            status = "Applied",
        )
        syncTileState()
        if (prefs.loadPreferences().watchQuickActionsEnabled) {
            postWatchQuickActionNotification(applicationContext)
        }
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val paused = SecurePrefs(applicationContext).loadPreferences().irisPaused
        tile.state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = if (paused) "Iris Paused" else "Iris Active"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (paused) "Tap to resume" else "Tap to pause"
        }
        tile.updateTile()
    }
}

fun requestPauseTileRefresh(context: Context) {
    runCatching {
        TileService.requestListeningState(
            context.applicationContext,
            ComponentName(context.applicationContext, IrisPauseTileService::class.java),
        )
    }
}

fun ensureWatchQuickActionChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(WATCH_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                WATCH_CHANNEL_ID,
                WATCH_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Calm wrist quick-action card for Galaxy Watch Ultra."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}

fun postWatchQuickActionNotification(context: Context) {
    val appContext = context.applicationContext
    ensureWatchQuickActionChannel(appContext)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }

    val prefs = SecurePrefs(appContext).loadPreferences()
    val bedtimeLabel = if (prefs.lowEnergyMode) "Exit Bedtime" else "Bedtime Mode"
    val pauseLabel = if (prefs.irisPaused) "Resume Iris" else "Pause Iris"

    val openAppPendingIntent = PendingIntent.getActivity(
        appContext,
        100,
        Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val bedtimePendingIntent = PendingIntent.getBroadcast(
        appContext,
        101,
        Intent(appContext, WatchQuickActionReceiver::class.java).apply {
            action = WatchQuickActionConstants.ACTION_TOGGLE_BEDTIME
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val pausePendingIntent = PendingIntent.getBroadcast(
        appContext,
        102,
        Intent(appContext, WatchQuickActionReceiver::class.java).apply {
            action = WatchQuickActionConstants.ACTION_TOGGLE_PAUSE
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val briefingPendingIntent = PendingIntent.getActivity(
        appContext,
        103,
        Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_QUICK_ACTION, MainActivity.ACTION_BRIEFING)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val bedtimeAction = NotificationCompat.Action.Builder(
        R.drawable.ic_launcher,
        bedtimeLabel,
        bedtimePendingIntent,
    ).build()

    val pauseAction = NotificationCompat.Action.Builder(
        R.drawable.ic_launcher,
        pauseLabel,
        pausePendingIntent,
    ).build()

    val briefingAction = NotificationCompat.Action.Builder(
        R.drawable.ic_launcher,
        "Read Daily Briefing",
        briefingPendingIntent,
    ).build()

    val statusLine = buildString {
        append(if (prefs.irisPaused) "Iris is paused" else "Iris is active")
        if (prefs.lowEnergyMode) append(" · Bedtime Mode on")
    }

    val wearableExtender = NotificationCompat.WearableExtender()
        .addAction(bedtimeAction)
        .addAction(pauseAction)
        .addAction(briefingAction)

    val notification = NotificationCompat.Builder(appContext, WATCH_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher)
        .setContentTitle("Iris Companion")
        .setContentText(statusLine)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(openAppPendingIntent)
        .addAction(bedtimeAction)
        .addAction(pauseAction)
        .addAction(briefingAction)
        .extend(wearableExtender)
        .build()

    runCatching {
        NotificationManagerCompat.from(appContext).notify(WATCH_NOTIFICATION_ID, notification)
    }
}

fun cancelWatchQuickActionNotification(context: Context) {
    runCatching {
        NotificationManagerCompat.from(context.applicationContext).cancel(WATCH_NOTIFICATION_ID)
    }
}
