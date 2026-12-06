package com.reassure.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.PermissionCTA
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import com.reassure.app.ui.components.Stepper
import com.reassure.app.ui.components.SwitchRow
import com.reassure.app.util.PermissionIntents
import com.reassure.app.util.PermissionStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repository = remember { AssuredRepository(context) }
    val scope = rememberCoroutineScope()
    val strict by repository.strictMode.collectAsState(initial = false)
    val pro by repository.pro.collectAsState(initial = false)
    val goal by repository.dailyGoal.collectAsState(initial = 120)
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

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = PermissionStatus.read(context)
        if (!granted) {
            runCatching { context.startActivity(PermissionIntents.notifications(context)) }
        }
    }

    AppScreen(title = "Settings") { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            SectionTitle("Preferences", "Set your defaults once and stick with them.")

            SectionCard {
                SectionTitle("Focus defaults", "Applied to new sessions")
                Spacer(Modifier.height(Spacing.Md))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark theme", style = MaterialTheme.typography.bodyLarge)
                    StatusPill("Always on", PillTone.Success)
                }
                SwitchRow(
                    label = "Strict mode by default",
                    subtitle = "Blocks early exit during focus sessions",
                    checked = strict,
                    onChange = { scope.launch { repository.setStrictMode(it) } }
                )
                Spacer(Modifier.height(Spacing.Sm))
                Text("Daily goal", style = MaterialTheme.typography.bodyLarge)
                Stepper(
                    value = "$goal min",
                    onDecrease = { scope.launch { repository.setDailyGoal((goal - 15).coerceAtLeast(15)) } },
                    onIncrease = { scope.launch { repository.setDailyGoal((goal + 15).coerceAtMost(480)) } },
                    decreaseLabel = "Decrease daily goal",
                    increaseLabel = "Increase daily goal",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionCard {
                SectionTitle("Subscription", "Demo only")
                Spacer(Modifier.height(Spacing.Sm))
                StatusPill(
                    text = if (pro) "Pro active (demo)" else "Free plan",
                    tone = if (pro) PillTone.Success else PillTone.Neutral
                )
                Spacer(Modifier.height(Spacing.Md))
                PrimaryButton(
                    text = if (pro) "Manage Pro (demo)" else "Unlock Pro (demo)",
                    onClick = { scope.launch { repository.setPro(!pro) } }
                )
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "No purchase is made. A production release must validate a Google Play " +
                        "Billing purchase token on a server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionTitle("Permissions", "Assured Focus reads these states from Android")

            PermissionCTA(
                title = "Notifications",
                description = if (permissions.notifications) {
                    "Enabled. Session progress and reminders can appear."
                } else {
                    "Session progress and schedule reminders need notification access."
                },
                buttonLabel = if (permissions.notifications) "Open notification settings" else "Allow notifications",
                status = if (permissions.notifications) "Granted" else "Needed",
                statusTone = if (permissions.notifications) PillTone.Success else PillTone.Warning,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(PermissionIntents.notifications(context))
                    }
                }
            )

            PermissionCTA(
                title = "Usage access",
                description = if (permissions.usageAccess) {
                    "Granted. Stats shows real screen time from this device."
                } else {
                    "Needed for screen-time totals and the app usage list. " +
                        "App content is never read."
                },
                buttonLabel = "Open usage access",
                status = if (permissions.usageAccess) "Granted" else "Needed",
                statusTone = if (permissions.usageAccess) PillTone.Success else PillTone.Warning,
                onClick = { context.startActivity(PermissionIntents.usageAccess()) }
            )

            PermissionCTA(
                title = "Accessibility service",
                description = if (permissions.accessibility) {
                    "Enabled. Restricted apps can be detected during a session."
                } else {
                    "Lets Assured Focus detect distracting apps while a session runs."
                },
                buttonLabel = "Open accessibility settings",
                status = if (permissions.accessibility) "Enabled" else "Needed",
                statusTone = if (permissions.accessibility) PillTone.Success else PillTone.Warning,
                onClick = { context.startActivity(PermissionIntents.accessibility()) }
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionCTA(
                    title = "Exact alarms",
                    description = if (permissions.exactAlarms) {
                        "Allowed. Scheduled sessions start on time."
                    } else {
                        "Without this, scheduled sessions may start a few minutes late."
                    },
                    buttonLabel = "Open alarm settings",
                    status = if (permissions.exactAlarms) "Granted" else "Optional",
                    statusTone = if (permissions.exactAlarms) PillTone.Success else PillTone.Neutral,
                    onClick = {
                        PermissionIntents.exactAlarms(context)?.let { context.startActivity(it) }
                            ?: context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                    }
                )
            }

            SectionCard {
                SectionTitle("Privacy", "Everything stays on this device")
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "Focus sessions, block rules and usage summaries are stored locally. " +
                        "There is no account, no analytics SDK and no server call.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                "Assured Focus v1.0.0 • Personal productivity project",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
