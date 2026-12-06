package com.reassure.app.util

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.reassure.app.services.BlockingAccessibilityService

/**
 * Real, on-device permission state. Every value is read from the Android
 * system; nothing here is simulated or cached across process death.
 */
data class PermissionStatus(
    val notifications: Boolean,
    val usageAccess: Boolean,
    val accessibility: Boolean,
    val exactAlarms: Boolean,
    val vpnPrepared: Boolean
) {
    companion object {
        fun read(context: Context): PermissionStatus = PermissionStatus(
            notifications = notificationsEnabled(context),
            usageAccess = hasUsageAccess(context),
            accessibility = isAccessibilityEnabled(context),
            exactAlarms = canScheduleExactAlarms(context),
            vpnPrepared = isVpnPrepared(context)
        )

        fun notificationsEnabled(context: Context): Boolean = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED &&
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        } catch (_: Exception) {
            false
        }

        fun hasUsageAccess(context: Context): Boolean = try {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }

        fun isAccessibilityEnabled(context: Context): Boolean = try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            if (enabled.isNullOrBlank()) {
                false
            } else {
                val expected = ComponentName(context, BlockingAccessibilityService::class.java)
                val splitter = TextUtils.SimpleStringSplitter(':')
                splitter.setString(enabled)
                var found = false
                while (splitter.hasNext()) {
                    val component = ComponentName.unflattenFromString(splitter.next())
                    if (component != null &&
                        component.packageName == expected.packageName &&
                        component.className == expected.className
                    ) {
                        found = true
                        break
                    }
                }
                found
            }
        } catch (_: Exception) {
            false
        }

        fun canScheduleExactAlarms(context: Context): Boolean = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }

        fun isVpnPrepared(context: Context): Boolean = try {
            VpnService.prepare(context) == null
        } catch (_: Exception) {
            false
        }
    }
}

/** These launch the exact system screen for each permission. */
object PermissionIntents {
    fun notifications(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun usageAccess(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun accessibility(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun exactAlarms(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            null
        }

    fun vpn(context: Context): Intent? = VpnService.prepare(context)
}
