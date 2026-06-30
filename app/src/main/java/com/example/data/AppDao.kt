package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM blocked_apps")
    fun getAllBlockedAppsFlow(): Flow<List<BlockedApp>>

    @Query("SELECT * FROM blocked_apps")
    suspend fun getAllBlockedApps(): List<BlockedApp>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getBlockedApp(packageName: String): BlockedApp?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedApp(app: BlockedApp)

    @Delete
    suspend fun deleteBlockedApp(app: BlockedApp)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteBlockedAppByPackage(packageName: String)

    // App Usages
    @Query("SELECT * FROM app_usages WHERE date = :date")
    fun getUsagesForDateFlow(date: String): Flow<List<AppUsage>>

    @Query("SELECT * FROM app_usages WHERE date = :date")
    suspend fun getUsagesForDate(date: String): List<AppUsage>

    @Query("SELECT * FROM app_usages WHERE packageName = :packageName AND date = :date LIMIT 1")
    suspend fun getUsageForAppAndDate(packageName: String, date: String): AppUsage?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsage(usage: AppUsage)

    @Query("DELETE FROM app_usages")
    suspend fun clearAllUsages()
}
