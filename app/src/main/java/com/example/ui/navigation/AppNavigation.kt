package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.ApkFileEntity
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.LiquidGlassBottomNavBar
import com.example.ui.components.LiquidGlassNavRail
import com.example.ui.components.LiquidNavItem
import com.example.ui.screens.BuildDetailScreen
import com.example.ui.screens.BuildHistoryScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.RepositoriesScreen
import com.example.ui.screens.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object RepositoriesRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data class BuildDetailRoute(val buildRunId: Long)

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = DashboardRoute,
        label = "Dashboard",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    TopLevelDestination(
        route = RepositoriesRoute,
        label = "Repos",
        selectedIcon = Icons.Rounded.AccountTree,
        unselectedIcon = Icons.Outlined.AccountTree,
        testTag = "nav_repositories"
    ),
    TopLevelDestination(
        route = HistoryRoute,
        label = "History",
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    TopLevelDestination(
        route = SettingsRoute,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun ForgeApkNavShell(
    viewModel: MainViewModel,
    uiState: MainUiState,
    snackbarHostState: SnackbarHostState,
    initialBuildId: Long? = null,
    onInstallApk: (ApkFileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showTopLevelNav = currentDestination?.hasRoute<BuildDetailRoute>() != true

    LaunchedEffect(initialBuildId) {
        if (initialBuildId != null && initialBuildId > 0L) {
            navController.navigate(BuildDetailRoute(initialBuildId))
        }
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navItems = TopLevelDestinations.map { dest ->
        LiquidNavItem(
            label = dest.label,
            selectedIcon = dest.selectedIcon,
            unselectedIcon = dest.unselectedIcon,
            selected = currentDestination?.hasRoute(dest.route::class) == true,
            testTag = dest.testTag,
            onClick = { navigateTopLevel(dest.route) }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = if (showTopLevelNav && !useNavRail) 84.dp else 8.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showTopLevelNav && useNavRail) {
                        LiquidGlassNavRail(items = navItems)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        modifier = Modifier
                            .weight(1f)
                            .let { base ->
                                if (showTopLevelNav) base.windowInsetsPadding(WindowInsets.statusBars)
                                else base
                            }
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                uiState = uiState,
                                onSelectRepo = viewModel::selectRepository,
                                onTriggerBuild = viewModel::triggerBuild,
                                onSetupWorkflow = viewModel::installOrUpdateWorkflow,
                                onSyncRepo = { repoId -> viewModel.syncRepository(repoId, silent = false) },
                                onOpenBuildDetail = { buildId ->
                                    navController.navigate(BuildDetailRoute(buildId))
                                },
                                onDownloadApk = viewModel::downloadAndExtractApk,
                                onRetryBuild = viewModel::retryBuild,
                                onInstallApk = onInstallApk,
                                onExportApk = viewModel::exportApkToDownloads,
                                onNavigateToRepositories = { navigateTopLevel(RepositoriesRoute) },
                                onNavigateToSettings = { navigateTopLevel(SettingsRoute) },
                                onDismissError = viewModel::clearBannerError
                            )
                        }

                        composable<RepositoriesRoute> {
                            RepositoriesScreen(
                                uiState = uiState,
                                onAddRepository = viewModel::addRepository,
                                onLoadUserRepos = viewModel::loadUserRepositories,
                                onLoadBranches = viewModel::loadBranches,
                                onUpdateRepoConfig = viewModel::updateRepositoryConfig,
                                onInstallWorkflow = viewModel::installOrUpdateWorkflow,
                                onRemoveRepository = viewModel::removeRepository,
                                onSelectAndOpenDashboard = { repoId ->
                                    viewModel.selectRepository(repoId)
                                    navigateTopLevel(DashboardRoute)
                                },
                                onDismissError = viewModel::clearBannerError
                            )
                        }

                        composable<HistoryRoute> {
                            BuildHistoryScreen(
                                uiState = uiState,
                                onOpenBuildDetail = { buildId ->
                                    navController.navigate(BuildDetailRoute(buildId))
                                },
                                onDownloadApk = viewModel::downloadAndExtractApk,
                                onRetryBuild = viewModel::retryBuild,
                                onSyncAll = { viewModel.syncAll(silent = false) }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                uiState = uiState,
                                onAuthenticateToken = viewModel::authenticateToken,
                                onSignOut = viewModel::signOutGitHub,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAutoBuildsGlobal = viewModel::setAutoBuildsGlobal,
                                onSetBackgroundSync = viewModel::setBackgroundSync,
                                onSetAutoDownloadApks = viewModel::setAutoDownloadApks,
                                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                onTriggerSyncNow = viewModel::triggerBackgroundSyncWorker,
                                onDismissError = viewModel::clearBannerError
                            )
                        }

                        composable<BuildDetailRoute> { entry ->
                            val args = entry.toRoute<BuildDetailRoute>()
                            val run by viewModel.observeBuildRun(args.buildRunId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val apks by viewModel.observeApksForBuildRun(args.buildRunId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())

                            BuildDetailScreen(
                                run = run,
                                apks = apks,
                                downloadProgress = uiState.downloadProgressByRunId[args.buildRunId],
                                isLoadingLogs = args.buildRunId in uiState.loadingLogsRunIds,
                                isTriggeringRetry = uiState.isTriggeringBuild,
                                onBack = { navController.popBackStack() },
                                onFetchLogs = viewModel::fetchBuildLogs,
                                onDownloadApk = viewModel::downloadAndExtractApk,
                                onRetryBuild = viewModel::retryBuild,
                                onInstallApk = onInstallApk,
                                onExportApk = viewModel::exportApkToDownloads
                            )
                        }
                    }
                }

                if (showTopLevelNav && !useNavRail) {
                    LiquidGlassBottomNavBar(
                        items = navItems,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
