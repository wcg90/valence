package com.valence.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.valence.app.ValenceAppContainer
import com.valence.app.data.preferences.UserSettings
import com.valence.app.domain.model.CheckIn
import com.valence.app.ui.components.CheckInContextSheet
import com.valence.app.ui.history.HistoryScreen
import com.valence.app.ui.history.HistoryViewModel
import com.valence.app.ui.log.LogScreen
import com.valence.app.ui.log.LogViewModel
import com.valence.app.ui.settings.SettingsScreen
import com.valence.app.ui.settings.SettingsViewModel
import com.valence.app.ui.theme.AmoledBlack
import com.valence.app.ui.theme.AmoledBorder
import com.valence.app.ui.theme.AmoledSurfaceHigh
import com.valence.app.ui.theme.ValenceTheme
import com.valence.app.ui.trends.TrendsScreen
import com.valence.app.ui.trends.TrendsViewModel
import kotlinx.coroutines.launch

enum class ValenceRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    LOG("log", "Log", Icons.Outlined.GridView),
    TRENDS("trends", "Trends", Icons.Outlined.Insights),
    HISTORY("history", "History", Icons.Outlined.History),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings)
}

@Composable
fun ValenceApp(
    container: ValenceAppContainer,
    openLogSignal: Int
) {
    val settings by container.settingsRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = UserSettings())
    val allTags by container.checkInRepository.customTagsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var editingCheckIn by remember { mutableStateOf<CheckIn?>(null) }

    LaunchedEffect(openLogSignal) {
        if (openLogSignal > 0) {
            navController.navigate(ValenceRoute.LOG.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    ValenceTheme(useDynamicColor = settings.useDynamicColor) {
        Scaffold(
            containerColor = AmoledBlack,
            bottomBar = {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                Column {
                    HorizontalDivider(thickness = 1.dp, color = AmoledBorder)
                    NavigationBar(
                        containerColor = AmoledBlack,
                        tonalElevation = 0.dp
                    ) {
                        ValenceRoute.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(imageVector = dest.icon, contentDescription = dest.label)
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = AmoledSurfaceHigh,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ValenceRoute.LOG.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(ValenceRoute.LOG.route) {
                    val vm: LogViewModel = viewModel(
                        factory = LogViewModel.factory(
                            checkInRepository = container.checkInRepository,
                            settingsRepository = container.settingsRepository
                        )
                    )
                    LogScreen(
                        viewModel = vm,
                        onOpenContextEditor = { checkIn -> editingCheckIn = checkIn }
                    )
                }

                composable(ValenceRoute.TRENDS.route) {
                    val vm: TrendsViewModel = viewModel(
                        factory = TrendsViewModel.factory(
                            checkInRepository = container.checkInRepository
                        )
                    )
                    TrendsScreen(
                        viewModel = vm,
                        onEditCheckIn = { checkIn -> editingCheckIn = checkIn }
                    )
                }

                composable(ValenceRoute.HISTORY.route) {
                    val vm: HistoryViewModel = viewModel(
                        factory = HistoryViewModel.factory(
                            checkInRepository = container.checkInRepository
                        )
                    )
                    HistoryScreen(
                        viewModel = vm,
                        onEditCheckIn = { checkIn -> editingCheckIn = checkIn }
                    )
                }

                composable(ValenceRoute.SETTINGS.route) {
                    val vm: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.factory(
                            settingsRepository = container.settingsRepository,
                            checkInRepository = container.checkInRepository,
                            healthConnectManager = container.healthConnectManager,
                            safBackupManager = container.safBackupManager,
                            nudgeScheduler = container.nudgeScheduler
                        )
                    )
                    SettingsScreen(viewModel = vm)
                }
            }
        }

        editingCheckIn?.let { target ->
            CheckInContextSheet(
                checkIn = target,
                allTags = allTags,
                onDismiss = { editingCheckIn = null },
                onSave = { id, emotion, timestampMillis, who, where, activity, note ->
                    scope.launch {
                        container.checkInRepository.updateCheckIn(
                            id = id,
                            emotion = emotion,
                            timestampMillis = timestampMillis,
                            tagsWho = who,
                            tagsWhere = where,
                            tagsActivity = activity,
                            note = note
                        )
                        editingCheckIn = null
                    }
                },
                onDelete = { id ->
                    scope.launch {
                        container.checkInRepository.deleteCheckIn(id)
                        editingCheckIn = null
                    }
                }
            )
        }
    }
}
