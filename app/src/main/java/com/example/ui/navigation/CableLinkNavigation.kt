package com.example.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.model.FileCategory
import com.example.ui.screens.ConnectedScreen
import com.example.ui.screens.GamesAndAppsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OptimizerScreen
import com.example.ui.screens.RemoteControlScreen
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.ScreenShareScreen
import com.example.ui.screens.SendFilesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.TransferringScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.MainViewModel
import kotlinx.serialization.Serializable

/**
 * Rutas type-safe de las 13 pantallas de CABLELINK RD.
 */
sealed interface Route {
    @Serializable data object Splash : Route
    @Serializable data object Home : Route
    @Serializable data object RoleSelection : Route
    @Serializable data object Connected : Route
    @Serializable data object SendFiles : Route
    @Serializable data object GamesAndApps : Route
    @Serializable data object Transferring : Route
    @Serializable data object ScreenShare : Route
    @Serializable data object History : Route
    @Serializable data object Settings : Route
    @Serializable data object Tools : Route
    @Serializable data object RemoteControl : Route
    @Serializable data object Optimizer : Route
}

private data class BottomNavTab(
    val route: Route,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomNavTab(Route.Home, "Inicio", Icons.Rounded.Home, Icons.Outlined.Home, "tab_inicio"),
    BottomNavTab(Route.SendFiles, "Enviar", Icons.Rounded.Send, Icons.Outlined.Send, "tab_enviar"),
    BottomNavTab(Route.ScreenShare, "Pantalla", Icons.Rounded.Cast, Icons.Outlined.Cast, "tab_pantalla"),
    BottomNavTab(Route.History, "Historial", Icons.Rounded.History, Icons.Outlined.History, "tab_historial")
)

/**
 * Controlador único de navegación para las 13 pantallas.
 * Preserva el estado de cada pestaña y la conexión USB global.
 */
@Composable
fun CableLinkRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val wirelessState by viewModel.wirelessState.collectAsStateWithLifecycle()
    val discoveredPeers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
    val pendingAuthRequest by viewModel.pendingAuthRequest.collectAsStateWithLifecycle()
    val transferState by viewModel.transferState.collectAsStateWithLifecycle()
    val screenShareState by viewModel.screenShareState.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val cableInspection by viewModel.cableInspection.collectAsStateWithLifecycle()
    val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
    val clipboardState by viewModel.clipboardState.collectAsStateWithLifecycle()
    val smartSyncSummary by viewModel.smartSyncSummary.collectAsStateWithLifecycle()
    val peerTelemetry by viewModel.peerTelemetry.collectAsStateWithLifecycle()
    val remoteControlLogs by viewModel.remoteControlLogs.collectAsStateWithLifecycle()
    val quickNotes by viewModel.quickNotes.collectAsStateWithLifecycle()
    val optimizerState by viewModel.optimizerState.collectAsStateWithLifecycle()
    val fileHashResult by viewModel.fileHashResult.collectAsStateWithLifecycle()
    val toolsFeedback by viewModel.toolsFeedbackMessage.collectAsStateWithLifecycle()
    val connectionLogs by viewModel.connectionLogs.collectAsStateWithLifecycle()

    val activeCategory by viewModel.activeFileCategory.collectAsStateWithLifecycle()
    val fileCandidates by viewModel.fileCandidates.collectAsStateWithLifecycle()
    val fileSearchQuery by viewModel.fileSearchQuery.collectAsStateWithLifecycle()

    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val appsSearchQuery by viewModel.appsSearchQuery.collectAsStateWithLifecycle()
    val gamesOnly by viewModel.gamesOnlyFilter.collectAsStateWithLifecycle()

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { /* Google Play maneja la confirmación del usuario */ }

    // Búsqueda automática diaria de actualizaciones al iniciar la app
    LaunchedEffect(Unit) {
        viewModel.maybeRunStartupUpdateCheck(playUpdateLauncher)
    }

    // Si este teléfono comienza a recibir una transferencia entrante por USB, mostrar la pantalla Transfiriendo
    LaunchedEffect(transferState.isActive, transferState.isReceiving) {
        if (transferState.isActive && transferState.isReceiving &&
            currentDest?.hasRoute<Route.Transferring>() != true
        ) {
            navController.navigate(Route.Transferring) {
                launchSingleTop = true
            }
        }
    }

    val showBottomBar = currentDest != null && (
        currentDest.hasRoute<Route.Home>() ||
            currentDest.hasRoute<Route.SendFiles>() ||
            currentDest.hasRoute<Route.ScreenShare>() ||
            currentDest.hasRoute<Route.History>()
        ) && !screenShareState.isFullscreen

    Scaffold(
        containerColor = NavyDeep,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = NavySurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = when (tab.route) {
                            Route.Home -> currentDest?.hasRoute<Route.Home>() == true
                            Route.SendFiles -> currentDest?.hasRoute<Route.SendFiles>() == true
                            Route.ScreenShare -> currentDest?.hasRoute<Route.ScreenShare>() == true
                            Route.History -> currentDest?.hasRoute<Route.History>() == true
                            else -> false
                        }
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
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanAccent,
                                selectedTextColor = CyanAccent,
                                indicatorColor = ElectricBlue.copy(alpha = 0.22f),
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Route.Splash
            ) {
                // 1 · BIENVENIDA ANIMADA
                composable<Route.Splash> {
                    WelcomeScreen(
                        onFinished = {
                            navController.navigate(Route.Home) {
                                popUpTo<Route.Splash> { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                // 2 · INICIO
                composable<Route.Home> {
                    HomeScreen(
                        connectionState = connectionState,
                        updateState = appUpdateState,
                        onStartClick = {
                            if (connectionState.isBothPhonesReady) {
                                navController.navigate(Route.Connected)
                            } else {
                                navController.navigate(Route.RoleSelection)
                            }
                        },
                        onRefreshUsbClick = { viewModel.refreshUsbHardware() },
                        onOpenRemoteControl = { navController.navigate(Route.RemoteControl) },
                        onOpenOptimizer = {
                            viewModel.refreshOptimizerScan()
                            navController.navigate(Route.Optimizer)
                        },
                        onOpenTools = {
                            viewModel.refreshDiagnostics()
                            navController.navigate(Route.Tools)
                        },
                        onOpenSettings = { navController.navigate(Route.Settings) },
                        onTriggerUpdate = { viewModel.startPendingUpdate(playUpdateLauncher) },
                        onCompleteFlexibleUpdate = { viewModel.completeFlexibleUpdate() }
                    )
                }

                // 3 · ELIGE TU ROL
                composable<Route.RoleSelection> {
                    RoleSelectionScreen(
                        connectionState = connectionState,
                        onSelectRole = { role -> viewModel.selectRole(role) },
                        onSwapRoleOnConflict = { viewModel.swapRoleOnConflict() },
                        onContinueToConnected = { navController.navigate(Route.Connected) },
                        onOpenWirelessSync = { navController.navigate(Route.RemoteControl) },
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 4 · CONECTADO
                composable<Route.Connected> {
                    ConnectedScreen(
                        connectionState = connectionState,
                        onNavigateSendFiles = { navController.navigate(Route.SendFiles) },
                        onNavigateGamesAndApps = { navController.navigate(Route.GamesAndApps) },
                        onNavigateScreenShare = { navController.navigate(Route.ScreenShare) },
                        onNavigateRemoteControl = { navController.navigate(Route.RemoteControl) },
                        onNavigateOptimizer = {
                            viewModel.refreshOptimizerScan()
                            navController.navigate(Route.Optimizer)
                        },
                        onNavigateTools = {
                            viewModel.refreshDiagnostics()
                            navController.navigate(Route.Tools)
                        },
                        onChangeRole = { navController.navigate(Route.RoleSelection) },
                        onRefreshUsb = { viewModel.refreshUsbHardware() },
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 5 · ENVIAR ARCHIVOS
                composable<Route.SendFiles> {
                    SendFilesScreen(
                        connectionState = connectionState,
                        activeCategory = activeCategory,
                        candidates = fileCandidates,
                        searchQuery = fileSearchQuery,
                        onCategorySelected = viewModel::setActiveFileCategory,
                        onSearchQueryChange = viewModel::updateFileSearchQuery,
                        onPickedUris = viewModel::addPickedUris,
                        onPickedFolderTree = viewModel::addPickedFolderTree,
                        onToggleCandidate = viewModel::toggleCandidateSelection,
                        onToggleSelectAllInCategory = viewModel::toggleSelectAllInCategory,
                        onOpenGamesAndApps = { navController.navigate(Route.GamesAndApps) },
                        onStartTransfer = {
                            viewModel.startSendingSelectedFiles()
                            navController.navigate(Route.Transferring)
                        },
                        onBack = null,
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 6 · JUEGOS Y APPS
                composable<Route.GamesAndApps> {
                    GamesAndAppsScreen(
                        connectionState = connectionState,
                        apps = installedApps,
                        isLoading = isLoadingApps,
                        searchQuery = appsSearchQuery,
                        gamesOnly = gamesOnly,
                        onSearchQueryChange = viewModel::updateAppsSearchQuery,
                        onToggleGamesOnly = viewModel::toggleGamesOnlyFilter,
                        onToggleAppSelection = viewModel::toggleAppSelection,
                        onStartTransfer = {
                            viewModel.startSendingSelectedApps()
                            navController.navigate(Route.Transferring)
                        },
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 7 · TRANSFIRIENDO
                composable<Route.Transferring> {
                    TransferringScreen(
                        transferState = transferState,
                        onPause = viewModel::pauseTransfer,
                        onResume = viewModel::resumeTransfer,
                        onCancel = {
                            viewModel.cancelTransfer()
                            navController.popBackStack()
                        },
                        onDoneNavigateHome = {
                            viewModel.clearCompletedSession()
                            navController.navigate(Route.Home) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        },
                        onBuildOpenIntent = viewModel::buildOpenFileIntent,
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 8 · COMPARTIR PANTALLA
                composable<Route.ScreenShare> {
                    ScreenShareScreen(
                        connectionState = connectionState,
                        screenShareState = screenShareState,
                        onAttachRemoteSurface = viewModel::attachRemoteVideoSurface,
                        onSelectQuality = viewModel::setScreenQuality,
                        onToggleFullscreen = viewModel::toggleScreenFullscreen,
                        onUpdateElapsedSeconds = viewModel::updateScreenElapsedSeconds,
                        onBack = null,
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 9 · HISTORIAL
                composable<Route.History> {
                    HistoryScreen(
                        items = historyItems,
                        onClearHistory = viewModel::clearHistory,
                        onBuildOpenIntent = viewModel::buildOpenFileIntent,
                        onBack = null,
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 10 · AJUSTES AMPLIADOS
                composable<Route.Settings> {
                    SettingsScreen(
                        settings = settings,
                        updateState = appUpdateState,
                        logEventsCount = connectionLogs.size,
                        onUpdateKeepConnectionScreenOff = viewModel::updateKeepConnectionScreenOff,
                        onUpdateAutoReconnectUsb = viewModel::updateAutoReconnectUsb,
                        onUpdateKeepAlivePing = viewModel::updateKeepAlivePing,
                        onUpdateConnectionTimeout = viewModel::updateConnectionTimeoutSeconds,
                        onUpdateAutoCheckUpdates = viewModel::updateAutoCheckUpdates,
                        onUpdateWifiOnlyUpdates = viewModel::updateWifiOnlyUpdates,
                        onCheckUpdatesNow = { viewModel.checkUpdatesManually(playUpdateLauncher) },
                        onTriggerUpdate = { viewModel.startPendingUpdate(playUpdateLauncher) },
                        onCompleteFlexibleUpdate = { viewModel.completeFlexibleUpdate() },
                        onUpdateDestinationFolder = viewModel::updateDestinationFolder,
                        onUpdateSoundOnComplete = viewModel::updateSoundOnComplete,
                        onUpdateVibrateOnComplete = viewModel::updateVibrateOnComplete,
                        onUpdateKeepScreenOn = viewModel::updateKeepScreenOn,
                        onUpdateVerifySha256 = viewModel::updateVerifySha256,
                        onUpdateUsbChunkSizeKb = viewModel::updateUsbChunkSizeKb,
                        onUpdateDefaultQuality = viewModel::updateDefaultScreenQuality,
                        onUpdateAllowRemoteControl = viewModel::updateAllowRemoteControl,
                        onExportConnectionLog = viewModel::buildShareConnectionLogIntent,
                        onOpenRemoteControl = { navController.navigate(Route.RemoteControl) },
                        onOpenOptimizer = {
                            viewModel.refreshOptimizerScan()
                            navController.navigate(Route.Optimizer)
                        },
                        onOpenTools = {
                            viewModel.refreshDiagnostics()
                            navController.navigate(Route.Tools)
                        },
                        onResetDefaults = viewModel::resetSettingsDefaults,
                        onBack = { navController.popBackStack() }
                    )
                }

                // 11 · CENTRO DE HERRAMIENTAS PRO
                composable<Route.Tools> {
                    ToolsScreen(
                        connectionState = connectionState,
                        diagnostics = diagnostics,
                        cableInspection = cableInspection,
                        speedTestState = speedTestState,
                        clipboardState = clipboardState,
                        smartSyncSummary = smartSyncSummary,
                        quickNotes = quickNotes,
                        fileHashResult = fileHashResult,
                        connectionLogs = connectionLogs,
                        feedbackMessage = toolsFeedback,
                        onClearFeedback = viewModel::clearToolsFeedback,
                        onRefreshUsb = viewModel::refreshUsbHardware,
                        onExportAndSendContacts = {
                            viewModel.exportAndSendContacts {
                                navController.navigate(Route.Transferring)
                            }
                        },
                        onSendClipboardText = viewModel::sendClipboardText,
                        onCompareOnlyNewFolder = viewModel::compareOnlyNewFolder,
                        onCompareOnlyNewMedia = { uris ->
                            viewModel.compareOnlyNewUris(uris, FileCategory.FOTOS)
                        },
                        onSendOnlyNewFiles = {
                            viewModel.sendOnlyNewFiles {
                                navController.navigate(Route.Transferring)
                            }
                        },
                        onRunSpeedTest = viewModel::runCableSpeedTest,
                        onInspectCable = viewModel::inspectCableNow,
                        onStartBackupFolder = { uri, label ->
                            viewModel.startDatedFolderBackup(uri, label) {
                                navController.navigate(Route.Transferring)
                            }
                        },
                        onClearTempFiles = viewModel::clearTempFiles,
                        onSendQuickNote = viewModel::sendQuickNote,
                        onClearQuickNotes = viewModel::clearQuickNotes,
                        onPickFileToHash = viewModel::computeFileHash,
                        onExportConnectionLog = viewModel::buildShareConnectionLogIntent,
                        onOpenRemoteControl = { navController.navigate(Route.RemoteControl) },
                        onOpenOptimizer = {
                            viewModel.refreshOptimizerScan()
                            navController.navigate(Route.Optimizer)
                        },
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 12 · PANEL DE CONTROL Y AUTORIZACIÓN (USB + SIN CABLE)
                composable<Route.RemoteControl> {
                    RemoteControlScreen(
                        connectionState = connectionState,
                        wirelessState = wirelessState,
                        discoveredPeers = discoveredPeers,
                        pendingAuthRequest = pendingAuthRequest,
                        peerTelemetry = peerTelemetry,
                        controlLogs = remoteControlLogs,
                        allowRemoteControl = settings.allowRemoteControl,
                        onToggleAllowRemote = viewModel::updateAllowRemoteControl,
                        onRefreshUsb = viewModel::refreshUsbHardware,
                        onStartWirelessHosting = viewModel::startWirelessHosting,
                        onStartWirelessDiscovery = viewModel::startWirelessDiscovery,
                        onRegenerateWirelessPin = { viewModel.regenerateWirelessPin() },
                        onConnectWirelessPeer = viewModel::connectWirelessPeer,
                        onStopWireless = viewModel::stopWirelessMode,
                        onRespondAuthorization = viewModel::respondToAuthorization,
                        onUpdateSessionPermissions = viewModel::updateSessionPermissions,
                        onRevokeSession = viewModel::revokeSessionAndDisconnect,
                        onSendCommand = viewModel::sendRemoteCommand,
                        onOpenLiveScreen = { navController.navigate(Route.ScreenShare) },
                        onClearLogs = viewModel::clearRemoteControlLogs,
                        onExportLog = viewModel::buildShareConnectionLogIntent,
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }

                // 13 · OPTIMIZADOR DEL DISPOSITIVO
                composable<Route.Optimizer> {
                    OptimizerScreen(
                        state = optimizerState,
                        feedbackMessage = toolsFeedback,
                        onClearFeedback = viewModel::clearToolsFeedback,
                        onRefreshScan = viewModel::refreshOptimizerScan,
                        onCleanStorage = viewModel::cleanDeviceStorage,
                        onRunBenchmark = viewModel::runStorageBenchmark,
                        onBuildSystemIntent = viewModel::buildSystemOptimizerIntent,
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(Route.Settings) }
                    )
                }
            }
        }
    }

    val incomingAuth = pendingAuthRequest
    val isInControlPanel = currentDest?.hasRoute<Route.RemoteControl>() == true
    if (incomingAuth != null && !isInControlPanel) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = NavySurface,
            title = {
                Text("Autorizar sincronización", color = com.example.ui.theme.TextPrimary)
            },
            text = {
                Text(
                    "${incomingAuth.peerModel} solicita sincronizarse (${incomingAuth.transportLabel}) con el código PIN ${incomingAuth.pairingCode}. " +
                        if (incomingAuth.codeMatched) "El código coincide con tu equipo." else "Verifica el código antes de aceptar.",
                    color = com.example.ui.theme.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.respondToAuthorization(true, incomingAuth.requestedPermissions)
                    }
                ) {
                    Text("Autorizar", color = CyanAccent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.respondToAuthorization(false, com.example.model.SessionPermissions(false, false, false))
                    }
                ) {
                    Text("Rechazar", color = com.example.ui.theme.ErrorRed)
                }
            }
        )
    }
}
