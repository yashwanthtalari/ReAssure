package com.reassure.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reassure.app.data.Prefs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val strict by prefs.strictMode.collectAsState(initial = false)
    val pro by prefs.pro.collectAsState(initial = false)
    val goal by prefs.dailyGoal.collectAsState(initial = 120)

    Scaffold(topBar = { TopAppBar(title = { Text("Settings", fontWeight = FontWeight.Bold) }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Preferences", style = MaterialTheme.typography.titleMedium)
                    Text("Dark theme: always on", color = MaterialTheme.colorScheme.onSurface)
                    ToggleRow("Strict mode by default", strict) { scope.launch { prefs.set(Prefs.STRICT_MODE, it) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily goal: $goal min", Modifier.weight(1f))
                        IconButton(onClick = { scope.launch { prefs.setInt(Prefs.DAILY_GOAL_MIN, (goal - 15).coerceAtLeast(15)) } }) { Icon(Icons.Default.Remove, "Decrease daily goal") }
                        IconButton(onClick = { scope.launch { prefs.setInt(Prefs.DAILY_GOAL_MIN, (goal + 15).coerceAtMost(480)) } }) { Icon(Icons.Default.Add, "Increase daily goal") }
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Subscription", style = MaterialTheme.typography.titleMedium)
                    Text(if (pro) "Reassure Pro is active" else "Free plan", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { scope.launch { prefs.set(Prefs.PRO, !pro) } }) {
                        Text(if (pro) "Restore / manage (demo)" else "Unlock Pro (demo)")
                    }
                    Text("Production builds should validate a Google Play Billing purchase token on a server.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Permissions", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Accessibility service") }
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Usage access") }
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }) { Text("Display over other apps") }
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text("Modify system settings") }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Rega companion", style = MaterialTheme.typography.titleMedium)
                    Text("Motivational reminders are generated from your streaks and missed goals.")
                }
            }
            Text("Reassure v1.0.0 • Personal productivity project", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = onChange)
    }
}