package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_usages")
data class AppUsage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val packageName: String,
    val appName: String,
    val date: String, // format: YYYY-MM-DD
    val usageSeconds: Int,
    val lastUpdated: Long = System.currentTimeMillis()
)
