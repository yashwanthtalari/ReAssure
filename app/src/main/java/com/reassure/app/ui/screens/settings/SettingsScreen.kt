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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.reassure.app.data.Prefs
import com.reassure.app.ui.components.AppScreen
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
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val strict by prefs.strictMode.collectAsState(initial = false)
    val pro by prefs.pro.collectAsState(initial = false)
    val goal by prefs.dailyGoal.collectAsState(initial = 120)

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
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Dark theme", style = MaterialTheme.typography.bodyLarge)
                    StatusPill("Always on", PillTone.Success)
                }
                SwitchRow(
                    label = "Strict mode by default",
                    subtitle = "Blocks early exit during focus",
                    checked = strict,
                    onChange = { scope.launch { prefs.set(Prefs.STRICT_MODE, it) } }
                )
                Spacer(Modifier.height(Spacing.Sm))
                Text("Daily goal", style = MaterialTheme.typography.bodyLarge)
                Stepper(
                    value = "$goal min",
                    onDecrease = { scope.launch { prefs.setInt(Prefs.DAILY_GOAL_MIN, (goal - 15).coerceAtLeast(15)) } },
                    onIncrease = { scope.launch { prefs.setInt(Prefs.DAILY_GOAL_MIN, (goal + 15).coerceAtMost(480)) } },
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
                    onClick = { scope.launch { prefs.set(Prefs.PRO, !pro) } }
                )
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "Production builds must validate a Google Play Billing purchase token on a server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard {
                SectionTitle("Permissions", "Grant only what you want to use")
                Spacer(Modifier.height(Spacing.Sm))
                SecondaryButton(
                    text = "Accessibility service",
                    icon = Icons.Default.Settings,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
                Spacer(Modifier.height(Spacing.Sm))
                SecondaryButton(
                    text = "Usage access",
                    icon = Icons.Default.Settings,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                )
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
                SectionTitle("Rega companion", "A nudge, not a notification storm")
                Spacer(Modifier.height(Spacing.Sm))
                Text(
                    "Motivational reminders are generated from your streaks and missed goals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                "ReGain v1.0.0 • Personal productivity project",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
