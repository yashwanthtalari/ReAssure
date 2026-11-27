package com.reassure.app.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import com.reassure.app.R
import com.reassure.app.data.SessionManager
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.db.FocusSessionEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class FocusTimerService : Service() {
    companion object {
        const val ACTION_START = "start"
        const val ACTION_PAUSE = "pause"
        const val ACTION_RESUME = "resume"
        const val ACTION_STOP = "stop"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val EXTRA_TYPE = "type"
        const val EXTRA_STRICT = "strict"
        const val EXTRA_TAG = "tag"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context, durationMs: Long, type: String, strict: Boolean, tag: String?) {
            val i = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MS, durationMs)
                putExtra(EXTRA_TYPE, type)
                putExtra(EXTRA_STRICT, strict)
                putExtra(EXTRA_TAG, tag)
            }
            context.startForegroundService(i)
        }
        fun command(context: Context, action: String) {
            val i = Intent(context, FocusTimerService::class.java).apply { this.action = action }
            context.startService(i)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private val dao by lazy { DatabaseProvider.get(this).dao() }

    override fun onCreate() {
        super.onCreate()
        SessionManager.restore(this)
        Notifications.ensureChannels(this)
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val duration = intent.getLongExtra(EXTRA_DURATION_MS, 25 * 60_000L)
                val type = intent.getStringExtra(EXTRA_TYPE) ?: "focus"
                val strict = intent.getBooleanExtra(EXTRA_STRICT, false)
                val tag = intent.getStringExtra(EXTRA_TAG)
                val now = System.currentTimeMillis()
                SessionManager.update(
                    com.reassure.app.data.TimerState(
                        running = true, paused = false, startEpochMs = now,
                        endEpochMs = now + duration, durationMs = duration,
                        remainingMs = duration, type = type, strict = strict, tag = tag
                    )
                )
                SessionManager.persist(this)
                scope.launch {
                    dao.upsertSession(
                        FocusSessionEntity(
                            type = type, durationMinutes = (duration / 60_000L).toInt(),
                            startEpochMs = now, endEpochMs = null, status = "active",
                            tag = tag, strict = strict
                        )
                    )
                }
                showForeground()
            }
            ACTION_PAUSE -> {
                val s = SessionManager.current()
                val remaining = s.endEpochMs - System.currentTimeMillis()
                SessionManager.update(s.copy(paused = true, remainingMs = remaining))
                SessionManager.persist(this)
                showForeground()
            }
            ACTION_RESUME -> {
                val s = SessionManager.current()
                SessionManager.update(
                    s.copy(paused = false, endEpochMs = System.currentTimeMillis() + s.remainingMs)
                )
                SessionManager.persist(this)
                showForeground()
            }
            ACTION_STOP, null -> {
                stopSession(completed = false)
            }
        }
        return START_STICKY
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val s = SessionManager.current()
                if (s.running && !s.paused) {
                    val remaining = s.endEpochMs - System.currentTimeMillis()
                    if (remaining <= 0) {
                        stopSession(completed = true)
                    } else {
                        showForeground()
                    }
                }
                delay(1000)
            }
        }
    }

    private fun showForeground() {
        val s = SessionManager.current()
        val remaining = if (s.paused) s.remainingMs else (s.endEpochMs - System.currentTimeMillis()).coerceAtLeast(0)
        val total = s.durationMs.coerceAtLeast(1)
        val progress = (((total - remaining) * 100) / total).toInt().coerceIn(0, 100)
        val text = formatDuration(remaining)
        startForeground(NOTIFICATION_ID, Notifications.focusNotification(this, "Reassure focus", text, progress))
    }

    private fun formatDuration(ms: Long): String {
        val sec = (ms / 1000).coerceAtLeast(0)
        return "%02d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
    }

    private fun stopSession(completed: Boolean) {
        val s = SessionManager.current()
        scope.launch {
            val active = dao.activeSessionOnce()
            active?.let {
                dao.updateSession(it.id, if (completed) "completed" else "cancelled", System.currentTimeMillis())
                if (completed) {
                    val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    val a = com.reassure.app.data.db.DailyAnalyticsEntity(
                        date = day, productiveMs = s.durationMs, distractedMs = 0,
                        sessionsCount = 1
                    )
                    // accumulate rather than overwrite
                    val existing = dao.analytics().first().firstOrNull { it.date == day }
                    dao.upsertAnalytic(
                        a.copy(
                            productiveMs = a.productiveMs + (existing?.productiveMs ?: 0),
                            sessionsCount = a.sessionsCount + (existing?.sessionsCount ?: 0)
                        )
                    )
                }
            }
            withContext(Dispatchers.Main) {
                SessionManager.clear(this@FocusTimerService)
                if (completed) Notifications.simple(
                    this@FocusTimerService, Notifications.CHANNEL_REMINDER,
                    "Session complete", "Great work — your focus session finished.", 2002
                )
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        ticker?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}