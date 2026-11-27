package com.reassure.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.reassure.app.ui.screens.home.HomeScreen
import com.reassure.app.ui.screens.block.BlockScreen
import com.reassure.app.ui.screens.schedule.ScheduleScreen
import com.reassure.app.ui.screens.settings.SettingsScreen
import com.reassure.app.ui.screens.stats.StatsScreen
import com.reassure.app.ui.screens.rooms.RoomsScreen
import com.reassure.app.ui.theme.ReassureTheme

class MainActivity : ComponentActivity() {
    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* notifications are optional; timer still works without them */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val prefs = remember { com.reassure.app.data.Prefs(this) }
            val dark by prefs.themeDark.collectAsState(initial = false)
            ReassureTheme(dark = dark) {
                ReassureAppNav()
            }
        }
    }
}

@Composable
fun ReassureAppNav() {
    val navController = rememberNavController()
    val items = listOf("home", "stats", "block", "schedule", "rooms", "settings")
    val labels = listOf("Focus", "Stats", "Block", "Schedule", "Rooms", "Settings")
    val icons = listOf(
        Icons.Default.Timer, Icons.Default.BarChart, Icons.Default.Block,
        Icons.Default.CalendarToday, Icons.Default.Groups, Icons.Default.Settings
    )
    Scaffold(
        bottomBar = {
            NavigationBar {
                val current = navController.currentBackStackEntryAsState().value?.destination?.route
                items.forEachIndexed { i, route ->
                    NavigationBarItem(
                        selected = current == route,
                        onClick = { navController.navigate(route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(icons[i], contentDescription = labels[i]) },
                        label = { Text(labels[i]) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(navController) }
            composable("stats") { StatsScreen() }
            composable("block") { BlockScreen() }
            composable("schedule") { ScheduleScreen() }
            composable("rooms") { RoomsScreen() }
            composable("settings") { SettingsScreen() }
        }
    }
}