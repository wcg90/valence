package com.valence.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.valence.app.ValenceAppContainer
import com.valence.app.data.preferences.PickerMode
import com.valence.app.data.preferences.UserSettings
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import com.valence.app.ui.ai.QuickVentSheet
import com.valence.app.ui.components.CheckInContextSheet
import com.valence.app.ui.components.GeminiExportDialog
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

private const val SETTINGS_ROUTE = "settings"

enum class ValenceTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    LOG("log", "Log", Icons.Outlined.GridView),
    TRENDS("trends", "Trends", Icons.Outlined.Insights),
    HISTORY("history", "History", Icons.Outlined.History)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValenceApp(
    container: ValenceAppContainer,
    openLogSignal: Int,
    preselectedQuadrant: Quadrant? = null,
    onPreselectedQuadrantConsumed: () -> Unit = {}
) {
    val settings by container.settingsRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = UserSettings())
    val allTags by container.checkInRepository.customTagsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allCheckIns by container.checkInRepository.allCheckInsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val hasGeminiKey by container.geminiApiKeyStore.hasKeyFlow
        .collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val isSettingsRoute = currentRoute == SETTINGS_ROUTE

    val scope = rememberCoroutineScope()
    var editingCheckIn by remember { mutableStateOf<CheckIn?>(null) }
    var isEditingJustLogged by remember { mutableStateOf(false) }
    var showGeminiExportDialog by remember { mutableStateOf(false) }
    var showQuickVentSheet by remember { mutableStateOf(false) }

    val logViewModel: LogViewModel = viewModel(
        factory = LogViewModel.factory(
            checkInRepository = container.checkInRepository,
            settingsRepository = container.settingsRepository
        )
    )
    val trendsViewModel: TrendsViewModel = viewModel(
        factory = TrendsViewModel.factory(
            checkInRepository = container.checkInRepository
        )
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.factory(
            checkInRepository = container.checkInRepository
        )
    )

    val openSettings = {
        navController.navigate(SETTINGS_ROUTE) {
            launchSingleTop = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                logViewModel.refreshCurrentDate()
                trendsViewModel.refreshCurrentDate()
                historyViewModel.refreshCurrentDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navigateToHistoryWithFilter: (Quadrant?, String?, String?, DateRangeOption) -> Unit =
        { quadrant, emotionName, tag, range ->
            historyViewModel.applyDrillDownFilter(
                quadrant = quadrant,
                emotionName = emotionName,
                tag = tag,
                dateRange = range
            )
            navController.navigate(ValenceTab.HISTORY.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

    LaunchedEffect(openLogSignal) {
        if (openLogSignal > 0) {
            navController.navigate(ValenceTab.LOG.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(preselectedQuadrant) {
        if (preselectedQuadrant != null) {
            navController.navigate(ValenceTab.LOG.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            logViewModel.selectQuadrant(preselectedQuadrant)
            onPreselectedQuadrantConsumed()
        }
    }

    val topBarTitle = when (currentRoute) {
        ValenceTab.LOG.route -> "Valence"
        ValenceTab.TRENDS.route -> "Trends"
        ValenceTab.HISTORY.route -> "History"
        SETTINGS_ROUTE -> "Settings"
        else -> "Valence"
    }

    ValenceTheme(useDynamicColor = settings.useDynamicColor) {
        Scaffold(
            containerColor = AmoledBlack,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AmoledBlack,
                        scrolledContainerColor = AmoledBlack,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        if (isSettingsRoute) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentRoute == ValenceTab.LOG.route) {
                            IconButton(onClick = { logViewModel.togglePickerMode() }) {
                                Icon(
                                    imageVector = if (settings.pickerMode == PickerMode.UNIFIED_GRID) {
                                        Icons.Outlined.GridView
                                    } else {
                                        Icons.Outlined.GridOn
                                    },
                                    contentDescription = "Switch grid mode"
                                )
                            }
                        }
                        if (!isSettingsRoute) {
                            IconButton(onClick = openSettings) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isSettingsRoute) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = AmoledBorder)
                        NavigationBar(
                            containerColor = AmoledBlack,
                            tonalElevation = 0.dp
                        ) {
                            ValenceTab.entries.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.route == tab.route
                                } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(imageVector = tab.icon, contentDescription = tab.label)
                                    },
                                    label = { Text(tab.label) },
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
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ValenceTab.LOG.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(ValenceTab.LOG.route) {
                    LogScreen(
                        viewModel = logViewModel,
                        onCheckInLogged = { checkIn ->
                            isEditingJustLogged = true
                            editingCheckIn = checkIn
                        },
                        hasGeminiKey = hasGeminiKey,
                        onOpenQuickVent = { showQuickVentSheet = true }
                    )
                }

                composable(ValenceTab.TRENDS.route) {
                    TrendsScreen(
                        viewModel = trendsViewModel,
                        onEditCheckIn = { checkIn ->
                            isEditingJustLogged = false
                            editingCheckIn = checkIn
                        },
                        onOpenGeminiExport = { showGeminiExportDialog = true },
                        onDrillDownToHistory = navigateToHistoryWithFilter,
                        aiRepository = container.aiRepository,
                        hasGeminiKey = hasGeminiKey
                    )
                }

                composable(ValenceTab.HISTORY.route) {
                    HistoryScreen(
                        viewModel = historyViewModel,
                        onEditCheckIn = { checkIn ->
                            isEditingJustLogged = false
                            editingCheckIn = checkIn
                        }
                    )
                }

                composable(SETTINGS_ROUTE) {
                    val vm: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.factory(
                            settingsRepository = container.settingsRepository,
                            checkInRepository = container.checkInRepository,
                            healthConnectManager = container.healthConnectManager,
                            safBackupManager = container.safBackupManager,
                            dailyAutoBackupScheduler = container.dailyAutoBackupScheduler,
                            nudgeScheduler = container.nudgeScheduler,
                            geminiApiKeyStore = container.geminiApiKeyStore,
                            aiRepository = container.aiRepository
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
                isJustLogged = isEditingJustLogged,
                aiRepository = container.aiRepository,
                hasGeminiKey = hasGeminiKey,
                onDismiss = {
                    editingCheckIn = null
                    isEditingJustLogged = false
                },
                onAddTag = { category, name ->
                    container.checkInRepository.addOrGetExistingTag(category, name)
                },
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
                        isEditingJustLogged = false
                    }
                },
                onDelete = { id ->
                    scope.launch {
                        container.checkInRepository.deleteCheckIn(id)
                        editingCheckIn = null
                        isEditingJustLogged = false
                    }
                }
            )
        }

        if (showQuickVentSheet) {
            QuickVentSheet(
                aiRepository = container.aiRepository,
                onAddTag = { category, name ->
                    container.checkInRepository.addOrGetExistingTag(category, name)
                },
                onSaveCheckIn = { emotion, who, where, activity, note ->
                    container.checkInRepository.logStructuredCheckIn(
                        emotion = emotion,
                        tagsWho = who,
                        tagsWhere = where,
                        tagsActivity = activity,
                        note = note
                    )
                },
                onDismiss = { showQuickVentSheet = false }
            )
        }

        if (showGeminiExportDialog) {
            val trendsState by trendsViewModel.uiState.collectAsStateWithLifecycle()
            GeminiExportDialog(
                allCheckIns = allCheckIns,
                initialRange = trendsState.selectedRange,
                onDismiss = { showGeminiExportDialog = false }
            )
        }
    }
}
