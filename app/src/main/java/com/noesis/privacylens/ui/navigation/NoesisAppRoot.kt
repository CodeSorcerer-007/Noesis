package com.noesis.privacylens.ui.navigation

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.noesis.privacylens.ui.MainViewModel
import com.noesis.privacylens.ui.UiEvent
import com.noesis.privacylens.ui.screens.ActivityScreen
import com.noesis.privacylens.ui.screens.AppDetailScreen
import com.noesis.privacylens.ui.screens.AppFilter
import com.noesis.privacylens.ui.screens.AppsScreen
import com.noesis.privacylens.ui.screens.DeviceScreen
import com.noesis.privacylens.ui.screens.OverviewScreen
import com.noesis.privacylens.ui.screens.PermissionsExplorerScreen
import com.noesis.privacylens.ui.screens.SettingsScreen
import com.noesis.privacylens.ui.theme.NoesisTheme
import kotlinx.serialization.Serializable

@Serializable data object OverviewDest
@Serializable data object AppsDest
@Serializable data object PermissionsDest
@Serializable data object ActivityDest
@Serializable data object DeviceDest
@Serializable data object SettingsDest
@Serializable data class AppDetailDest(val packageName: String)

internal enum class TopDestination(
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val route: Any
) {
    OVERVIEW("Overview", "Overview", Icons.Outlined.Shield, OverviewDest),
    APPS("Apps", "Apps", Icons.Outlined.Apps, AppsDest),
    PERMISSIONS("Permissions", "Perms", Icons.Outlined.Tune, PermissionsDest),
    ACTIVITY("Activity", "Activity", Icons.Outlined.Timeline, ActivityDest),
    DEVICE("Device", "Device", Icons.Outlined.Memory, DeviceDest),
    SETTINGS("Settings", "Settings", Icons.Outlined.Settings, SettingsDest)
}

@Composable
internal fun NoesisNavigationRail(
    currentTop: TopDestination?,
    onSelectDestination: (TopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier.testTag("navigation_rail"),
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        // Vertically scrollable so all 6 destinations remain reachable in short landscape phone viewports.
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .testTag("navigation_rail_scroll")
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TopDestination.entries.forEach { dest ->
                NavigationRailItem(
                    selected = dest == currentTop,
                    onClick = { onSelectDestination(dest) },
                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                    label = { Text(dest.shortLabel, maxLines = 1, softWrap = false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoesisAppRoot(
    viewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingAppFilter by rememberSaveable { mutableStateOf<AppFilter?>(null) }

    var hasPausedOnce by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> hasPausedOnce = true
                Lifecycle.Event.ON_RESUME -> if (hasPausedOnce) viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareFile -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share local privacy report"))
                    }
                }
            }
        }
    }

    NoesisTheme(preference = state.preferences.themePreference) {
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDest = backStackEntry?.destination
        val isDetailRoute = currentDest?.hasRoute<AppDetailDest>() == true
        val useRail = with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width.toDp().value >= 600f
        }

        val currentTop = TopDestination.entries.firstOrNull { dest ->
            when (dest) {
                TopDestination.OVERVIEW -> currentDest?.hasRoute<OverviewDest>() == true
                TopDestination.APPS -> currentDest?.hasRoute<AppsDest>() == true
                TopDestination.PERMISSIONS -> currentDest?.hasRoute<PermissionsDest>() == true
                TopDestination.ACTIVITY -> currentDest?.hasRoute<ActivityDest>() == true
                TopDestination.DEVICE -> currentDest?.hasRoute<DeviceDest>() == true
                TopDestination.SETTINGS -> currentDest?.hasRoute<SettingsDest>() == true
            }
        }

        fun navigateTop(dest: TopDestination) {
            navController.navigate(dest.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isDetailRoute) {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentTop?.let { "Noesis · ${it.label}" } ?: "Noesis",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            },
            bottomBar = {
                if (!isDetailRoute && !useRail) {
                    NavigationBar {
                        TopDestination.entries.forEach { dest ->
                            val selected = dest == currentTop
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = {
                                    Text(
                                        text = dest.shortLabel,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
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
                    .consumeWindowInsets(innerPadding)
            ) {
                if (!isDetailRoute && useRail) {
                    NoesisNavigationRail(
                        currentTop = currentTop,
                        onSelectDestination = ::navigateTop
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = OverviewDest
                    ) {
                        composable<OverviewDest> {
                            OverviewScreen(
                                state = state,
                                onRefresh = { viewModel.refreshAll(forcePackageReload = true) },
                                onDismissOnboarding = viewModel::markOnboardingSeen,
                                onOpenSettings = viewModel::openSettings,
                                onOpenAppDetail = { pkg -> navController.navigate(AppDetailDest(pkg)) },
                                onOpenAppsTab = {
                                    pendingAppFilter = AppFilter.ALL
                                    navigateTop(TopDestination.APPS)
                                },
                                onOpenAppsFilter = { filter ->
                                    pendingAppFilter = filter
                                    navigateTop(TopDestination.APPS)
                                }
                            )
                        }
                        composable<AppsDest> {
                            AppsScreen(
                                state = state,
                                onOpenAppDetail = { pkg -> navController.navigate(AppDetailDest(pkg)) },
                                initialFilter = pendingAppFilter,
                                onConsumeInitialFilter = { pendingAppFilter = null }
                            )
                        }
                        composable<PermissionsDest> {
                            PermissionsExplorerScreen(
                                state = state,
                                onOpenAppDetail = { pkg -> navController.navigate(AppDetailDest(pkg)) },
                                onOpenSettings = viewModel::openSettings
                            )
                        }
                        composable<ActivityDest> {
                            ActivityScreen(
                                state = state,
                                onSelectWindow = viewModel::selectActivityWindow,
                                onOpenSettings = viewModel::openSettings,
                                onOpenAppDetail = { pkg -> navController.navigate(AppDetailDest(pkg)) },
                                onCaptureSnapshotNow = viewModel::captureSnapshotNow
                            )
                        }
                        composable<DeviceDest> {
                            DeviceScreen(
                                state = state,
                                onOpenSettings = viewModel::openSettings
                            )
                        }
                        composable<SettingsDest> {
                            SettingsScreen(
                                state = state,
                                onRefresh = { viewModel.refreshAll(forcePackageReload = true) },
                                onSetTheme = viewModel::setThemePreference,
                                onSetSnapshotsEnabled = viewModel::setSnapshotsEnabled,
                                onCaptureSnapshotNow = viewModel::captureSnapshotNow,
                                onSetRetention = viewModel::setRetentionPolicy,
                                onOpenSettings = viewModel::openSettings,
                                onBuildExportPreview = viewModel::buildExportPreview,
                                onSaveExportUri = viewModel::exportToUri,
                                onShareExport = viewModel::shareReport,
                                onDeleteAllData = viewModel::deleteAllLocalData
                            )
                        }
                        composable<AppDetailDest> { entry ->
                            val route = entry.toRoute<AppDetailDest>()
                            val app = state.visibleApps.firstOrNull { it.packageName == route.packageName }
                            AppDetailScreen(
                                app = app,
                                usageAccessGranted = state.usageAccessGranted,
                                noteFlow = viewModel.observeNoteForApp(route.packageName),
                                onBack = { navController.popBackStack() },
                                onOpenSettings = viewModel::openSettings,
                                onSaveNote = viewModel::saveAuditNote
                            )
                        }
                    }
                }
            }
        }
    }
}
