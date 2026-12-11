package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Webhook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TargetsScreen
import com.example.ui.viewmodel.NotiRelayViewModel
import kotlinx.serialization.Serializable

@Serializable
sealed interface NotiRelayRoute {
  @Serializable data object Dashboard : NotiRelayRoute
  @Serializable data object Logs : NotiRelayRoute
  @Serializable data object Targets : NotiRelayRoute
  @Serializable data object Settings : NotiRelayRoute
}

private data class TopDestination(
  val route: NotiRelayRoute,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
)

private val topDestinations = listOf(
  TopDestination(
    route = NotiRelayRoute.Dashboard,
    label = "Overview",
    selectedIcon = Icons.Filled.Dashboard,
    unselectedIcon = Icons.Outlined.Dashboard,
    testTag = "nav_dashboard"
  ),
  TopDestination(
    route = NotiRelayRoute.Logs,
    label = "Logs",
    selectedIcon = Icons.Filled.ListAlt,
    unselectedIcon = Icons.Outlined.ListAlt,
    testTag = "nav_logs"
  ),
  TopDestination(
    route = NotiRelayRoute.Targets,
    label = "Webhooks",
    selectedIcon = Icons.Filled.Webhook,
    unselectedIcon = Icons.Outlined.Webhook,
    testTag = "nav_targets"
  ),
  TopDestination(
    route = NotiRelayRoute.Settings,
    label = "Engine",
    selectedIcon = Icons.Filled.Settings,
    unselectedIcon = Icons.Outlined.Settings,
    testTag = "nav_settings"
  )
)

@Composable
fun NotiRelayAppShell(viewModel: NotiRelayViewModel) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }
  val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

  LaunchedEffect(uiMessage) {
    val msg = uiMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  val navigateTo: (NotiRelayRoute) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.statusBars,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            windowInsets = WindowInsets.navigationBars
          ) {
            topDestinations.forEach { dest ->
              val selected = currentDestination?.hasRoute(dest.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label
                  )
                },
                label = { Text(dest.label) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
          ) {
            topDestinations.forEach { dest ->
              val selected = currentDestination?.hasRoute(dest.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = NotiRelayRoute.Dashboard
          ) {
            composable<NotiRelayRoute.Dashboard> {
              DashboardScreen(
                viewModel = viewModel,
                onOpenLogs = { navigateTo(NotiRelayRoute.Logs) },
                onOpenTargets = { navigateTo(NotiRelayRoute.Targets) },
                onOpenSettings = { navigateTo(NotiRelayRoute.Settings) }
              )
            }
            composable<NotiRelayRoute.Logs> {
              LogsScreen(viewModel = viewModel)
            }
            composable<NotiRelayRoute.Targets> {
              TargetsScreen(viewModel = viewModel)
            }
            composable<NotiRelayRoute.Settings> {
              SettingsScreen(viewModel = viewModel)
            }
          }
        }
      }
    }
  }
}
