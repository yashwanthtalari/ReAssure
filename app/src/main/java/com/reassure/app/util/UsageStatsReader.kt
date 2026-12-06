package com.reassure.app.util

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import java.time.Instant
import java.time.ZoneId

data class AppUsage(
    val packageName: String,
    val label: String,
    val totalMs: Long
)

/**
 * Reads screen time from Android's own UsageStatsManager. Nothing is inferred
 * or generated: every value comes from the platform after the user grants
 * usage access. When access is missing, every method returns zero/empty.
 */
object UsageStatsReader {

    fun startOfToday(now: Long = System.currentTimeMillis()): Long =
        Instant.ofEpochMilli(now)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    fun screenTimeToday(
        context: Context,
        now: Long = System.currentTimeMillis()
    ): Long {
        if (!PermissionStatus.hasUsageAccess(context)) return 0L
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return 0L
        return try {
            manager.queryAndAggregateUsageStats(startOfToday(now), now)
                .values
                .filter { it.packageName != context.packageName }
                .sumOf { it.totalTimeInForeground.coerceAtLeast(0L) }
        } catch (_: Exception) {
            0L
        }
    }

    fun topApps(
        context: Context,
        days: Int = 7,
        limit: Int = 10,
        now: Long = System.currentTimeMillis()
    ): List<AppUsage> {
        if (!PermissionStatus.hasUsageAccess(context)) return emptyList()
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val start = now - days.coerceAtLeast(1) * 86_400_000L
        val packageManager = context.packageManager
        return try {
            manager.queryAndAggregateUsageStats(start, now)
                .values
                .asSequence()
                .filter { it.packageName != context.packageName && it.totalTimeInForeground > 0L }
                .mapNotNull { stats ->
                    val label = appLabel(packageManager, stats.packageName)
                        ?: return@mapNotNull null
                    AppUsage(stats.packageName, label, stats.totalTimeInForeground)
                }
                .sortedByDescending { it.totalMs }
                .take(limit)
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    private fun appLabel(packageManager: PackageManager, packageName: String): String? = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0))
            .toString()
            .takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}
