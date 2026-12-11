package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WifiFind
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.DeviceDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SecurityAuditScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.WifiScannerScreen
import com.example.viewmodel.WireScopeViewModel

object WireScopeRoutes {
    const val SCAN = "scan"
    const val WIFI = "wifi"
    const val SECURITY = "security"
    const val TOOLS = "tools"
    const val HISTORY = "history"
    const val DEVICE_DETAIL = "device/{ip}"

    fun deviceDetail(ip: String): String = "device/${Uri.encode(ip)}"
}

private data class TopLevelNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_ITEMS = listOf(
    TopLevelNavItem(
        route = WireScopeRoutes.SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_scan"
    ),
    TopLevelNavItem(
        route = WireScopeRoutes.WIFI,
        labelRes = R.string.nav_wifi,
        selectedIcon = Icons.Rounded.WifiFind,
        unselectedIcon = Icons.Outlined.WifiFind,
        testTag = "nav_wifi"
    ),
    TopLevelNavItem(
        route = WireScopeRoutes.SECURITY,
        labelRes = R.string.nav_security,
        selectedIcon = Icons.Rounded.Security,
        unselectedIcon = Icons.Outlined.Security,
        testTag = "nav_security"
    ),
    TopLevelNavItem(
        route = WireScopeRoutes.TOOLS,
        labelRes = R.string.nav_tools,
        selectedIcon = Icons.Rounded.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_tools"
    ),
    TopLevelNavItem(
        route = WireScopeRoutes.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    )
)

@Composable
fun WireScopeApp(viewModel: WireScopeViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val interfaces by viewModel.interfaces.collectAsStateWithLifecycle()
    val selectedInterface by viewModel.selectedInterface.collectAsStateWithLifecycle()
    val usbAdapters by viewModel.usbAdapters.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val filteredDevices by viewModel.filteredDevices.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val deepPortAudit by viewModel.deepPortAudit.collectAsStateWithLifecycle()
    val loadedSnapshotLabel by viewModel.loadedSnapshotLabel.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val pingEntries by viewModel.pingEntries.collectAsStateWithLifecycle()
    val isPinging by viewModel.isPinging.collectAsStateWithLifecycle()
    val toolPortResults by viewModel.toolPortResults.collectAsStateWithLifecycle()
    val isToolScanningPorts by viewModel.isToolScanningPorts.collectAsStateWithLifecycle()
    val dnsResults by viewModel.dnsResults.collectAsStateWithLifecycle()
    val isDeviceDeepScanning by viewModel.isDeviceDeepScanning.collectAsStateWithLifecycle()
    val currentGps by viewModel.currentGps.collectAsStateWithLifecycle()
    val allWifiAps by viewModel.wifiAccessPoints.collectAsStateWithLifecycle()
    val filteredWifiAps by viewModel.filteredWifiAps.collectAsStateWithLifecycle()
    val isWifiScanning by viewModel.isWifiScanning.collectAsStateWithLifecycle()
    val isContinuousWifiSurvey by viewModel.isContinuousWifiSurvey.collectAsStateWithLifecycle()
    val wifiSearchQuery by viewModel.wifiSearchQuery.collectAsStateWithLifecycle()
    val wifiFilter by viewModel.wifiFilter.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    LaunchedEffect(actionFeedback) {
        actionFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isTopLevel = currentRoute in TOP_LEVEL_ITEMS.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_LEVEL_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(WireScopeRoutes.SCAN) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (isTopLevel && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_LEVEL_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(WireScopeRoutes.SCAN) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = WireScopeRoutes.SCAN,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(WireScopeRoutes.SCAN) {
                        ScannerScreen(
                            interfaces = interfaces,
                            selectedInterface = selectedInterface,
                            usbAdapters = usbAdapters,
                            devices = filteredDevices,
                            totalDiscoveredCount = devices.size,
                            scanProgress = scanProgress,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            deepPortAudit = deepPortAudit,
                            loadedSnapshotLabel = loadedSnapshotLabel,
                            onRefreshInterfaces = viewModel::refreshInterfaces,
                            onSelectInterface = viewModel::selectInterface,
                            onRequestUsbPermission = viewModel::requestUsbPermission,
                            onStartScan = viewModel::startNetworkScan,
                            onStopScan = viewModel::stopNetworkScan,
                            onToggleDeepAudit = viewModel::toggleDeepPortAudit,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectFilter = viewModel::selectFilter,
                            onDeviceClick = { device ->
                                navController.navigate(WireScopeRoutes.deviceDetail(device.ipAddress))
                            }
                        )
                    }

                    composable(WireScopeRoutes.WIFI) {
                        WifiScannerScreen(
                            currentGps = currentGps,
                            wifiAps = filteredWifiAps,
                            totalWifiCount = allWifiAps.size,
                            mappedWifiCount = allWifiAps.count { it.hasGps },
                            isWifiScanning = isWifiScanning,
                            isContinuousSurvey = isContinuousWifiSurvey,
                            searchQuery = wifiSearchQuery,
                            selectedFilter = wifiFilter,
                            isOsLocationEnabled = viewModel.isOsLocationEnabled(),
                            onStartWifiSession = viewModel::startWifiGpsSession,
                            onScanWifiNow = viewModel::scanWifiNow,
                            onToggleContinuousSurvey = viewModel::toggleContinuousWifiSurvey,
                            onSearchChange = viewModel::updateWifiSearchQuery,
                            onSelectFilter = viewModel::selectWifiFilter,
                            onDeleteAp = viewModel::deleteWifiAp,
                            onClearSurvey = viewModel::clearWifiSurvey,
                            generateKmlContent = viewModel::generateKmlExport,
                            generateCsvContent = viewModel::generateCsvExport,
                            createShareUri = viewModel::createShareFileUri,
                            onShowMessage = { msg ->
                                uiScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(WireScopeRoutes.SECURITY) {
                        SecurityAuditScreen(
                            devices = devices,
                            interfaces = interfaces,
                            onDeviceClick = { ip ->
                                navController.navigate(WireScopeRoutes.deviceDetail(ip))
                            }
                        )
                    }

                    composable(WireScopeRoutes.TOOLS) {
                        ToolsScreen(
                            selectedInterface = selectedInterface,
                            interfaces = interfaces,
                            usbAdapters = usbAdapters,
                            pingEntries = pingEntries,
                            isPinging = isPinging,
                            toolPortResults = toolPortResults,
                            isToolScanningPorts = isToolScanningPorts,
                            dnsResults = dnsResults,
                            onStartPing = { target -> viewModel.startPing(target) },
                            onStopPing = viewModel::stopPing,
                            onRunPortScan = viewModel::runToolPortScan,
                            onLookupDns = viewModel::lookupDns,
                            onRequestUsbPermission = viewModel::requestUsbPermission,
                            onRefreshInterfaces = viewModel::refreshInterfaces
                        )
                    }

                    composable(WireScopeRoutes.HISTORY) {
                        HistoryScreen(
                            sessions = scanHistory,
                            onLoadSession = { id ->
                                viewModel.loadHistorySession(id)
                                navController.navigate(WireScopeRoutes.SCAN) {
                                    popUpTo(WireScopeRoutes.SCAN) { inclusive = true }
                                }
                            },
                            onDeleteSession = viewModel::deleteHistorySession,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    composable(
                        route = WireScopeRoutes.DEVICE_DETAIL,
                        arguments = listOf(navArgument("ip") { type = NavType.StringType })
                    ) { entry ->
                        val ip = entry.arguments?.getString("ip").orEmpty()
                        val device = devices.firstOrNull { it.ipAddress == ip }
                        DeviceDetailScreen(
                            device = device,
                            pingEntries = pingEntries,
                            isPinging = isPinging,
                            isDeepScanning = isDeviceDeepScanning,
                            onBack = { navController.popBackStack() },
                            onSaveAliasAndNotes = viewModel::saveDeviceAliasAndNotes,
                            onRescanPorts = viewModel::rescanDevicePorts,
                            onStartPing = { target -> viewModel.startPing(target) },
                            onStopPing = viewModel::stopPing,
                            onWakeOnLan = viewModel::sendWakeOnLan
                        )
                    }
                }
            }
        }
    }
}
