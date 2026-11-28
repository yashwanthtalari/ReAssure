package com.reassure.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.vector.ImageVector

/** Typed destinations replace loose route strings scattered across the UI. */
sealed class AssuredDestination(
    val route: String,
    val label: String,
    val title: String,
    val icon: ImageVector
) {
    object Focus : AssuredDestination("home", "Focus", "Assured Focus", Icons.Default.Timer)
    object Stats : AssuredDestination("stats", "Stats", "Stats", Icons.Default.BarChart)
    object Controls : AssuredDestination("block", "Block", "Controls", Icons.Default.Block)
    object Plan : AssuredDestination("schedule", "Plan", "Plan", Icons.Default.CalendarToday)
    object Rooms : AssuredDestination("rooms", "Rooms", "Rooms", Icons.Default.Groups)
    object Settings : AssuredDestination("settings", "Settings", "Settings", Icons.Default.Settings)

    companion object {
        val all = listOf(Focus, Stats, Controls, Plan, Rooms, Settings)
        val start = Focus
    }
}
