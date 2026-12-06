package com.reassure.app.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.reassure.app.data.SessionManager
import com.reassure.app.data.TimerState
import com.reassure.app.services.FocusTimerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerViewModel(app: Application) : AndroidViewModel(app) {
    private val _remaining = MutableStateFlow(0L)
    val remaining: StateFlow<Long> = _remaining.asStateFlow()
    private val _state = MutableStateFlow(SessionManager.current())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    init {
        SessionManager.restore(getApplication())
        viewModelScope.launch {
            while (isActive) {
                val s = SessionManager.current()
                _state.value = s
                _remaining.value = when {
                    !s.running -> 0L
                    s.paused -> s.remainingMs
                    s.type == "stopwatch" ->
                        (System.currentTimeMillis() - s.startEpochMs).coerceAtLeast(0L)
                    else -> (s.endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                }
                delay(250)
            }
        }
    }

    fun start(durationMs: Long, type: String = "focus", strict: Boolean = false, tag: String? = null) {
        FocusTimerService.start(getApplication(), durationMs, type, strict, tag)
    }
    fun pause() { FocusTimerService.command(getApplication(), FocusTimerService.ACTION_PAUSE) }
    fun resume() { FocusTimerService.command(getApplication(), FocusTimerService.ACTION_RESUME) }
    fun stop() { FocusTimerService.command(getApplication(), FocusTimerService.ACTION_STOP) }
    fun format(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        return if (totalSeconds >= 3600) {
            "%d:%02d:%02d".format(
                totalSeconds / 3600,
                (totalSeconds % 3600) / 60,
                totalSeconds % 60
            )
        } else {
            "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
        }
    }
}