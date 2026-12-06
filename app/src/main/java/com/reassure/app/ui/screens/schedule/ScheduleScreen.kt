package com.reassure.app.ui.screens.schedule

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.reassure.app.data.db.ScheduleEntity
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.data.schedule.SchedulePlanner
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.ConfirmDialog
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.ErrorState
import com.reassure.app.ui.components.LoadingState
import com.reassure.app.ui.components.PermissionCTA
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.state.UiState
import com.reassure.app.util.PermissionIntents
import com.reassure.app.util.PermissionStatus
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissions by remember { mutableStateOf(PermissionStatus.read(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionStatus.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AppScreen(title = "Plan", snackbarHostState = snackbar) { padding ->
        LazyColumn(
            Modifier.padding(padding).padding(horizontal = Spacing.Lg),
            contentPadding = PaddingValues(vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            item { SectionTitle("Schedule", "Plan a session and let Assured Focus remind you.") }

            if (!permissions.exactAlarms) {
                item {
                    PermissionCTA(
                        title = "Exact alarms",
                        description = "Without this, planned sessions may start a few minutes late. " +
                            "Allow alarms and reminders for on-time starts.",
                        buttonLabel = "Allow exact alarms",
                        onClick = {
                            PermissionIntents.exactAlarms(context)?.let { context.startActivity(it) }
                        }
                    )
                }
            }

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
                                repository.addSchedule(item)
                                snackbar.showSnackbar(
                                    if (permissions.exactAlarms) "Scheduled $label"
                                    else "Scheduled $label — enable exact alarms for on-time starts"
                                )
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

                    val ordered = schedules.sortedBy {
                        SchedulePlanner.nextOccurrence(it) ?: Long.MAX_VALUE
                    }
                    items(ordered, key = { it.id }) { item ->
                        val next = SchedulePlanner.nextOccurrence(item)
                        ListItem(
                            headlineContent = {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            },
                            supportingContent = {
                                val whenText = when {
                                    next != null -> "Next: ${formatWhen(next)}"
                                    SchedulePlanner.isExpired(item) -> "Finished"
                                    else -> formatWhen(item.startEpochMs)
                                }
                                Text(
                                    "$whenText • ${item.durationMinutes} min • ${item.repeat}",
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

private fun formatWhen(epochMs: Long): String =
    java.text.SimpleDateFormat("EEE, d MMM HH:mm", java.util.Locale.US)
        .format(java.util.Date(epochMs))
