package com.reassure.app.ui.screens.stats

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reassure.app.data.db.DailyAnalyticsEntity
import com.reassure.app.data.db.FocusSessionEntity
import com.reassure.app.data.insights.FocusInsights
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.ErrorState
import com.reassure.app.ui.components.LoadingState
import com.reassure.app.ui.components.MetricTile
import com.reassure.app.ui.components.PermissionCTA
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import com.reassure.app.ui.state.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen() {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }
    val sessionState by repository.sessions.collectAsState(UiState(emptyList<FocusSessionEntity>()))
    val analyticsState by repository.analytics.collectAsState(UiState(emptyList<DailyAnalyticsEntity>()))
    val goal by repository.dailyGoal.collectAsState(120)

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

            when {
                sessionState.isLoading || analyticsState.isLoading -> {
                    LoadingState("Loading your focus history…")
                }
                sessionState.error != null || analyticsState.error != null -> {
                    ErrorState(sessionState.error ?: analyticsState.error ?: "Unknown error")
                }
                else -> {
                    val sessions = sessionState.data
                    val analytics = analyticsState.data
                    val todayMinutes = FocusInsights.completedMinutesToday(sessions)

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
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionTitle("Daily goal", "$todayMinutes of $goal min")
                            StatusPill(
                                if (todayMinutes >= goal) "Goal met" else "In progress",
                                if (todayMinutes >= goal) PillTone.Success else PillTone.Primary
                            )
                        }
                        Spacer(Modifier.height(Spacing.Md))
                        LinearProgressIndicator(
                            progress = { (todayMinutes.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    SectionCard {
                        SectionTitle("This week", "Completed focus minutes")
                        Spacer(Modifier.height(Spacing.Md))
                        val weekly = FocusInsights.weeklyTotals(analytics, sessions)
                        val max = weekly.maxOf { it.minutes }.coerceAtLeast(1)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            weekly.forEach { day ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        day.minutes.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(Spacing.Xs))
                                    Box(
                                        Modifier
                                            .width(24.dp)
                                            .height(((day.minutes.toFloat() / max) * 72f).coerceAtLeast(4f).dp)
                                            .background(
                                                if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                RoundedCornerShape(6.dp)
                                            )
                                    )
                                    Spacer(Modifier.height(Spacing.Xs))
                                    Text(
                                        day.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        FocusInsights.bestFocusWindow(sessions)?.let { window ->
                            Spacer(Modifier.height(Spacing.Md))
                            Text(
                                "Your strongest window: $window",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                            val maxTag = tags.values.maxOrNull() ?: 1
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
                                    progress = { (minutes.toFloat() / maxTag).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.Xs),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                )
                                Spacer(Modifier.height(Spacing.Sm))
                            }
                        }
                    }

                    if (!allowed) {
                        PermissionCTA(
                            title = "App usage",
                            description = "Usage access lets Assured Focus calculate screen time. No app content is read.",
                            buttonLabel = "Grant usage access",
                            onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        )
                    } else {
                        SectionCard {
                            SectionTitle("App usage", "Last 7 days")
                            Spacer(Modifier.height(Spacing.Sm))
                            if (usage.isEmpty()) {
                                EmptyState(
                                    icon = Icons.Default.BarChart,
                                    title = "No usage data yet",
                                    message = "Usage details appear after you use apps for a while."
                                )
                            } else {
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
