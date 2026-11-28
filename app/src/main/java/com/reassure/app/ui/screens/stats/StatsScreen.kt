package com.reassure.app.ui.screens.stats

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.MetricTile
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen() {
    val context = LocalContext.current
    val dao = remember { DatabaseProvider.get(context).dao() }
    val sessions by dao.allSessions().collectAsState(initial = emptyList())
    val analytics by dao.analytics().collectAsState(initial = emptyList())
    val allowed = hasUsageAccess(context)
    var usage by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }

    LaunchedEffect(allowed) {
        if (allowed) usage = withContext(Dispatchers.IO) { queryUsage(context) }
    }

    AppScreen(title = "Stats") { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            SectionTitle("Your progress", "Focus time, streaks and where it goes.")

            SectionCard {
                SectionTitle("Today", "A calm snapshot of your focus")
                Spacer(Modifier.height(Spacing.Md))
                val productive = analytics.firstOrNull()?.productiveMs
                    ?: sessions.filter { it.status == "completed" }.sumOf { it.durationMinutes * 60_000L }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                ) {
                    MetricTile("Focus", format(productive), Modifier.weight(1f))
                    MetricTile("Sessions", sessions.count { it.status == "completed" }.toString(), Modifier.weight(1f))
                    MetricTile("Streak", "${streakDays(analytics.map { it.date })}d", Modifier.weight(1f))
                }
            }

            SectionCard {
                SectionTitle("Tag distribution", "Where your focus time goes")
                Spacer(Modifier.height(Spacing.Sm))
                val tags = sessions.filter { it.status == "completed" }
                    .groupBy { it.tag ?: "Untagged" }
                    .mapValues { entry -> entry.value.sumOf { it.durationMinutes } }
                if (tags.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.BarChart,
                        title = "No sessions yet",
                        message = "Complete a focus session to see your tag breakdown."
                    )
                } else {
                    val max = tags.values.maxOrNull() ?: 1
                    tags.forEach { (tag, minutes) ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tag, style = MaterialTheme.typography.bodyLarge)
                            Text("$minutes min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { (minutes.toFloat() / max).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.Xs),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.height(Spacing.Sm))
                    }
                }
            }

            SectionCard {
                SectionTitle("App usage", "Last 7 days · needs usage access")
                Spacer(Modifier.height(Spacing.Sm))
                when {
                    !allowed -> {
                        StatusPill("Permission needed", PillTone.Warning)
                        Spacer(Modifier.height(Spacing.Sm))
                        Text(
                            "Usage access lets ReGain calculate screen time. No app content is read.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(Spacing.Md))
                        PrimaryButton(
                            text = "Grant usage access",
                            icon = Icons.Default.Settings,
                            onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        )
                    }
                    usage.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Default.BarChart,
                            title = "No usage data yet",
                            message = "Usage details appear after you use apps for a while."
                        )
                    }
                    else -> {
                        usage.take(10).forEach { (pkg, ms) ->
                            ListItem(
                                headlineContent = {
                                    Text(pkg.substringAfterLast('.'), maxLines = 1, style = MaterialTheme.typography.bodyLarge)
                                },
                                supportingContent = { Text(pkg, maxLines = 1, style = MaterialTheme.typography.bodySmall) },
                                trailingContent = {
                                    Text(format(ms), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun format(ms: Long): String {
    val m = ms / 60_000
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "$m min"
}

private fun hasUsageAccess(context: Context): Boolean = try {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = ops.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName
    )
    mode == AppOpsManager.MODE_ALLOWED
} catch (_: Exception) {
    false
}

private fun queryUsage(context: Context): List<Pair<String, Long>> {
    val um = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
    val stats = um.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
    return stats.groupBy { it.packageName }.map { (pkg, list) -> pkg to list.sumOf { it.totalTimeInForeground } }
        .sortedByDescending { it.second }
}

private fun streakDays(dates: List<String>): Int {
    if (dates.isEmpty()) return 0
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val sorted = dates.mapNotNull { runCatching { fmt.parse(it) }.getOrNull() }.sorted().reversed()
    var streak = 0
    var expected = System.currentTimeMillis()
    for (d in sorted) {
        val dl = d.time
        if (dl <= expected && dl > expected - 2 * 86_400_000) {
            streak++
            expected = dl - 86_400_000
        } else break
    }
    return streak
}
