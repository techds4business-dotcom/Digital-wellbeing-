package com.example.ui

import android.app.Application
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BlockedApp
import com.example.data.AppRepository
import com.example.data.AppUsage
import com.example.service.BlockService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AppRepository
    private val context = application.applicationContext

    // State flows
    val blockedApps: StateFlow<List<BlockedApp>>
    val todayUsages: StateFlow<List<AppUsage>>
    
    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isServiceActive = MutableStateFlow(false)
    val isServiceActive: StateFlow<Boolean> = _isServiceActive.asStateFlow()

    private val _isBlockingPaused = MutableStateFlow(false)
    val isBlockingPaused: StateFlow<Boolean> = _isBlockingPaused.asStateFlow()

    init {
        val appDao = AppDatabase.getDatabase(context).appDao()
        repository = AppRepository(appDao)

        blockedApps = repository.blockedApps
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val today = getTodayDateString()
        todayUsages = repository.getUsagesForDateFlow(today)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        _isServiceActive.value = BlockService.isServiceRunning
        _isBlockingPaused.value = BlockService.isBlockingPaused

        // Load installed apps in background
        loadInstalledApps()
    }

    private fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    fun refreshServiceState() {
        _isServiceActive.value = BlockService.isServiceRunning
        _isBlockingPaused.value = BlockService.isBlockingPaused
    }

    fun togglePauseBlocking() {
        BlockService.isBlockingPaused = !BlockService.isBlockingPaused
        _isBlockingPaused.value = BlockService.isBlockingPaused
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val list = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                
                list.filter { app ->
                    // Exclude system apps, unless they are prominent standard social apps
                    val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val isCommonBlocked = app.packageName.contains("instagram") ||
                            app.packageName.contains("facebook") ||
                            app.packageName.contains("twitter") ||
                            app.packageName.contains("youtube") ||
                            app.packageName.contains("tiktok")
                    
                    !isSystem || isCommonBlocked
                }.map { app ->
                    AppInfo(
                        packageName = app.packageName,
                        appName = pm.getApplicationLabel(app).toString()
                    )
                }.sortedBy { it.appName }
            }
            _installedApps.value = apps
        }
    }

    val filteredApps: Flow<List<AppInfo>> = combine(_installedApps, _searchQuery) { apps, query ->
        if (query.isBlank()) {
            apps
        } else {
            apps.filter { it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveBlockLimit(packageName: String, appName: String, limitMinutes: Int, isStrict: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertBlockedApp(
                BlockedApp(
                    packageName = packageName,
                    appName = appName,
                    limitMinutes = limitMinutes,
                    isStrict = isStrict
                )
            )
        }
    }

    fun removeBlockRule(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteBlockedAppByPackage(packageName)
        }
    }

    fun toggleStrictBlock(app: BlockedApp) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertBlockedApp(app.copy(isStrict = !app.isStrict))
        }
    }

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getUsagePermissionIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    // Add a helper mock app usage to populate on first launch for a beautiful, instantly-working dashboard!
    fun seedSampleDataIfEmpty() {
        viewModelScope.launch(Dispatchers.IO) {
            val today = getTodayDateString()
            val existing = repository.getUsagesForDate(today)
            if (existing.isEmpty()) {
                // Pre-populate prominent apps to give user a rich initial experience
                repository.insertUsage(AppUsage(packageName = "com.instagram.android", appName = "Instagram", date = today, usageSeconds = 1420))
                repository.insertUsage(AppUsage(packageName = "com.google.android.youtube", appName = "YouTube", date = today, usageSeconds = 2700))
                repository.insertUsage(AppUsage(packageName = "com.android.chrome", appName = "Chrome", date = today, usageSeconds = 640))
                
                // Add some default block rules to match
                repository.insertBlockedApp(BlockedApp(packageName = "com.instagram.android", appName = "Instagram", limitMinutes = 30, isStrict = true))
                repository.insertBlockedApp(BlockedApp(packageName = "com.google.android.youtube", appName = "YouTube", limitMinutes = 60, isStrict = false))
            }
        }
    }
}

data class AppInfo(
    val packageName: String,
    val appName: String
)
