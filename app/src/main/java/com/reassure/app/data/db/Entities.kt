package com.reassure.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // focus, stopwatch, pomodoro
    val durationMinutes: Int,
    val startEpochMs: Long,
    val endEpochMs: Long?,
    val status: String, // active, completed, cancelled, paused
    val tag: String?,
    val strict: Boolean = false
)

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val blocked: Boolean = true
)

@Entity(tableName = "blocked_websites")
data class BlockedWebsiteEntity(
    @PrimaryKey val domain: String
)

@Entity(tableName = "allowed_channels")
data class AllowedChannelEntity(
    @PrimaryKey val channelId: String,
    val title: String
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startEpochMs: Long,
    val durationMinutes: Int,
    val repeat: String, // none, daily, weekly
    val weekdays: String? = null // comma separated
)

@Entity(tableName = "daily_analytics")
data class DailyAnalyticsEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val productiveMs: Long,
    val distractedMs: Long,
    val sessionsCount: Int
)

@Entity(tableName = "user_prefs")
data class UserPrefEntity(
    @PrimaryKey val key: String,
    val value: String
)