package com.reassure.app.data.repository

import android.content.Context
import com.reassure.app.data.Prefs
import com.reassure.app.data.db.BlockedAppEntity
import com.reassure.app.data.db.BlockedWebsiteEntity
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.db.ScheduleEntity
import com.reassure.app.data.schedule.ScheduleAlarms
import com.reassure.app.ui.state.UiState
import com.reassure.app.ui.state.asUiState
import kotlinx.coroutines.flow.Flow

/**
 * Single boundary between UI and persistence. Screens observe state and call
 * operations here; they no longer talk to Room or DataStore directly.
 */
class AssuredRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = DatabaseProvider.get(appContext).dao()
    private val prefs = Prefs(appContext)

    val sessions: Flow<UiState<List<com.reassure.app.data.db.FocusSessionEntity>>> =
        dao.allSessions().asUiState(emptyList())
    val analytics: Flow<UiState<List<com.reassure.app.data.db.DailyAnalyticsEntity>>> =
        dao.analytics().asUiState(emptyList())
    val blockedApps: Flow<UiState<List<com.reassure.app.data.db.BlockedAppEntity>>> =
        dao.blockedApps().asUiState(emptyList())
    val websites: Flow<UiState<List<BlockedWebsiteEntity>>> =
        dao.blockedWebsites().asUiState(emptyList())
    val schedules: Flow<UiState<List<ScheduleEntity>>> =
        dao.schedules().asUiState(emptyList())

    val strictMode: Flow<Boolean> = prefs.strictMode
    val blockShorts: Flow<Boolean> = prefs.blockShorts
    val studyModeYt: Flow<Boolean> = prefs.studyModeYt
    val pro: Flow<Boolean> = prefs.pro
    val dailyGoal: Flow<Int> = prefs.dailyGoal

    suspend fun setStrictMode(value: Boolean) = prefs.set(Prefs.STRICT_MODE, value)
    suspend fun setBlockShorts(value: Boolean) = prefs.set(Prefs.BLOCK_SHORTS, value)
    suspend fun setStudyModeYt(value: Boolean) = prefs.set(Prefs.STUDY_MODE_YT, value)
    suspend fun setPro(value: Boolean) = prefs.set(Prefs.PRO, value)
    suspend fun setDailyGoal(value: Int) = prefs.setInt(Prefs.DAILY_GOAL_MIN, value)

    suspend fun setAppBlocked(app: BlockedAppEntity, blocked: Boolean) {
        dao.upsertBlockedApp(app.copy(blocked = blocked))
        if (!blocked) dao.unblockApp(app.packageName)
    }

    suspend fun addWebsite(domain: String) = dao.upsertWebsite(BlockedWebsiteEntity(domain))
    suspend fun removeWebsite(domain: String) = dao.removeWebsite(domain)

    suspend fun addSchedule(schedule: ScheduleEntity): Long {
        val id = dao.insertSchedule(schedule)
        ScheduleAlarms.schedule(appContext, schedule.copy(id = id))
        return id
    }

    suspend fun removeSchedule(id: Long) {
        ScheduleAlarms.cancel(appContext, id)
        dao.deleteSchedule(id)
    }
}
