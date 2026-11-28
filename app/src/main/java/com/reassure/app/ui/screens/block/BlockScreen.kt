package com.reassure.app.ui.screens.block

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.reassure.app.data.db.BlockedAppEntity
import com.reassure.app.data.db.BlockedWebsiteEntity
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.services.WebsiteVpnService
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.ConfirmDialog
import com.reassure.app.ui.components.EmptyState
import com.reassure.app.ui.components.ErrorState
import com.reassure.app.ui.components.LoadingState
import com.reassure.app.ui.components.PermissionCTA
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SecondaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import com.reassure.app.ui.components.SwitchRow
import com.reassure.app.ui.state.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockScreen() {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }
    val scope = rememberCoroutineScope()

    val blockedState by repository.blockedApps.collectAsState(UiState(emptyList<BlockedAppEntity>()))
    val websitesState by repository.websites.collectAsState(UiState(emptyList<BlockedWebsiteEntity>()))
    val blockShorts by repository.blockShorts.collectAsState(initial = false)
    val studyMode by repository.studyModeYt.collectAsState(initial = false)

    var query by remember { mutableStateOf("") }
    val apps = remember { installedApps(context) }
    val filtered = apps.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }

    var newSite by remember { mutableStateOf("") }
    var siteToRemove by remember { mutableStateOf<BlockedWebsiteEntity?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) context.startService(Intent(context, WebsiteVpnService::class.java))
    }

    AppScreen(title = "Controls", snackbarHostState = snackbar) { padding ->
        LazyColumn(
            Modifier.padding(padding).padding(horizontal = Spacing.Lg),
            contentPadding = PaddingValues(vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            item { SectionTitle("Blocking", "Decide what stays out during a focus session.") }

            item {
                PermissionCTA(
                    title = "Accessibility permission",
                    description = "Required to detect distracting apps and short-form content.",
                    buttonLabel = "Open accessibility settings",
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
            }

            when {
                blockedState.isLoading || websitesState.isLoading -> {
                    item { LoadingState("Loading your rules…") }
                }
                blockedState.error != null || websitesState.error != null -> {
                    item { ErrorState(blockedState.error ?: websitesState.error ?: "Unknown error") }
                }
                else -> {
                    val blocked = blockedState.data
                    val websites = websitesState.data

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                            SectionTitle("Blocked apps", "Choose what stays out during focus")
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = { Text("Search apps") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.Search,
                                title = "No apps found",
                                message = "Try a different app name or package."
                            )
                        }
                    }

                    items(filtered.take(80), key = { it.pkg }) { app ->
                        val isBlocked = blocked.any { it.packageName == app.pkg && it.blocked }
                        ListItem(
                            headlineContent = { Text(app.label, style = MaterialTheme.typography.bodyLarge) },
                            supportingContent = { Text(app.pkg, style = MaterialTheme.typography.bodySmall, maxLines = 1) },
                            trailingContent = {
                                Switch(
                                    checked = isBlocked,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            repository.setAppBlocked(BlockedAppEntity(app.pkg, app.label, checked), checked)
                                            snackbar.showSnackbar(if (checked) "Blocked ${app.label}" else "Unblocked ${app.label}")
                                        }
                                    },
                                    modifier = Modifier.semantics { contentDescription = "Block ${app.label}" }
                                )
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    item {
                        SectionCard {
                            SectionTitle("Short-form content", "Reels, Shorts and Spotlight")
                            Spacer(Modifier.height(Spacing.Sm))
                            SwitchRow(
                                label = "Block short-form feeds",
                                subtitle = "Reels, Shorts and Spotlight",
                                checked = blockShorts,
                                onChange = { scope.launch { repository.setBlockShorts(it) } }
                            )
                            SwitchRow(
                                label = "YouTube study mode",
                                subtitle = "Allow only channels you chose",
                                checked = studyMode,
                                onChange = { scope.launch { repository.setStudyModeYt(it) } }
                            )
                        }
                    }

                    item {
                        SectionCard {
                            SectionTitle("Website filtering", "Local DNS filter for selected domains")
                            Spacer(Modifier.height(Spacing.Sm))
                            StatusPill("On-device VPN", PillTone.Neutral)
                            Spacer(Modifier.height(Spacing.Md))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                            ) {
                                OutlinedTextField(
                                    value = newSite,
                                    onValueChange = { newSite = it },
                                    label = { Text("example.com") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                IconButton(
                                    onClick = {
                                        if (newSite.isNotBlank()) {
                                            val domain = newSite.trim()
                                            scope.launch {
                                                repository.addWebsite(domain)
                                                snackbar.showSnackbar("Blocked $domain")
                                            }
                                            newSite = ""
                                        }
                                    },
                                    modifier = Modifier.semantics { contentDescription = "Add website to blocklist" }
                                ) { Icon(Icons.Default.Add, contentDescription = null) }
                            }

                            if (websites.isEmpty()) {
                                EmptyState(
                                    icon = Icons.Default.Shield,
                                    title = "No sites blocked",
                                    message = "Add a domain above to keep it out of your sessions."
                                )
                            } else {
                                websites.forEach { site ->
                                    ListItem(
                                        headlineContent = { Text(site.domain) },
                                        trailingContent = {
                                            IconButton(
                                                onClick = { siteToRemove = site },
                                                modifier = Modifier.semantics { contentDescription = "Remove ${site.domain}" }
                                            ) { Icon(Icons.Default.Delete, contentDescription = null) }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(Spacing.Sm))
                            PrimaryButton(
                                text = "Start website filter",
                                onClick = {
                                    val intent = VpnService.prepare(context)
                                    if (intent != null) vpnLauncher.launch(intent)
                                    else context.startService(Intent(context, WebsiteVpnService::class.java))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    siteToRemove?.let { site ->
        ConfirmDialog(
            title = "Remove ${site.domain}?",
            message = "This domain will no longer be blocked by the website filter.",
            onConfirm = {
                scope.launch {
                    repository.removeWebsite(site.domain)
                    snackbar.showSnackbar("Removed ${site.domain}")
                }
            },
            onDismiss = { siteToRemove = null }
        )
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
