package com.reassure.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.reassure.app.ui.navigation.AssuredDestination
import com.reassure.app.ui.screens.block.BlockScreen
import com.reassure.app.ui.screens.home.HomeScreen
import com.reassure.app.ui.screens.rooms.RoomsScreen
import com.reassure.app.ui.screens.schedule.ScheduleScreen
import com.reassure.app.ui.screens.settings.SettingsScreen
import com.reassure.app.ui.screens.stats.StatsScreen
import com.reassure.app.ui.theme.AssuredFocusTheme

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
            AssuredFocusTheme {
                AssuredFocusAppNav()
            }
        }
    }
}

@Composable
fun AssuredFocusAppNav() {
    val navController = rememberNavController()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { AppNavigationBar(navController) }
    ) { padding ->
        NavHost(
            navController,
            startDestination = AssuredDestination.start.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(AssuredDestination.Focus.route) { HomeScreen(navController) }
            composable(AssuredDestination.Stats.route) { StatsScreen() }
            composable(AssuredDestination.Controls.route) { BlockScreen() }
            composable(AssuredDestination.Plan.route) { ScheduleScreen() }
            composable(AssuredDestination.Rooms.route) { RoomsScreen() }
            composable(AssuredDestination.Settings.route) { SettingsScreen() }
        }
    }
}

@Composable
private fun AppNavigationBar(navController: NavHostController) {
    val current = navController.currentBackStackEntryAsState().value?.destination?.route
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp
    ) {
        AssuredDestination.all.forEach { destination ->
            NavigationBarItem(
                selected = current == destination.route,
                onClick = {
                    navController.navigate(destination.route) {
                        popUpTo(AssuredDestination.Focus.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(destination.icon, contentDescription = destination.label) },
                label = {
                    Text(
                        destination.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (current == destination.route) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
