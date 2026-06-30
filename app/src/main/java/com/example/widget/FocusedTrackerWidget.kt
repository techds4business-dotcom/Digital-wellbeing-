package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.R
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.data.BlockedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class FocusedTrackerWidget : AppWidgetProvider() {

    private val widgetScope = CoroutineScope(Dispatchers.IO)

    companion object {
        const val ACTION_QUICK_LOCK = "com.example.widget.ACTION_QUICK_LOCK"
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH_TRACKER"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val database = AppDatabase.getDatabase(context)
        val repository = AppRepository(database.appDao())

        if (intent.action == ACTION_QUICK_LOCK) {
            widgetScope.launch {
                // Find first tracked app or create a mock Instagram rule to block instantly
                val blockedApps = repository.getAllBlockedApps()
                val targetApp = blockedApps.firstOrNull() ?: BlockedApp(
                    packageName = "com.instagram.android",
                    appName = "Instagram",
                    limitMinutes = 60
                )
                
                // Instantly block the app (set limit to 0 minutes for next 1 hour)
                val lockedApp = targetApp.copy(limitMinutes = 0, isStrict = true)
                repository.insertBlockedApp(lockedApp)

                // Refresh both widgets
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val trackerWidget = ComponentName(context, FocusedTrackerWidget::class.java)
                val monitorWidget = ComponentName(context, QuickMonitorWidget::class.java)
                
                updateAllWidgets(context, appWidgetManager, appWidgetManager.getAppWidgetIds(trackerWidget))
                
                // Broadcast to monitor widget to refresh too
                val refreshMonitor = Intent(context, QuickMonitorWidget::class.java).apply {
                    action = QuickMonitorWidget.ACTION_REFRESH
                }
                context.sendBroadcast(refreshMonitor)
            }
        } else if (intent.action == ACTION_REFRESH) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, FocusedTrackerWidget::class.java)
            updateAllWidgets(context, appWidgetManager, appWidgetManager.getAppWidgetIds(thisWidget))
        }
    }

    private fun updateAllWidgets(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        widgetScope.launch {
            val database = AppDatabase.getDatabase(context)
            val repository = AppRepository(database.appDao())
            
            val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val blockedApps = repository.getAllBlockedApps()
            
            // Choose the primary focused app (first from database, or fallback to Instagram)
            val focusedApp = blockedApps.firstOrNull() ?: BlockedApp(
                packageName = "com.instagram.android",
                appName = "Instagram",
                limitMinutes = 60
            )

            val usage = repository.getUsageForAppAndDate(focusedApp.packageName, todayDate)
            val usageMinutes = (usage?.usageSeconds ?: 0) / 60
            val remainingMinutes = (focusedApp.limitMinutes - usageMinutes).coerceAtLeast(0)

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_focused_tracker)

                // Populate app details
                views.setTextViewText(R.id.focused_app_name, focusedApp.appName)
                val remainingText = if (remainingMinutes == 0 && focusedApp.limitMinutes == 0) {
                    "LOCKED / BLOCKED"
                } else {
                    "${remainingMinutes}m remaining"
                }
                views.setTextViewText(R.id.focused_remaining_time, remainingText)

                // Set up the quick-lock click action
                val lockIntent = Intent(context, FocusedTrackerWidget::class.java).apply {
                    action = ACTION_QUICK_LOCK
                }
                val lockPendingIntent = PendingIntent.getBroadcast(
                    context, 102, lockIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_quick_lock, lockPendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
