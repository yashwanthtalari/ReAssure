package com.reassure.app.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: NavController, vm: TimerViewModel = viewModel()) {
    var tab by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(25) }
    var strict by remember { mutableStateOf(false) }
    var tag by remember { mutableStateOf("Study") }
    val remaining by vm.remaining.collectAsState()
    val state by vm.state.collectAsState()
    val total = if (state.durationMs > 0) state.durationMs else minutes * 60_000L
    val progress by animateFloatAsState(if (total > 0) (remaining.toFloat() / total) else 1f)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun notify(message: String) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { snackbar.showSnackbar(message) }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Reassure", fontWeight = FontWeight.Bold) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TabRow(selectedTabIndex = tab) {
                listOf("Focus", "Stopwatch", "Pomodoro").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }

            SectionCard {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    SectionTitle(
                        title = when (tab) { 0 -> "Focus timer"; 1 -> "Stopwatch"; else -> "Pomodoro" },
                        subtitle = "Build consistency, one session at a time"
                    )
                    Spacer(Modifier.height(16.dp))
                    TimerDial(progress, vm.format(remaining), state.paused)
                    Spacer(Modifier.height(16.dp))
                    if (!state.running) {
                        DurationPicker(minutes, { minutes = it })
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            FilterChip(selected = tag == "Study", onClick = { tag = "Study" }, label = { Text("Study") })
                            Spacer(Modifier.width(8.dp))
                            FilterChip(selected = tag == "Work", onClick = { tag = "Work" }, label = { Text("Work") })
                            Spacer(Modifier.width(8.dp))
                            FilterChip(selected = tag == "Reading", onClick = { tag = "Reading" }, label = { Text("Reading") })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
                            Checkbox(checked = strict, onCheckedChange = { strict = it })
                            Text("Strict mode (no early exit)")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (!state.running) {
                            Button(onClick = {
                                val type = when (tab) { 0 -> "focus"; 1 -> "stopwatch"; else -> "pomodoro" }
                                vm.start(minutes * 60_000L, type, strict, tag)
                                notify("$tag session started")
                            }) { Icon(Icons.Default.PlayArrow, "Start"); Spacer(Modifier.width(4.dp)); Text("Start focus") }
                        } else {
                            if (state.paused) Button(onClick = { vm.resume(); notify("Session resumed") }) {
                                Icon(Icons.Default.PlayArrow, "Resume"); Text("Resume")
                            } else Button(onClick = { vm.pause(); notify("Session paused") }) {
                                Icon(Icons.Default.Pause, "Pause"); Text("Pause")
                            }
                            Spacer(Modifier.width(12.dp))
                            OutlinedButton(onClick = { vm.stop(); notify("Session stopped") }, enabled = !strict) {
                                Icon(Icons.Default.Stop, "Stop"); Text("Stop")
                            }
                        }
                    }
                }
            }

            SectionCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, "Focus music")
                    Spacer(Modifier.width(8.dp))
                    Text("Focus music", Modifier.weight(1f))
                    var enabled by remember { mutableStateOf(true) }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        }
    }
}

@Composable
private fun TimerDial(progress: Float, time: String, paused: Boolean) {
    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            drawArc(
                color = androidx.compose.ui.graphics.Color(0xFF2A2A2A),
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke)
            )
            drawArc(
                color = if (paused) androidx.compose.ui.graphics.Color(0xFF4ADE80) else androidx.compose.ui.graphics.Color(0xFF2E7D32),
                startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                time,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "'tnum'"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(if (paused) "Paused" else "Ready / Running", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DurationPicker(minutes: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        IconButton(onClick = { onChange((minutes - 5).coerceAtLeast(1)) }) { Icon(Icons.Default.Remove, "Decrease duration") }
        Text("$minutes min", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = { onChange((minutes + 5).coerceAtMost(180)) }) { Icon(Icons.Default.Add, "Increase duration") }
    }
}