package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.data.AppUsage
import com.example.data.BlockedApp
import com.example.ui.BlockActivity
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class BlockService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var repository: AppRepository
    private var trackingJob: Job? = null

    companion object {
        const val CHANNEL_ID = "wellbeing_service_channel"
        const val NOTIFICATION_ID = 8881
        
        @Volatile
        var isServiceRunning = false
            private set

        @Volatile
        var isBlockingPaused = false

        fun startService(context: Context) {
            val intent = Intent(context, BlockService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, BlockService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getDatabase(this)
        repository = AppRepository(database.appDao())
        createNotificationChannel()
        isServiceRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification("Monitoring active", "Calculating usage stats...")
        startForeground(NOTIFICATION_ID, notification)
        
        startTracking()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        trackingJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTracking() {
        trackingJob?.cancel()
        trackingJob = serviceScope.launch {
            while (isActive) {
                if (!isBlockingPaused) {
                    try {
                        checkForegroundApp()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                delay(1500) // Poll every 1.5 seconds
            }
        }
    }

    private suspend fun checkForegroundApp() {
        val foregroundPackage = getForegroundPackage(this) ?: return
        
        // Skip our own package to let the user use the app and settings
        if (foregroundPackage == packageName) return
        
        // Skip launcher/system packages to avoid breaking essential UI
        if (isSystemLauncherOrSystemUi(foregroundPackage)) return

        val todayDate = getTodayDateString()
        val blockedAppsList = repository.getAllBlockedApps()
        val matchingBlockRule = blockedAppsList.find { it.packageName == foregroundPackage }

        // Get app readable name from package manager or block rule
        val appName = matchingBlockRule?.appName ?: getAppNameFromPackage(foregroundPackage)

        // Record usage for this app (increment by 1.5 seconds)
        val usageRecord = repository.getUsageForAppAndDate(foregroundPackage, todayDate)
        val currentUsageSeconds = usageRecord?.usageSeconds ?: 0
        val newUsageSeconds = currentUsageSeconds + 2 // We added ~2 seconds

        val updatedUsage = AppUsage(
            id = usageRecord?.id ?: 0,
            packageName = foregroundPackage,
            appName = appName,
            date = todayDate,
            usageSeconds = newUsageSeconds
        )
        repository.insertUsage(updatedUsage)

        // Update the ongoing notification with today's top app usage
        updateNotification()

        // If strict limit set, check if exceeded
        if (matchingBlockRule != null) {
            val limitSeconds = matchingBlockRule.limitMinutes * 60
            if (newUsageSeconds >= limitSeconds && matchingBlockRule.isStrict) {
                // Instantly force user to home screen and show overlay BlockActivity
                triggerBlock(foregroundPackage, appName, newUsageSeconds)
            }
        }
    }

    private fun triggerBlock(packageName: String, appName: String, timeSpentSeconds: Int) {
        // 1. Force back to home screen
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)

        // 2. Open Block Screen
        val blockIntent = Intent(this, BlockActivity::class.java).apply {
            putExtra("EXTRA_PACKAGE_NAME", packageName)
            putExtra("EXTRA_APP_NAME", appName)
            putExtra("EXTRA_TIME_SPENT_SECONDS", timeSpentSeconds)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(blockIntent)
    }

    private fun getForegroundPackage(context: Context): String? {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val time = System.currentTimeMillis()
        val usageEvents = usageStatsManager.queryEvents(time - 15000, time)
        val event = UsageEvents.Event()
        var lastForegroundApp: String? = null
        
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastForegroundApp = event.packageName
            }
        }
        
        // Fallback to queryUsageStats if queryEvents was empty
        if (lastForegroundApp == null) {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                time - 1000 * 60,
                time
            )
            if (!stats.isNullOrEmpty()) {
                var activeApp: android.app.usage.UsageStats? = null
                for (s in stats) {
                    if (activeApp == null || s.lastTimeUsed > activeApp.lastTimeUsed) {
                        activeApp = s
                    }
                }
                lastForegroundApp = activeApp?.packageName
            }
        }
        
        return lastForegroundApp
    }

    private fun isSystemLauncherOrSystemUi(packageName: String): Boolean {
        val launcherPackages = listOf(
            "com.android.launcher", "com.android.launcher3", "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher", "com.huawei.android.launcher", "com.oppo.launcher",
            "com.miui.home", "com.android.systemui"
        )
        return launcherPackages.contains(packageName) || packageName.contains("launcher") || packageName.contains("systemui")
    }

    private fun getAppNameFromPackage(packageName: String): String {
        return try {
            val pm = packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    private fun getTodayDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    private suspend fun updateNotification() {
        val todayDate = getTodayDateString()
        val usages = repository.getUsagesForDate(todayDate)
        val totalSeconds = usages.sumOf { it.usageSeconds }
        val totalMinutes = totalSeconds / 60
        
        val topAppText = if (usages.isNotEmpty()) {
            val topApp = usages.maxByOrNull { it.usageSeconds }
            "Top App: ${topApp?.appName} (${(topApp?.usageSeconds ?: 0) / 60}m)"
        } else {
            "Aegis Blocker is Active"
        }

        val notification = buildNotification(
            "Total Screen Time: ${totalMinutes}m today",
            topAppText
        )
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(title: String, content: String): Notification {
        val mainActivityIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = android.app.PendingIntent.getActivity(
            this, 0, mainActivityIntent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock) // Standard lock icon
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Aegis Wellbeing Service Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors app screen time and enforces block limits"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}
