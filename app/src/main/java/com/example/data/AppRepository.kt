package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    val blockedApps: Flow<List<BlockedApp>> = appDao.getAllBlockedAppsFlow()

    suspend fun getAllBlockedApps(): List<BlockedApp> = appDao.getAllBlockedApps()

    suspend fun getBlockedApp(packageName: String): BlockedApp? = appDao.getBlockedApp(packageName)

    suspend fun insertBlockedApp(app: BlockedApp) = appDao.insertBlockedApp(app)

    suspend fun deleteBlockedApp(app: BlockedApp) = appDao.deleteBlockedApp(app)

    suspend fun deleteBlockedAppByPackage(packageName: String) = appDao.deleteBlockedAppByPackage(packageName)

    fun getUsagesForDateFlow(date: String): Flow<List<AppUsage>> = appDao.getUsagesForDateFlow(date)

    suspend fun getUsagesForDate(date: String): List<AppUsage> = appDao.getUsagesForDate(date)

    suspend fun getUsageForAppAndDate(packageName: String, date: String): AppUsage? = appDao.getUsageForAppAndDate(packageName, date)

    suspend fun insertUsage(usage: AppUsage) = appDao.insertUsage(usage)
}
