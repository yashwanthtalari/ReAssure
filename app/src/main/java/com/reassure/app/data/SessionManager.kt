package com.reassure.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory authoritative timer state. Values are monotonic-clock based so they
 * survive process suspension; on cold start they are rehydrated from DataStore.
 */
data class TimerState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val endEpochMs: Long = 0L,
    val startEpochMs: Long = 0L,
    val durationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val type: String = "focus",
    val strict: Boolean = false,
    val tag: String? = null
)

object SessionManager {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    fun update(state: TimerState) { _state.value = state }
    fun current(): TimerState = _state.value

    fun persist(context: Context) {
        val p = context.getSharedPreferences("timer_state", Context.MODE_PRIVATE)
        val s = _state.value
        p.edit()
            .putBoolean("running", s.running)
            .putBoolean("paused", s.paused)
            .putLong("end", s.endEpochMs)
            .putLong("start", s.startEpochMs)
            .putLong("duration", s.durationMs)
            .putLong("remaining", s.remainingMs)
            .putString("type", s.type)
            .putBoolean("strict", s.strict)
            .putString("tag", s.tag)
            .apply()
    }

    fun restore(context: Context) {
        val p = context.getSharedPreferences("timer_state", Context.MODE_PRIVATE)
        _state.value = TimerState(
            running = p.getBoolean("running", false),
            paused = p.getBoolean("paused", false),
            endEpochMs = p.getLong("end", 0L),
            startEpochMs = p.getLong("start", 0L),
            durationMs = p.getLong("duration", 0L),
            remainingMs = p.getLong("remaining", 0L),
            type = p.getString("type", "focus") ?: "focus",
            strict = p.getBoolean("strict", false),
            tag = p.getString("tag", null)
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences("timer_state", Context.MODE_PRIVATE).edit().clear().apply()
        _state.value = TimerState()
    }
}