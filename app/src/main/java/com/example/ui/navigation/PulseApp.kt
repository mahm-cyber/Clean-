package com.example.ui.navigation

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.system.RecoveryStepAction
import com.example.ui.screens.BackgroundTasksScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PostUpdateScreen
import com.example.ui.screens.ResidualCleanerScreen
import com.example.ui.theme.PulseCleanTheme
import com.example.ui.viewmodel.PulseViewModel
import kotlinx.coroutines.launch

object PulseRoutes {
    const val OVERVIEW = "overview"
    const val RESIDUAL = "residual"
    const val TASKS = "tasks"
    const val RECOVERY = "recovery"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PulseNavTabs = listOf(
    NavTab(
        route = PulseRoutes.OVERVIEW,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_tab_overview"
    ),
    NavTab(
        route = PulseRoutes.RESIDUAL,
        labelRes = R.string.nav_residual,
        selectedIcon = Icons.Filled.FolderDelete,
        unselectedIcon = Icons.Outlined.FolderDelete,
        testTag = "nav_tab_residual"
    ),
    NavTab(
        route = PulseRoutes.TASKS,
        labelRes = R.string.nav_tasks,
        selectedIcon = Icons.Filled.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        testTag = "nav_tab_tasks"
    ),
    NavTab(
        route = PulseRoutes.RECOVERY,
        labelRes = R.string.nav_recovery,
        selectedIcon = Icons.Filled.SystemUpdate,
        unselectedIcon = Icons.Outlined.SystemUpdate,
        testTag = "nav_tab_recovery"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseCleanApp(
    viewModel: PulseViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: PulseRoutes.OVERVIEW

    // Collect one-shot snackbar feedback messages
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Auto-refresh telemetry & permissions whenever user returns from Android Settings / System Cache Dialog
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Zero-permission SAF folder tree launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            viewModel.onFolderSelected(uri)
        }
    }

    fun launchSafeIntent(intent: Intent, fallbackMessage: String) {
        val launched = launchIntentSafely(context, intent)
        if (!launched) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(fallbackMessage)
            }
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    PulseCleanTheme(darkTheme = uiState.isDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            val topBarTitle = when (currentRoute) {
                PulseRoutes.RESIDUAL -> stringResource(R.string.residual_title)
                PulseRoutes.TASKS -> stringResource(R.string.tasks_title)
                PulseRoutes.RECOVERY -> stringResource(R.string.recovery_title)
                else -> stringResource(R.string.app_name)
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = topBarTitle,
                                style = MaterialTheme.typography.headlineMedium
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.refreshAll() },
                                modifier = Modifier.testTag("topbar_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh_telemetry)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleTheme() },
                                modifier = Modifier.testTag("topbar_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = stringResource(R.string.cd_toggle_theme)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            PulseNavTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1
                                        )
                                    }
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
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.width(8.dp))
                            PulseNavTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = PulseRoutes.OVERVIEW,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(PulseRoutes.OVERVIEW) {
                            OverviewScreen(
                                uiState = uiState,
                                onRunBenchmark = { viewModel.runResponsivenessBenchmark() },
                                onClearSystemCache = {
                                    launchSafeIntent(
                                        intent = viewModel.prepareSystemCacheIntent(),
                                        fallbackMessage = "Open Android Settings > Storage to clear system cache."
                                    )
                                },
                                onCleanAppCache = { viewModel.cleanAppSandboxCache() },
                                onOpenResidualTab = { navigateToTab(PulseRoutes.RESIDUAL) },
                                onOpenTasksTab = { navigateToTab(PulseRoutes.TASKS) },
                                onOpenUpdateLab = { navigateToTab(PulseRoutes.RECOVERY) }
                            )
                        }

                        composable(PulseRoutes.RESIDUAL) {
                            ResidualCleanerScreen(
                                uiState = uiState,
                                onAddFolderClick = { folderPickerLauncher.launch(null) },
                                onRescanAllClick = { viewModel.rescanAllFolders() },
                                onRemoveFolderClick = { viewModel.removeSavedFolder(it) },
                                onCategoryFilterSelected = { viewModel.setCategoryFilter(it) },
                                onToggleItemSelection = { viewModel.toggleResidualItemSelection(it.documentUri) },
                                onSelectAllVisible = { viewModel.selectAllVisibleResidual(it) },
                                onDeleteSelected = { viewModel.deleteSelectedResidualItems() },
                                onClearSystemCache = {
                                    launchSafeIntent(
                                        intent = viewModel.prepareSystemCacheIntent(),
                                        fallbackMessage = "Open Android Settings > Storage to clear system cache."
                                    )
                                },
                                onOpenStorageManager = {
                                    launchSafeIntent(
                                        intent = viewModel.createStorageManagerIntent(),
                                        fallbackMessage = "Storage manager is unavailable on this device."
                                    )
                                }
                            )
                        }

                        composable(PulseRoutes.TASKS) {
                            BackgroundTasksScreen(
                                uiState = uiState,
                                onRequestUsageAccess = {
                                    launchSafeIntent(
                                        intent = viewModel.createUsageAccessIntent(),
                                        fallbackMessage = "Open Settings > Apps > Special access > Usage access."
                                    )
                                },
                                onOpenAppSettings = { pkg ->
                                    launchSafeIntent(
                                        intent = viewModel.createAppDetailsIntent(pkg),
                                        fallbackMessage = "Unable to open App Info for this app."
                                    )
                                },
                                onOpenBatterySettings = {
                                    launchSafeIntent(
                                        intent = viewModel.createBatteryUsageIntent(),
                                        fallbackMessage = "Open Settings > Battery to inspect background usage."
                                    )
                                },
                                onOpenManageApps = {
                                    launchSafeIntent(
                                        intent = viewModel.createManageAppsIntent(),
                                        fallbackMessage = "Open Settings > Apps to manage background tasks."
                                    )
                                },
                                onOpenDisplaySettings = {
                                    launchSafeIntent(
                                        intent = viewModel.createDisplaySettingsIntent(),
                                        fallbackMessage = "Open Settings > Display to inspect refresh rate."
                                    )
                                },
                                onFilterChanged = { viewModel.setTaskFilter(it) },
                                onSearchChanged = { viewModel.setTaskSearchQuery(it) }
                            )
                        }

                        composable(PulseRoutes.RECOVERY) {
                            PostUpdateScreen(
                                uiState = uiState,
                                onToggleStep = { viewModel.toggleRecoveryStep(it) },
                                onExecuteStepAction = { step ->
                                    when (step.action) {
                                        RecoveryStepAction.SYSTEM_CACHE -> {
                                            launchSafeIntent(
                                                intent = viewModel.prepareSystemCacheIntent(),
                                                fallbackMessage = "Open Settings > Storage to clear system cache."
                                            )
                                        }
                                        RecoveryStepAction.OPEN_RESIDUAL -> navigateToTab(PulseRoutes.RESIDUAL)
                                        RecoveryStepAction.OPEN_TASKS -> {
                                            viewModel.markRecoveryStepCompleted(step.id)
                                            navigateToTab(PulseRoutes.TASKS)
                                        }
                                        RecoveryStepAction.BATTERY_SETTINGS -> {
                                            viewModel.markRecoveryStepCompleted(step.id)
                                            launchSafeIntent(
                                                intent = viewModel.createBatteryUsageIntent(),
                                                fallbackMessage = "Open Settings > Battery to limit background apps."
                                            )
                                        }
                                        RecoveryStepAction.DISPLAY_SETTINGS -> {
                                            viewModel.markRecoveryStepCompleted(step.id)
                                            launchSafeIntent(
                                                intent = viewModel.createDisplaySettingsIntent(),
                                                fallbackMessage = "Open Settings > Display to verify smoothness."
                                            )
                                        }
                                        RecoveryStepAction.UPTIME_CHECK -> {
                                            viewModel.toggleRecoveryStep(step.id)
                                        }
                                    }
                                },
                                onOpenSystemAppRollback = { pkg ->
                                    launchSafeIntent(
                                        intent = viewModel.createAppDetailsIntent(pkg),
                                        fallbackMessage = "Unable to open App Info for this system app."
                                    )
                                },
                                onClearHistory = { viewModel.clearHistory() }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun launchIntentSafely(context: Context, intent: Intent): Boolean {
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
