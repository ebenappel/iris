package au.iris.local.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import au.iris.local.MainActivity
import au.iris.local.R

/**
 * Calm 4x1 home-screen quick-launch widget for Mic dictation, Saved Notes & Reminders, and Grounding.
 */
class IrisQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val REQUEST_MIC = 4001
        private const val REQUEST_NOTE = 4002
        private const val REQUEST_GROUNDING = 4003

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_iris_quick).apply {
                setOnClickPendingIntent(
                    R.id.widget_btn_mic,
                    buildActionPendingIntent(context, MainActivity.ACTION_DICTATE, REQUEST_MIC),
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_note,
                    buildActionPendingIntent(context, MainActivity.ACTION_NOTES, REQUEST_NOTE),
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_grounding,
                    buildActionPendingIntent(context, MainActivity.ACTION_GROUNDING, REQUEST_GROUNDING),
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_QUICK_ACTION, action)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
