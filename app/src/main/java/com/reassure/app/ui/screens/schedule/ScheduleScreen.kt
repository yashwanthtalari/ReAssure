package com.reassure.app.ui.screens.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.db.ScheduleEntity
import com.reassure.app.receivers.SessionAlarmReceiver
import com.reassure.app.ui.components.SectionTitle
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen() {
    val context = LocalContext.current
    val dao = remember { DatabaseProvider.get(context).dao() }
    val scope = rememberCoroutineScope()
    val schedules by dao.schedules().collectAsState(initial = emptyList())

    var title by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(25) }
    var repeat by remember { mutableStateOf("none") }
    val snackbar = remember { SnackbarHostState() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Schedule planner", fontWeight = FontWeight.Bold) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("New scheduled focus", "Plan a session and get a reminder")
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("Hour", hour, Modifier.weight(1f)) { hour = it.coerceIn(0, 23) }
                            Text(":")
                            NumberField("Min", minute, Modifier.weight(1f)) { minute = it.coerceIn(0, 59) }
                            Text("•")
                            NumberField("Min", duration, Modifier.weight(1f)) { duration = it.coerceIn(1, 240) }
                        }
                        Row {
                            listOf("none", "daily", "weekly").forEach { r ->
                                FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r) })
                                Spacer(Modifier.width(6.dp))
                            }
                        }
                        Button(onClick = {
                            if (title.isBlank()) return@Button
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0)
                                if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                            }
                            val item = ScheduleEntity(title = title.trim(), startEpochMs = cal.timeInMillis, durationMinutes = duration, repeat = repeat)
                            val label = title.trim()
                            scope.launch {
                                val id = dao.insertSchedule(item)
                                scheduleAlarm(context, id, label, cal.timeInMillis, duration, repeat)
                                snackbar.showSnackbar("Scheduled $label")
                            }
                            title = ""
                        }) { Icon(Icons.Default.Add, "Add schedule"); Text("Add schedule") }
                    }
                }
            }
            item { SectionTitle("Upcoming", "Your planned sessions") }
            if (schedules.isEmpty()) {
                item {
                    com.reassure.app.ui.components.EmptyState(
                        icon = Icons.Default.CalendarToday,
                        title = "Nothing scheduled",
                        message = "Add a session above to build a consistent routine."
                    )
                }
            }
            items(schedules, key = { it.id }) { s ->
                ListItem(
                    headlineContent = { Text(s.title) },
                    supportingContent = { Text("${java.text.SimpleDateFormat("EEE, d MMM HH:mm", java.util.Locale.US).format(java.util.Date(s.startEpochMs))} • ${s.durationMinutes} min • ${s.repeat}") },
                    trailingContent = {
                        IconButton(onClick = {
                            scope.launch {
                                dao.deleteSchedule(s.id)
                                snackbar.showSnackbar("Removed ${s.title}")
                            }
                        }) { Icon(Icons.Default.Delete, "Delete ${s.title}") }
                    }
                )
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    OutlinedTextField(value = value.toString(), onValueChange = { it.toIntOrNull()?.let(onChange) }, label = { Text(label) }, modifier = modifier, singleLine = true)
}

private fun scheduleAlarm(context: Context, id: Long, title: String, at: Long, duration: Int, repeat: String) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, SessionAlarmReceiver::class.java).apply {
        putExtra("title", "Focus: $title")
        putExtra("text", "$duration minute session starts now")
        putExtra("duration_min", duration)
    }
    val pi = PendingIntent.getBroadcast(context, id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    if (repeat == "daily") am.setRepeating(AlarmManager.RTC_WAKEUP, at, 86_400_000L, pi)
    if (repeat == "weekly") am.setRepeating(AlarmManager.RTC_WAKEUP, at, 7 * 86_400_000L, pi)
}