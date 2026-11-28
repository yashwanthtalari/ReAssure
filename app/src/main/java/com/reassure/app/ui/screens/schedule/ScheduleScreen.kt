package com.reassure.app.ui.screens.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reassure.app.data.db.ScheduleEntity
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.receivers.SessionAlarmReceiver
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.ConfirmDialog
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.ErrorState
import com.reassure.app.ui.components.LoadingState
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.state.UiState
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen() {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }
    val scope = rememberCoroutineScope()
    val scheduleState by repository.schedules.collectAsState(UiState(emptyList<ScheduleEntity>()))

    var title by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(9) }
    var minute by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(25) }
    var repeat by remember { mutableStateOf("none") }
    var scheduleToDelete by remember { mutableStateOf<ScheduleEntity?>(null) }
    val snackbar = remember { SnackbarHostState() }

    AppScreen(title = "Plan", snackbarHostState = snackbar) { padding ->
        LazyColumn(
            Modifier.padding(padding).padding(horizontal = Spacing.Lg),
            contentPadding = PaddingValues(vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            item { SectionTitle("Schedule", "Plan a session and let Assured Focus remind you.") }

            item {
                SectionCard {
                    SectionTitle("New scheduled focus", "Set a start time and a repeat rule")
                    Spacer(Modifier.height(Spacing.Md))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Session title") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(Spacing.Sm))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                    ) {
                        NumberField("Hour", hour, Modifier.weight(1f)) { hour = it.coerceIn(0, 23) }
                        Text(":", style = MaterialTheme.typography.titleLarge)
                        NumberField("Min", minute, Modifier.weight(1f)) { minute = it.coerceIn(0, 59) }
                        Text("•", style = MaterialTheme.typography.bodySmall)
                        NumberField("Length", duration, Modifier.weight(1f)) { duration = it.coerceIn(1, 240) }
                    }
                    Spacer(Modifier.height(Spacing.Sm))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                    ) {
                        listOf("none", "daily", "weekly").forEach { rule ->
                            FilterChip(
                                selected = repeat == rule,
                                onClick = { repeat = rule },
                                label = { Text(rule.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.Md))
                    PrimaryButton(
                        text = "Add schedule",
                        icon = Icons.Default.Add,
                        enabled = title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val label = title.trim()
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, hour)
                                set(Calendar.MINUTE, minute)
                                set(Calendar.SECOND, 0)
                                if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                            }
                            val item = ScheduleEntity(
                                title = label,
                                startEpochMs = cal.timeInMillis,
                                durationMinutes = duration,
                                repeat = repeat
                            )
                            scope.launch {
                                val id = repository.addSchedule(item)
                                scheduleAlarm(context, id, label, cal.timeInMillis, duration, repeat)
                                snackbar.showSnackbar("Scheduled $label")
                            }
                            title = ""
                        }
                    )
                }
            }

            when {
                scheduleState.isLoading -> item { LoadingState("Loading your plan…") }
                scheduleState.error != null -> item { ErrorState(scheduleState.error ?: "Unknown error") }
                else -> {
                    val schedules = scheduleState.data
                    item { SectionTitle("Upcoming", "Your planned sessions") }

                    if (schedules.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.CalendarToday,
                                title = "Nothing scheduled",
                                message = "Add a session above to build a consistent routine."
                            )
                        }
                    }

                    items(schedules, key = { it.id }) { item ->
                        ListItem(
                            headlineContent = {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            },
                            supportingContent = {
                                Text(
                                    "${java.text.SimpleDateFormat("EEE, d MMM HH:mm", java.util.Locale.US).format(java.util.Date(item.startEpochMs))} • ${item.durationMinutes} min • ${item.repeat}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            trailingContent = {
                                IconButton(
                                    onClick = { scheduleToDelete = item },
                                    modifier = Modifier.semantics { contentDescription = "Delete ${item.title}" }
                                ) { Icon(Icons.Default.Delete, contentDescription = null) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

    scheduleToDelete?.let { item ->
        ConfirmDialog(
            title = "Remove ${item.title}?",
            message = "The scheduled reminder and its alarm will be removed.",
            onConfirm = {
                scope.launch {
                    repository.removeSchedule(item.id)
                    snackbar.showSnackbar("Removed ${item.title}")
                }
            },
            onDismiss = { scheduleToDelete = null }
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { it.toIntOrNull()?.let(onChange) },
        label = { Text(label) },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(12.dp)
    )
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
