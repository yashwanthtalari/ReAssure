package com.reassure.app.ui.screens.stats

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.reassure.app.util.AppUsage
import com.reassure.app.util.PermissionIntents
import com.reassure.app.util.PermissionStatus
import com.reassure.app.util.UsageStatsReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen() {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }
    val sessionState by repository.sessions.collectAsState(UiState(emptyList<FocusSessionEntity>()))
    val analyticsState by repository.analytics.collectAsState(UiState(emptyList<DailyAnalyticsEntity>()))
    val goal by repository.dailyGoal.collectAsState(120)
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissions by remember { mutableStateOf(PermissionStatus.read(context)) }
    var usage by remember { mutableStateOf<List<AppUsage>>(emptyList()) }
    var screenTimeToday by remember { mutableLongStateOf(0L) }
    var refreshToken by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionStatus.read(context)
                refreshToken++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(permissions.usageAccess, refreshToken) {
        if (!permissions.usageAccess) {
            usage = emptyList()
            screenTimeToday = 0L
        } else {
            val loaded = withContext(Dispatchers.IO) {
                UsageStatsReader.topApps(context) to UsageStatsReader.screenTimeToday(context)
            }
            usage = loaded.first
            screenTimeToday = loaded.second
        }
    }

    AppScreen(title = "Stats") { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            SectionTitle("Your progress", "Focus time, screen time and where it goes.")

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
                    val sessionsToday = FocusInsights.completedSessionsToday(sessions)
                    val streak = FocusInsights.streakDays(sessions, analytics)

                    SectionCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionTitle("Today", "Small wins add up")
                            StatusPill(
                                if (streak > 0) "$streak-day streak" else "Start today",
                                if (streak > 0) PillTone.Success else PillTone.Neutral
                            )
                        }
                        Spacer(Modifier.height(Spacing.Md))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                        ) {
                            MetricTile("Focus", format(todayMinutes * 60_000L), Modifier.weight(1f))
                            MetricTile(
                                "Screen time",
                                if (permissions.usageAccess) format(screenTimeToday) else "—",
                                Modifier.weight(1f)
                            )
                            MetricTile("Sessions", sessionsToday.toString(), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(Spacing.Sm))
                        Text(
                            if (permissions.usageAccess) {
                                "Screen time comes from Android's on-device usage records."
                            } else {
                                "Grant usage access to see your real daily screen time."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                                if (day.isToday) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceVariant,
                                                RoundedCornerShape(6.dp)
                                            )
                                    )
                                    Spacer(Modifier.height(Spacing.Xs))
                                    Text(
                                        day.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (day.isToday) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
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
                                    Text(
                                        "$minutes min",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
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

                    if (!permissions.usageAccess) {
                        PermissionCTA(
                            title = "App usage",
                            description = "Usage access lets Assured Focus read real screen time " +
                                "from Android. No app content is read.",
                            buttonLabel = "Grant usage access",
                            status = "Needed",
                            statusTone = PillTone.Warning,
                            onClick = { context.startActivity(PermissionIntents.usageAccess()) }
                        )
                    } else {
                        SectionCard {
                            SectionTitle("App usage", "Last 7 days on this device")
                            Spacer(Modifier.height(Spacing.Sm))
                            if (usage.isEmpty()) {
                                EmptyState(
                                    icon = Icons.Default.BarChart,
                                    title = "No usage data yet",
                                    message = "Usage details appear after you use apps for a while."
                                )
                            } else {
                                usage.forEach { item ->
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                item.label,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        },
                                        supportingContent = {
                                            Text(
                                                item.packageName,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        trailingContent = {
                                            Text(
                                                format(item.totalMs),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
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
    val minutes = ms / 60_000
    return when {
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        else -> "$minutes min"
    }
}
