package com.lockedin.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lockedin.app.data.Repo
import com.lockedin.app.data.StateStore
import com.lockedin.app.service.FocusTimerService
import com.lockedin.app.ui.screens.AppsScreen
import com.lockedin.app.ui.screens.HomeScreen
import com.lockedin.app.ui.screens.PlansScreen
import com.lockedin.app.ui.screens.ProfileScreen
import com.lockedin.app.ui.screens.SettingsScreen
import com.lockedin.app.ui.screens.StatsScreen

object Routes {
    const val HOME = "home"
    const val APPS = "apps"
    const val STATS = "stats"
    const val PLANS = "plans"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem(Routes.HOME, "Home", Icons.Filled.Home),
    NavItem(Routes.APPS, "Apps", Icons.Filled.Apps),
    NavItem(Routes.STATS, "Stats", Icons.Filled.Insights),
    NavItem(Routes.PLANS, "Plans", Icons.Filled.Event),
    NavItem(Routes.PROFILE, "You", Icons.Filled.Person),
)

@Composable
fun LockedInApp() {
    val nav = rememberNavController()
    val ctx = LocalContext.current

    val notifLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        StateStore.loadIntoMemorySanitized()
        Repo.evaluateSchedules()
        FocusTimerService.startIfSessionActive(ctx)
    }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Routes.HOME

    Scaffold(
        bottomBar = {
            if (route != Routes.SETTINGS) {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = route == item.route,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.HOME) { HomeScreen(onNavigate = { nav.navigate(it) }) }
            composable(Routes.APPS) { AppsScreen() }
            composable(Routes.STATS) { StatsScreen() }
            composable(Routes.PLANS) { PlansScreen() }
            composable(Routes.PROFILE) { ProfileScreen(onOpenSettings = { nav.navigate(Routes.SETTINGS) }) }
            composable(Routes.SETTINGS) { SettingsScreen() }
        }
    }
}
