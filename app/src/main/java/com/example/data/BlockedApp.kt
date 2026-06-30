package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_apps")
data class BlockedApp(
    @PrimaryKey val packageName: String,
    val appName: String,
    val limitMinutes: Int, // Set daily limit in minutes (e.g. 30, 60)
    val isStrict: Boolean = true,
    val isBlocked: Boolean = false
)
