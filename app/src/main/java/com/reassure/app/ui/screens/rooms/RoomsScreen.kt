package com.reassure.app.ui.screens.rooms

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.reassure.app.ui.components.AppScreen
import com.reassure.app.ui.components.PillTone
import com.reassure.app.ui.components.PrimaryButton
import com.reassure.app.ui.components.SecondaryButton
import com.reassure.app.ui.components.SectionCard
import com.reassure.app.ui.components.SectionTitle
import com.reassure.app.ui.components.Spacing
import com.reassure.app.ui.components.StatusPill
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

data class Room(val code: String, val name: String, val participants: Int, val minutes: Int, val active: Boolean)

/**
 * Local demonstration of multiplayer focus rooms. A production build would connect
 * to an authoritative backend over WebSockets / Firestore; this screen models the
 * observable client-side contract (create, join, live state, leaderboard).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen() {
    var rooms by remember {
        mutableStateOf(
            listOf(
                Room("FOCUS-4821", "Deep Work Crew", 6, 25, true),
                Room("STUDY-1190", "Exam Prep", 3, 50, false)
            )
        )
    }
    var joined by remember { mutableStateOf<String?>(null) }
    var elapsed by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(joined) {
        if (joined == null) return@LaunchedEffect
        while (true) {
            delay(1000)
            elapsed++
        }
    }

    AppScreen(title = "Rooms", snackbarHostState = snackbar) { padding ->
        LazyColumn(
            Modifier.padding(padding).padding(horizontal = Spacing.Lg),
            contentPadding = PaddingValues(vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionTitle("Focus rooms", "Work alongside other people, quietly.")
                    StatusPill("Local demo", PillTone.Neutral)
                }
            }

            item {
                SectionCard {
                    SectionTitle("Create a room", "Start a shared focus block")
                    Spacer(Modifier.height(Spacing.Md))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Room name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(Spacing.Md))
                    PrimaryButton(
                        text = "Create room",
                        icon = Icons.Default.Add,
                        enabled = name.isNotBlank(),
                        onClick = {
                            val label = name.trim()
                            val code = "ROOM-${Random.nextInt(1000, 9999)}"
                            rooms = rooms + Room(code, label, 1, 25, false)
                            name = ""
                            scope.launch { snackbar.showSnackbar("Created $label") }
                        }
                    )
                }
            }

            joined?.let { code ->
                item {
                    SectionCard(accent = true) {
                        SectionTitle("Live session", "Room $code")
                        Spacer(Modifier.height(Spacing.Sm))
                        StatusPill("In progress", PillTone.Primary)
                        Spacer(Modifier.height(Spacing.Md))
                        Text(
                            "${elapsed / 60}m ${elapsed % 60}s",
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LinearProgressIndicator(
                            progress = { (elapsed % 1500) / 1500f },
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.Sm),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.height(Spacing.Md))
                        SecondaryButton(
                            text = "Leave room",
                            onClick = {
                                joined = null
                                elapsed = 0
                                scope.launch { snackbar.showSnackbar("Left $code") }
                            }
                        )
                    }
                }
            }

            item { SectionTitle("Open rooms", "Join a room to see the live timer") }

            items(rooms, key = { it.code }) { room ->
                ListItem(
                    headlineContent = {
                        Text(room.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    },
                    supportingContent = {
                        Text(
                            "${room.code} • ${room.participants} members • ${room.minutes} min",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    leadingContent = { Icon(Icons.Default.Groups, contentDescription = null) },
                    trailingContent = {
                        if (joined == room.code) {
                            StatusPill("Joined", PillTone.Success)
                        } else {
                            SecondaryButton(
                                text = "Join",
                                onClick = {
                                    joined = room.code
                                    elapsed = 0
                                    scope.launch { snackbar.showSnackbar("Joined ${room.name}") }
                                }
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            item {
                SectionCard {
                    SectionTitle("Leaderboard", "This week")
                    Spacer(Modifier.height(Spacing.Sm))
                    listOf("Alex – 640 min", "Priya – 575 min", "You – 420 min", "Sam – 390 min")
                        .forEachIndexed { index, entry ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = Spacing.Xs),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${index + 1}. $entry",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (entry.contains("You")) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                }
            }
        }
    }
}
