package com.reassure.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.reassure.app.data.repository.AssuredRepository
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.PermissionCTA
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SecondaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import com.reassure.app.ui.components.Stepper
import com.reassure.app.ui.components.SwitchRow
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
                    subtitle = "Blocks early exit during focus",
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
                    "Production builds must validate a Google Play Billing purchase token on a server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionTitle("Permissions", "Grant only what you want to use")

            PermissionCTA(
                title = "Accessibility service",
                description = "Lets Assured Focus detect distracting apps during a session.",
                buttonLabel = "Open accessibility settings",
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )

            PermissionCTA(
                title = "Usage access",
                description = "Needed for the screen-time view. App content is never read.",
                buttonLabel = "Open usage access",
                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            )

            SectionCard {
                SectionTitle("Advanced permissions", "Only needed for overlay or system-level behaviour")
                Spacer(Modifier.height(Spacing.Sm))
                SecondaryButton(
                    text = "Display over other apps",
                    icon = Icons.Default.Settings,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                )
                Spacer(Modifier.height(Spacing.Sm))
                SecondaryButton(
                    text = "Modify system settings",
                    icon = Icons.Default.Settings,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    }
                )
            }

            SectionCard {
                SectionTitle("Assured companion", "A nudge, not a notification storm")
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "Motivational reminders are generated from your streaks and missed goals.",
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
