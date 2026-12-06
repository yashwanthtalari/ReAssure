package com.reassure.app.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MainDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startEpochMs DESC")
    fun allSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE status = 'active' LIMIT 1")
    fun activeSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE status = 'active' LIMIT 1")
    suspend fun activeSessionOnce(): FocusSessionEntity?

    @Upsert
    suspend fun upsertSession(session: FocusSessionEntity)

    @Query("UPDATE focus_sessions SET status = :status, endEpochMs = :end WHERE id = :id")
    suspend fun updateSession(id: Long, status: String, end: Long?)

    @Query("UPDATE focus_sessions SET status = :status, endEpochMs = :end, durationMinutes = :minutes WHERE id = :id")
    suspend fun finishSession(id: Long, status: String, end: Long, minutes: Int)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM blocked_apps")
    fun blockedApps(): Flow<List<BlockedAppEntity>>

    @Upsert
    suspend fun upsertBlockedApp(app: BlockedAppEntity)

    @Query("DELETE FROM blocked_apps WHERE packageName = :pkg")
    suspend fun unblockApp(pkg: String)

    @Query("SELECT * FROM blocked_websites")
    fun blockedWebsites(): Flow<List<BlockedWebsiteEntity>>

    @Upsert
    suspend fun upsertWebsite(site: BlockedWebsiteEntity)

    @Query("DELETE FROM blocked_websites WHERE domain = :domain")
    suspend fun removeWebsite(domain: String)

    @Query("SELECT * FROM allowed_channels")
    fun channels(): Flow<List<AllowedChannelEntity>>

    @Upsert
    suspend fun upsertChannel(channel: AllowedChannelEntity)

    @Query("DELETE FROM allowed_channels WHERE channelId = :id")
    suspend fun removeChannel(id: String)

    @Query("SELECT * FROM schedules ORDER BY startEpochMs DESC")
    fun schedules(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun schedulesOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun scheduleById(id: Long): ScheduleEntity?

    @Query("UPDATE schedules SET startEpochMs = :at WHERE id = :id")
    suspend fun updateScheduleTime(id: Long, at: Long)

    @Insert
    suspend fun insertSchedule(schedule: ScheduleEntity): Long

    @Upsert
    suspend fun upsertSchedule(schedule: ScheduleEntity)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("SELECT * FROM daily_analytics ORDER BY date DESC")
    fun analytics(): Flow<List<DailyAnalyticsEntity>>

    @Upsert
    suspend fun upsertAnalytic(analytic: DailyAnalyticsEntity)

    @Query("SELECT * FROM user_prefs WHERE key = :key")
    fun pref(key: String): Flow<UserPrefEntity?>

    @Upsert
    suspend fun setPref(pref: UserPrefEntity)
}

@Database(
    entities = [
        FocusSessionEntity::class, BlockedAppEntity::class, BlockedWebsiteEntity::class,
        AllowedChannelEntity::class, ScheduleEntity::class, DailyAnalyticsEntity::class,
        UserPrefEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): MainDao
}