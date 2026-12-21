package com.ds4xbox.bridge.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ds4xbox.bridge.R
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.presentation.AppViewModelFactory
import com.ds4xbox.bridge.presentation.dashboard.DashboardScreen
import com.ds4xbox.bridge.presentation.dashboard.DashboardViewModel
import com.ds4xbox.bridge.presentation.guide.GuideScreen
import com.ds4xbox.bridge.presentation.settings.SettingsScreen
import com.ds4xbox.bridge.presentation.settings.SettingsViewModel
import com.ds4xbox.bridge.presentation.tester.TesterScreen
import com.ds4xbox.bridge.presentation.tester.TesterViewModel

private object Routes {
    const val DASHBOARD = "dashboard"
    const val TESTER = "tester"
    const val SETTINGS = "settings"
    const val GUIDE = "guide"
}

private data class Tab(val route: String, val label: String, val icon: @Composable () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(container: AppContainer) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    val tabs = remember {
        listOf(
            Tab(Routes.DASHBOARD, "Ponte") { Icon(Icons.Default.Home, contentDescription = null) },
            Tab(Routes.TESTER, "Testador") {
                Icon(painterResource(R.drawable.ic_stat_gamepad), contentDescription = null)
            },
            Tab(Routes.SETTINGS, "Ajustes") { Icon(Icons.Default.Settings, contentDescription = null) }
        )
    }
    val showBottomBar = tabs.any { it.route == route }
    val title = when (route) {
        Routes.TESTER -> "Testador de Gamepad"
        Routes.SETTINGS -> "Configurações"
        Routes.GUIDE -> "Guia de configuração"
        else -> "DS4toXbox Bridge"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (route == Routes.GUIDE) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = tab.icon,
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(inner)
        ) {
            composable(Routes.DASHBOARD) {
                val vm: DashboardViewModel = viewModel(factory = factory)
                DashboardScreen(vm, onOpenGuide = { nav.navigate(Routes.GUIDE) })
            }
            composable(Routes.TESTER) {
                val vm: TesterViewModel = viewModel(factory = factory)
                TesterScreen(vm)
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(vm, onOpenGuide = { nav.navigate(Routes.GUIDE) })
            }
            composable(Routes.GUIDE) {
                GuideScreen()
            }
        }
    }
}
