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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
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

    Scaffold(topBar = { TopAppBar(title = { Text("Screen time & analytics", fontWeight = FontWeight.Bold) }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("Today", "Your focus at a glance")
                    Spacer(Modifier.height(8.dp))
                    val productive = analytics.firstOrNull()?.productiveMs ?: sessions.filter { it.status == "completed" }.sumOf { it.durationMinutes * 60_000L }
                    StatRow("Productive focus", format(productive))
                    StatRow("Sessions completed", sessions.count { it.status == "completed" }.toString())
                    StatRow("Current streak", streakDays(analytics.map { it.date }).toString() + " days")
                }
            }
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("Tag distribution", "Where your focus time goes")
                    Spacer(Modifier.height(8.dp))
                    val tags = sessions.filter { it.status == "completed" }.groupBy { it.tag ?: " untagged" }
                        .mapValues { e -> e.value.sumOf { it.durationMinutes } }
                    if (tags.isEmpty()) EmptyState(Icons.Default.BarChart, "No sessions yet", "Complete a focus session to see your tag breakdown.")
                    else tags.forEach { (t, m) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t); Text("$m min", fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { (m.toFloat() / (tags.values.maxOrNull() ?: 1)).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    }
                }
            }
            SectionCard {
                Column(Modifier.padding(16.dp)) {
                    SectionTitle("App usage (last 7 days)", "Needs usage access")
                    if (!allowed) {
                        Spacer(Modifier.height(8.dp))
                        Text("Usage access is required to calculate screen time.")
                        Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Grant usage access") }
                    } else if (usage.isEmpty()) {
                        EmptyState(Icons.Default.BarChart, "No usage data", "Usage details appear after you use apps for a while.")
                    } else usage.take(10).forEach { (pkg, ms) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pkg.substringAfterLast('.') , maxLines = 1); Text(format(ms))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label); Text(value, fontWeight = FontWeight.Bold)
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
} catch (_: Exception) { false }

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
        if (dl <= expected && dl > expected - 2 * 86_400_000) { streak++; expected = dl - 86_400_000 } else break
    }
    return streak
}