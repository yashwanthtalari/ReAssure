package com.reassure.app.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import com.reassure.app.data.SessionManager
import com.reassure.app.data.TimerState
import com.reassure.app.data.db.DailyAnalyticsEntity
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.db.FocusSessionEntity
import com.reassure.app.data.insights.FocusInsights
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        private const val TAG = "FocusTimerService"
        private const val TYPE_STOPWATCH = "stopwatch"

        fun start(context: Context, durationMs: Long, type: String, strict: Boolean, tag: String?) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MS, durationMs)
                putExtra(EXTRA_TYPE, type)
                putExtra(EXTRA_STRICT, strict)
                putExtra(EXTRA_TAG, tag)
            }
            context.startForegroundService(intent)
        }

        fun command(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).apply { this.action = action }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private var finishing = false
    private val dao by lazy { DatabaseProvider.get(this).dao() }

    override fun onCreate() {
        super.onCreate()
        SessionManager.restore(this)
        Notifications.ensureChannels(this)
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null action is what Android sends after a process restart or from
        // BootReceiver. It must resume the session, never cancel it.
        if (intent?.action == null) {
            SessionManager.restore(this)
            val restored = SessionManager.current()
            if (!restored.running) {
                stopSelf()
                return START_NOT_STICKY
            }
            // Satisfy the foreground-service deadline before doing async work.
            showForeground()
            if (!restored.paused &&
                restored.type != TYPE_STOPWATCH &&
                System.currentTimeMillis() >= restored.endEpochMs
            ) {
                stopSession(completed = true)
            }
            return START_STICKY
        }

        when (intent.action) {
            ACTION_START -> {
                val type = intent.getStringExtra(EXTRA_TYPE) ?: "focus"
                val strict = intent.getBooleanExtra(EXTRA_STRICT, false) && type != TYPE_STOPWATCH
                val tag = intent.getStringExtra(EXTRA_TAG)
                val now = System.currentTimeMillis()
                val requestedDuration = intent.getLongExtra(EXTRA_DURATION_MS, 25 * 60_000L)
                    .coerceIn(0L, 240 * 60_000L)

                finishing = false
                if (type == TYPE_STOPWATCH) {
                    SessionManager.update(
                        TimerState(
                            running = true, paused = false, startEpochMs = now,
                            endEpochMs = 0L, durationMs = 0L, remainingMs = 0L,
                            type = type, strict = false, tag = tag
                        )
                    )
                } else {
                    val duration = requestedDuration.coerceAtLeast(60_000L)
                    SessionManager.update(
                        TimerState(
                            running = true, paused = false, startEpochMs = now,
                            endEpochMs = now + duration, durationMs = duration,
                            remainingMs = duration, type = type, strict = strict, tag = tag
                        )
                    )
                }
                SessionManager.persist(this)

                scope.launch {
                    // Never leave two active rows behind when a new session starts.
                    dao.activeSessionOnce()?.let {
                        dao.updateSession(it.id, "cancelled", now)
                    }
                    dao.upsertSession(
                        FocusSessionEntity(
                            type = type,
                            durationMinutes = if (type == TYPE_STOPWATCH) 0 else (requestedDuration / 60_000L).toInt(),
                            startEpochMs = now,
                            endEpochMs = null,
                            status = "active",
                            tag = tag,
                            strict = strict
                        )
                    )
                }
                showForeground()
            }

            ACTION_PAUSE -> {
                val s = SessionManager.current()
                if (s.running && !s.paused) {
                    val elapsed = if (s.type == TYPE_STOPWATCH) {
                        (System.currentTimeMillis() - s.startEpochMs).coerceAtLeast(0L)
                    } else {
                        (s.endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    }
                    SessionManager.update(s.copy(paused = true, remainingMs = elapsed))
                    SessionManager.persist(this)
                }
                showForeground()
            }

            ACTION_RESUME -> {
                val s = SessionManager.current()
                if (s.running && s.paused) {
                    val now = System.currentTimeMillis()
                    if (s.type == TYPE_STOPWATCH) {
                        SessionManager.update(
                            s.copy(paused = false, startEpochMs = now - s.remainingMs)
                        )
                    } else {
                        SessionManager.update(
                            s.copy(paused = false, endEpochMs = now + s.remainingMs)
                        )
                    }
                    SessionManager.persist(this)
                }
                showForeground()
            }

            ACTION_STOP -> {
                val s = SessionManager.current()
                if (s.running && s.strict) {
                    // Strict mode is enforced here, not only in the UI.
                    showForeground()
                    Notifications.simple(
                        this,
                        Notifications.CHANNEL_REMINDER,
                        "Strict mode is on",
                        "This session cannot be stopped early.",
                        2003
                    )
                } else {
                    stopSession(completed = false)
                }
            }

            else -> {
                if (!SessionManager.current().running) stopSelf()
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
                    if (s.type != TYPE_STOPWATCH && s.endEpochMs - System.currentTimeMillis() <= 0) {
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
        if (!s.running) return
        val now = System.currentTimeMillis()
        val stopwatch = s.type == TYPE_STOPWATCH
        val elapsed = if (s.paused) s.remainingMs else (now - s.startEpochMs).coerceAtLeast(0L)
        val remaining = if (s.paused) s.remainingMs else (s.endEpochMs - now).coerceAtLeast(0L)
        val total = s.durationMs.coerceAtLeast(1L)
        val progress = if (stopwatch) 0 else (((total - remaining) * 100) / total).toInt()
        val text = formatDuration(if (stopwatch) elapsed else remaining)

        val notification = Notifications.focusNotification(
            this,
            if (stopwatch) "Stopwatch" else "Assured Focus",
            text,
            progress,
            showStop = !s.strict,
            indeterminate = stopwatch
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (e: Exception) {
            Log.w(TAG, "Could not enter the foreground", e)
            stopSelf()
        }
    }

    private fun formatDuration(ms: Long): String {
        val seconds = (ms / 1000).coerceAtLeast(0)
        return "%02d:%02d:%02d".format(
            seconds / 3600,
            (seconds % 3600) / 60,
            seconds % 60
        )
    }

    private fun stopSession(completed: Boolean) {
        if (finishing) return
        finishing = true
        val s = SessionManager.current()
        val end = System.currentTimeMillis()
        val stopwatch = s.type == TYPE_STOPWATCH
        val elapsedMs = when {
            stopwatch && s.paused -> s.remainingMs
            stopwatch -> (end - s.startEpochMs).coerceAtLeast(0L)
            s.durationMs > 0L -> s.durationMs
            else -> (end - s.startEpochMs).coerceAtLeast(0L)
        }
        val minutes = (elapsedMs / 60_000L).toInt().coerceAtLeast(0)

        scope.launch {
            try {
                val active = dao.activeSessionOnce()
                if (active != null) {
                    dao.finishSession(
                        active.id,
                        if (completed) "completed" else "cancelled",
                        end,
                        minutes
                    )
                    if (completed) {
                        val day = FocusInsights.dayKey(end)
                        val existing = dao.analytics().first().firstOrNull { it.date == day }
                        dao.upsertAnalytic(
                            DailyAnalyticsEntity(
                                date = day,
                                productiveMs = elapsedMs + (existing?.productiveMs ?: 0L),
                                distractedMs = existing?.distractedMs ?: 0L,
                                sessionsCount = 1 + (existing?.sessionsCount ?: 0)
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not persist the finished session", e)
            } finally {
                withContext(Dispatchers.Main) {
                    SessionManager.clear(this@FocusTimerService)
                    if (completed) {
                        Notifications.simple(
                            this@FocusTimerService,
                            Notifications.CHANNEL_REMINDER,
                            "Session complete",
                            if (stopwatch) "Stopwatch saved — $minutes min recorded."
                            else "Great work — your focus session finished.",
                            2002
                        )
                    }
                    stopSelf()
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep an active session alive when the user swipes the app away.
        if (!SessionManager.current().running) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        ticker?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
