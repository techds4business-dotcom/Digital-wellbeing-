package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.AppDatabase
import com.example.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class QuickMonitorWidget : AppWidgetProvider() {

    private val widgetScope = CoroutineScope(Dispatchers.IO)

    companion object {
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH_MONITOR"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, QuickMonitorWidget::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            updateAllWidgets(context, appWidgetManager, appWidgetIds)
        }
    }

    private fun updateAllWidgets(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        widgetScope.launch {
            val database = AppDatabase.getDatabase(context)
            val repository = AppRepository(database.appDao())
            
            val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val usages = repository.getUsagesForDate(todayDate).sortedByDescending { it.usageSeconds }
            val blockedApps = repository.getAllBlockedApps()

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_quick_monitor)

                // Setup refresh pending intent
                val refreshIntent = Intent(context, QuickMonitorWidget::class.java).apply {
                    action = ACTION_REFRESH
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context, 101, refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_refresh_monitor, refreshPendingIntent)

                if (usages.isEmpty()) {
                    views.setViewVisibility(R.id.app_row_1, View.GONE)
                    views.setViewVisibility(R.id.app_row_2, View.GONE)
                    views.setViewVisibility(R.id.app_row_3, View.GONE)
                    views.setViewVisibility(R.id.no_apps_text, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.no_apps_text, View.GONE)

                    // Bind top 3 usages
                    val rowLayouts = listOf(R.id.app_row_1, R.id.app_row_2, R.id.app_row_3)
                    val nameTextViews = listOf(R.id.app_name_1, R.id.app_name_2, R.id.app_name_3)
                    val usageTextViews = listOf(R.id.app_usage_1, R.id.app_usage_2, R.id.app_usage_3)
                    val progressBars = listOf(R.id.app_progress_1, R.id.app_progress_2, R.id.app_progress_3)

                    for (i in 0..2) {
                        if (i < usages.size) {
                            val usage = usages[i]
                            val blockRule = blockedApps.find { it.packageName == usage.packageName }
                            val limitMinutes = blockRule?.limitMinutes ?: 60 // default 60 minutes if untracked

                            val usageMinutes = usage.usageSeconds / 60
                            val progressPercent = if (limitMinutes > 0) {
                                (usageMinutes * 100) / limitMinutes
                            } else 100

                            views.setViewVisibility(rowLayouts[i], View.VISIBLE)
                            views.setTextViewText(nameTextViews[i], usage.appName)
                            views.setTextViewText(usageTextViews[i], "${usageMinutes}m / ${limitMinutes}m")
                            views.setProgressBar(progressBars[i], 100, progressPercent.coerceIn(0, 100), false)
                        } else {
                            views.setViewVisibility(rowLayouts[i], View.GONE)
                        }
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
