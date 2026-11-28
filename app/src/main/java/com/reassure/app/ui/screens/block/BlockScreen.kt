package com.reassure.app.ui.screens.block

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.reassure.app.data.Prefs
import com.reassure.app.data.db.BlockedAppEntity
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.services.WebsiteVpnService
import com.reassure.app.ui.components.SectionTitle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockScreen() {
    val context = LocalContext.current
    val dao = remember { DatabaseProvider.get(context).dao() }
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val blocked by dao.blockedApps().collectAsState(initial = emptyList())
    val websites by dao.blockedWebsites().collectAsState(initial = emptyList())
    val blockShorts by prefs.blockShorts.collectAsState(initial = false)
    val studyMode by prefs.studyModeYt.collectAsState(initial = false)

    var query by remember { mutableStateOf("") }
    val apps = remember { installedApps(context) }
    val filtered = apps.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }

    var newSite by remember { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) context.startService(Intent(context, WebsiteVpnService::class.java))
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Blocking & restrictions", fontWeight = FontWeight.Bold) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle("Accessibility permission", "Required to detect and block distracting apps and short-form content.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text("Open accessibility settings")
                        }
                    }
                }
            }
            item {
                Column {
                    SectionTitle("Blocked apps", "Choose what stays out during focus")
                    OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search apps") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }
            items(filtered.take(80), key = { it.pkg }) { app ->
                val isBlocked = blocked.any { it.packageName == app.pkg && it.blocked }
                ListItem(
                    headlineContent = { Text(app.label) },
                    supportingContent = { Text(app.pkg, style = MaterialTheme.typography.bodySmall) },
                    trailingContent = {
                        Switch(checked = isBlocked, onCheckedChange = { checked ->
                            scope.launch {
                                dao.upsertBlockedApp(BlockedAppEntity(app.pkg, app.label, checked))
                                if (!checked) dao.unblockApp(app.pkg)
                            }
                        })
                    }
                )
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle("Short-form content", "Reels, Shorts and Spotlight")
                        ToggleRow("Block Reels / Shorts / Spotlight", blockShorts) { scope.launch { prefs.set(Prefs.BLOCK_SHORTS, it) } }
                        ToggleRow("YouTube study mode (allowed channels only)", studyMode) { scope.launch { prefs.set(Prefs.STUDY_MODE_YT, it) } }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle("Website blocking", "Uses a local VPN filter to block DNS lookups for selected domains.")
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newSite, onValueChange = { newSite = it }, label = { Text("example.com") }, modifier = Modifier.weight(1f), singleLine = true)
                            IconButton(onClick = {
                                if (newSite.isNotBlank()) {
                                    val domain = newSite.trim()
                                    scope.launch {
                                        dao.upsertWebsite(com.reassure.app.data.db.BlockedWebsiteEntity(domain))
                                        snackbar.showSnackbar("Blocked $domain")
                                    }
                                    newSite = ""
                                }
                            }) { Icon(Icons.Default.Add, "Add website to blocklist") }
                        }
                        websites.forEach { w ->
                            ListItem(headlineContent = { Text(w.domain) }, trailingContent = {
                                IconButton(onClick = {
                                    scope.launch {
                                        dao.removeWebsite(w.domain)
                                        snackbar.showSnackbar("Removed ${w.domain}")
                                    }
                                }) { Icon(Icons.Default.Delete, "Remove ${w.domain}") }
                            })
                        }
                        Button(onClick = {
                            val intent = VpnService.prepare(context)
                            if (intent != null) vpnLauncher.launch(intent) else context.startService(Intent(context, WebsiteVpnService::class.java))
                        }) { Text("Start website filter") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = onChange)
    }
}

private data class AppInfo(val pkg: String, val label: String)

private fun installedApps(context: Context): List<AppInfo> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    return pm.queryIntentActivities(intent, 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }
        .sortedBy { it.label }
}