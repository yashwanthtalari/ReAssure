package com.reassure.app.ui.screens.rooms

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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
    var rooms by remember { mutableStateOf(listOf(Room("FOCUS-4821", "Deep Work Crew", 6, 25, true), Room("STUDY-1190", "Exam Prep", 3, 50, false))) }
    var joined by remember { mutableStateOf<String?>(null) }
    var elapsed by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }

    LaunchedEffect(joined) {
        if (joined == null) return@LaunchedEffect
        while (true) { delay(1000); elapsed++ }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Focus rooms", fontWeight = FontWeight.Bold) }) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Create a room", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (name.isBlank()) return@Button
                            rooms = rooms + Room("ROOM-${Random.nextInt(1000, 9999)}", name.trim(), 1, 25, false)
                            name = ""
                        }) { Icon(Icons.Default.Add, null); Text("Create") }
                    }
                }
            }
            joined?.let { code ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Live session: $code", style = MaterialTheme.typography.titleMedium)
                            Text("Elapsed ${elapsed / 60}m ${elapsed % 60}s")
                            LinearProgressIndicator(progress = { (elapsed % 1500) / 1500f }, Modifier.fillMaxWidth().padding(top = 8.dp))
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { joined = null; elapsed = 0 }) { Text("Leave room") }
                        }
                    }
                }
            }
            item { Text("Open rooms", style = MaterialTheme.typography.titleMedium) }
            items(rooms, key = { it.code }) { room ->
                ListItem(
                    headlineContent = { Text(room.name) },
                    supportingContent = { Text("${room.code} • ${room.participants} members • ${room.minutes} min") },
                    trailingContent = {
                        Button(onClick = { joined = room.code }) { Text(if (joined == room.code) "Joined" else "Join") }
                    }
                )
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Leaderboard (this week)", style = MaterialTheme.typography.titleMedium)
                        listOf("Alex – 640 min", "Priya – 575 min", "You – 420 min", "Sam – 390 min").forEachIndexed { i, s ->
                            Text("${i + 1}. $s", fontWeight = if (s.contains("You")) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
}