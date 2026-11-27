package com.reassure.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("reassure_prefs")

class Prefs(private val context: Context) {
    companion object {
        val THEME_DARK = booleanPreferencesKey("theme_dark")
        val STRICT_MODE = booleanPreferencesKey("strict_mode")
        val BLOCK_SHORTS = booleanPreferencesKey("block_shorts")
        val STUDY_MODE_YT = booleanPreferencesKey("study_mode_yt")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val PRO = booleanPreferencesKey("pro")
        val DAILY_GOAL_MIN = intPreferencesKey("daily_goal_min")
        val ACCESSIBILITY_ENABLED = booleanPreferencesKey("accessibility_enabled")
    }

    private val prefs = context.dataStore.data
    val themeDark: Flow<Boolean> = prefs.map { it[THEME_DARK] ?: false }
    val strictMode: Flow<Boolean> = prefs.map { it[STRICT_MODE] ?: false }
    val blockShorts: Flow<Boolean> = prefs.map { it[BLOCK_SHORTS] ?: false }
    val studyModeYt: Flow<Boolean> = prefs.map { it[STUDY_MODE_YT] ?: false }
    val musicEnabled: Flow<Boolean> = prefs.map { it[MUSIC_ENABLED] ?: true }
    val pro: Flow<Boolean> = prefs.map { it[PRO] ?: false }
    val dailyGoal: Flow<Int> = prefs.map { it[DAILY_GOAL_MIN] ?: 120 }

    suspend fun set(key: Preferences.Key<Boolean>, value: Boolean) {
        context.dataStore.edit { it[key] = value }
    }
    suspend fun setInt(key: Preferences.Key<Int>, value: Int) {
        context.dataStore.edit { it[key] = value }
    }
}