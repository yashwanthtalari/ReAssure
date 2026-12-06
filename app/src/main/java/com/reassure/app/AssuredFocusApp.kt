package com.reassure.app

import android.app.Application
import android.util.Log
import com.reassure.app.data.SessionManager
import com.reassure.app.data.schedule.ScheduleAlarms
import com.reassure.app.services.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AssuredFocusApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
        SessionManager.restore(this)
        // Android drops alarms on force-stop, so re-arm them whenever the app
        // starts. The boot receiver covers reboots.
        scope.launch {
            runCatching { ScheduleAlarms.rescheduleAll(this@AssuredFocusApp) }
                .onFailure { Log.w("AssuredFocusApp", "Could not restore schedule alarms", it) }
        }
    }
}
