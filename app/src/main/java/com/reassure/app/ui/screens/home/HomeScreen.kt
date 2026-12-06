package com.reassure.app.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.reassure.app.data.db.FocusSessionEntity
import com.reassure.app.data.insights.FocusInsights
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SecondaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import com.reassure.app.ui.components.Stepper
import com.reassure.app.ui.state.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: NavController, vm: TimerViewModel = viewModel()) {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }

    var tab by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(25) }
    var strictOverride by remember { mutableStateOf<Boolean?>(null) }
    var tag by remember { mutableStateOf("Study") }

    val remaining by vm.remaining.collectAsState()
    val state by vm.state.collectAsState()
    val sessionState by repository.sessions.collectAsState(UiState(emptyList<FocusSessionEntity>()))
    val goal by repository.dailyGoal.collectAsState(120)
    val defaultStrict by repository.strictMode.collectAsState(initial = false)
    val stopwatch = tab == 1
    val strict = !stopwatch && (strictOverride ?: defaultStrict)
    val total = if (state.durationMs > 0) state.durationMs else minutes * 60_000L
    val progress by animateFloatAsState(
        when {
            state.running && state.type == "stopwatch" ->
                (remaining % 60_000L).toFloat() / 60_000f
            total > 0 -> (remaining.toFloat() / total).coerceIn(0f, 1f)
            else -> 1f
        }
    )

    val todayMinutes = FocusInsights.completedMinutesToday(sessionState.data)
    val lastSession = FocusInsights.lastCompletedSession(sessionState.data)

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun notify(message: String) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { snackbar.showSnackbar(message) }
    }

    AppScreen(title = "Assured Focus", snackbarHostState = snackbar) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            SectionTitle("Focus session", "Choose a mode, then protect one block of time.")

            SectionCard {
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    listOf("Focus", "Stopwatch", "Pomodoro").forEachIndexed { i, label ->
                        Tab(
                            selected = tab == i,
                            onClick = {
                                tab = i
                                if (i == 2) minutes = 25
                            },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }
            }

            SectionCard(accent = true) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md)
                ) {
                    SectionTitle(
                        title = when (tab) {
                            0 -> "Focus timer"
                            1 -> "Stopwatch"
                            else -> "Pomodoro"
                        },
                        subtitle = "Build consistency, one session at a time"
                    )

                    val status = when {
                        state.running && state.paused -> "Paused" to PillTone.Warning
                        state.running -> "In progress" to PillTone.Primary
                        else -> "Ready" to PillTone.Neutral
                    }
                    StatusPill(status.first, status.second)

                    TimerDial(
                        progress = progress,
                        time = vm.format(remaining),
                        paused = state.paused,
                        label = when {
                            state.paused -> "Paused"
                            state.running && state.type == "stopwatch" -> "Elapsed"
                            else -> "Time remaining"
                        }
                    )

                    if (!state.running) {
                        if (!stopwatch) {
                            Text("Quick presets", style = MaterialTheme.typography.labelLarge)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                listOf(15, 25, 50, 90).forEachIndexed { index, preset ->
                                    if (index > 0) Spacer(Modifier.width(Spacing.Sm))
                                    FilterChip(
                                        selected = minutes == preset,
                                        onClick = { minutes = preset },
                                        label = { Text("$preset m", style = MaterialTheme.typography.labelLarge) }
                                    )
                                }
                            }

                            Stepper(
                                value = "$minutes min",
                                onDecrease = { minutes = (minutes - 5).coerceAtLeast(1) },
                                onIncrease = { minutes = (minutes + 5).coerceAtMost(180) },
                                decreaseLabel = "Decrease duration",
                                increaseLabel = "Increase duration",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Study", "Work", "Reading").forEachIndexed { index, item ->
                                if (index > 0) Spacer(Modifier.width(Spacing.Sm))
                                FilterChip(
                                    selected = tag == item,
                                    onClick = { tag = item },
                                    label = { Text(item, style = MaterialTheme.typography.labelLarge) }
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = strict,
                                onCheckedChange = { strictOverride = it },
                                enabled = !stopwatch
                            )
                            Text(
                                if (stopwatch) "Strict mode is unavailable for stopwatches"
                                else "Strict mode — no early exit",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (stopwatch) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (!state.running) {
                        PrimaryButton(
                            text = "Start session",
                            icon = Icons.Default.PlayArrow,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val type = when (tab) {
                                    0 -> "focus"
                                    1 -> "stopwatch"
                                    else -> "pomodoro"
                                }
                                val duration = if (type == "stopwatch") 0L else minutes * 60_000L
                                vm.start(duration, type, strict, tag)
                                notify("$tag session started")
                            }
                        )
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.Md)
                        ) {
                            if (state.paused) {
                                PrimaryButton(
                                    text = "Resume",
                                    icon = Icons.Default.PlayArrow,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.resume(); notify("Session resumed") }
                                )
                            } else {
                                PrimaryButton(
                                    text = "Pause",
                                    icon = Icons.Default.Pause,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.pause(); notify("Session paused") }
                                )
                            }
                            SecondaryButton(
                                text = "Stop",
                                icon = Icons.Default.Stop,
                                modifier = Modifier.weight(1f),
                                enabled = !strict,
                                onClick = { vm.stop(); notify("Session stopped") }
                            )
                        }
                    }
                }
            }

            SectionCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("Today's momentum", "Small wins add up")
                    StatusPill(
                        if (todayMinutes >= goal) "Goal met" else "Building",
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
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "$todayMinutes of $goal min",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(Spacing.Xs))
                Text(
                    lastSession?.let { session ->
                        "Last session: ${session.durationMinutes} min · ${session.tag ?: "Untagged"}"
                    } ?: "Complete a session to start your momentum.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TimerDial(progress: Float, time: String, paused: Boolean, label: String) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val indicator = if (paused) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val arcBox = Size(size.width - stroke, size.height - stroke)
            val offset = Offset(stroke / 2, stroke / 2)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = offset,
                size = arcBox,
                style = Stroke(stroke)
            )
            drawArc(
                color = indicator,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = offset,
                size = arcBox,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                time,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "'tnum'"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
