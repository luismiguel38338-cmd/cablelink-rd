package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AuthorizationStatus
import com.example.model.ConnectionMode
import com.example.model.ConnectionUiState
import com.example.model.DiscoveredPeerDevice
import com.example.model.PeerDeviceTelemetry
import com.example.model.PendingAuthorizationRequest
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.SessionPermissions
import com.example.model.WirelessLinkState
import com.example.model.formatBytes
import com.example.ui.components.CableLinkBackground
import com.example.ui.components.CableTopBar
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NavyCard
import com.example.ui.components.UsbStatusPill
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

private enum class ControlPanelTab(val label: String) {
    SYNC_AND_AUTH("Sincronizar"),
    REMOTE_DECK("Control"),
    AUDIT_LOG("Registro")
}

private enum class LogFilter(val label: String) {
    ALL("Todos"),
    SENT("Enviados"),
    RECEIVED("Recibidos")
}

/**
 * Pantalla 12 · PANEL DE CONTROL Y AUTORIZACIÓN (USB + SIN CABLE)
 * Panel completo optimizado con:
 * 1) Sincronización mutua por la misma app sin cable (Wi-Fi / Zona Wi-Fi) o por cable USB.
 * 2) Autorización explícita con PIN de 4 dígitos y permisos granulares por sesión.
 * 3) Consola ergonómica de control remoto en vivo y registro auditable.
 */
@Composable
fun RemoteControlScreen(
    connectionState: ConnectionUiState,
    wirelessState: WirelessLinkState,
    discoveredPeers: List<DiscoveredPeerDevice>,
    pendingAuthRequest: PendingAuthorizationRequest?,
    peerTelemetry: PeerDeviceTelemetry?,
    controlLogs: List<RemoteControlLogEntry>,
    allowRemoteControl: Boolean,
    onToggleAllowRemote: (Boolean) -> Unit,
    onRefreshUsb: () -> Unit,
    onStartWirelessHosting: () -> Unit,
    onStartWirelessDiscovery: () -> Unit,
    onRegenerateWirelessPin: () -> Unit,
    onConnectWirelessPeer: (host: String, port: Int, pin: String, permissions: SessionPermissions) -> Unit,
    onStopWireless: () -> Unit,
    onRespondAuthorization: (approved: Boolean, granted: SessionPermissions) -> Unit,
    onUpdateSessionPermissions: (SessionPermissions) -> Unit,
    onRevokeSession: () -> Unit,
    onSendCommand: (RemoteCommandType, String) -> Unit,
    onOpenLiveScreen: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLog: () -> Intent?,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable {
        mutableIntStateOf(
            if (connectionState.isAuthorizedSession && pendingAuthRequest == null) {
                ControlPanelTab.REMOTE_DECK.ordinal
            } else {
                ControlPanelTab.SYNC_AND_AUTH.ordinal
            }
        )
    }

    var manualIp by rememberSaveable { mutableStateOf("") }
    var manualPort by rememberSaveable { mutableStateOf("54821") }
    var manualPin by rememberSaveable { mutableStateOf("") }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var selectedLogFilter by remember { mutableStateOf(LogFilter.ALL) }

    var reqAllowFiles by remember { mutableStateOf(true) }
    var reqAllowScreen by remember { mutableStateOf(true) }
    var reqAllowRemote by remember { mutableStateOf(true) }

    LaunchedEffect(connectionState.isAuthorizedSession) {
        if (connectionState.isAuthorizedSession) {
            onSendCommand(RemoteCommandType.REQUEST_DEVICE_TELEMETRY, "")
        }
    }

    val currentTab = ControlPanelTab.entries[activeTab.coerceIn(0, ControlPanelTab.entries.lastIndex)]
    val canSendRemote = connectionState.isAuthorizedSession && connectionState.grantedPermissions.allowRemoteControl

    CableLinkBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CableTopBar(
                    title = "PANEL DE CONTROL",
                    onBack = onBack,
                    onOpenSettings = onOpenSettings
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1 · BARRA COMPACTA DE CANAL ACTIVO Y AUTORIZACIÓN
                    NavyCard(
                        highlighted = connectionState.isAuthorizedSession,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UsbStatusPill(
                                    status = connectionState.hardwareStatus,
                                    label = connectionState.activeUsbModeLabel,
                                    onClick = onRefreshUsb
                                )
                                AuthorizationBadge(status = connectionState.authorizationStatus)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (connectionState.peerModel != null) {
                                        "${connectionState.connectionMode.label} · ${connectionState.peerModel}"
                                    } else {
                                        "Enlace dual: Cable USB o Sin cable (misma app)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (connectionState.peerModel != null) CyanAccent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                connectionState.lastPingLatencyMs?.let { rtt ->
                                    Text(
                                        text = "${rtt} ms",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }

                    // 2 · TARJETA DE AUTORIZACIÓN ENTRANTE EN VIVO
                    AnimatedVisibility(visible = pendingAuthRequest != null) {
                        pendingAuthRequest?.let { req ->
                            IncomingAuthorizationCard(
                                request = req,
                                onApprove = { granted -> onRespondAuthorization(true, granted) },
                                onReject = { onRespondAuthorization(false, SessionPermissions(false, false, false)) }
                            )
                        }
                    }

                    // 3 · PESTAÑAS SEGMENTADAS OPTIMIZADAS DEL PANEL
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NavySurfaceElevated,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ControlPanelTab.entries.forEachIndexed { idx, tab ->
                                val selected = currentTab == tab
                                val badgeSuffix = if (tab == ControlPanelTab.AUDIT_LOG && controlLogs.isNotEmpty()) {
                                    " (${controlLogs.size})"
                                } else ""
                                Button(
                                    onClick = { activeTab = idx },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) ElectricBlue else Color.Transparent,
                                        contentColor = if (selected) TextPrimary else TextSecondary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("panel_tab_${tab.name.lowercase()}")
                                ) {
                                    Text(
                                        text = "${tab.label}$badgeSuffix",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 4 · CONTENIDO DE LA PESTAÑA ACTIVA
                    when (currentTab) {
                        ControlPanelTab.SYNC_AND_AUTH -> {
                            SyncAndAuthSection(
                                connectionState = connectionState,
                                wirelessState = wirelessState,
                                discoveredPeers = discoveredPeers,
                                allowRemoteControl = allowRemoteControl,
                                manualIp = manualIp,
                                onManualIpChange = { manualIp = it },
                                manualPort = manualPort,
                                onManualPortChange = { manualPort = it },
                                manualPin = manualPin,
                                onManualPinChange = { manualPin = it },
                                reqAllowFiles = reqAllowFiles,
                                onReqFilesChange = { reqAllowFiles = it },
                                reqAllowScreen = reqAllowScreen,
                                onReqScreenChange = { reqAllowScreen = it },
                                reqAllowRemote = reqAllowRemote,
                                onReqRemoteChange = { reqAllowRemote = it },
                                onToggleAllowRemote = onToggleAllowRemote,
                                onStartWirelessHosting = onStartWirelessHosting,
                                onStartWirelessDiscovery = onStartWirelessDiscovery,
                                onRegenerateWirelessPin = onRegenerateWirelessPin,
                                onConnectWirelessPeer = onConnectWirelessPeer,
                                onStopWireless = onStopWireless,
                                onRefreshUsb = onRefreshUsb,
                                onUpdateSessionPermissions = onUpdateSessionPermissions,
                                onRevokeSession = onRevokeSession
                            )
                        }

                        ControlPanelTab.REMOTE_DECK -> {
                            RemoteDeckSection(
                                connectionState = connectionState,
                                canSendRemote = canSendRemote,
                                peerTelemetry = peerTelemetry,
                                urlInput = urlInput,
                                onUrlInputChange = { urlInput = it },
                                onSendCommand = onSendCommand,
                                onOpenLiveScreen = onOpenLiveScreen,
                                onSwitchToSyncTab = { activeTab = ControlPanelTab.SYNC_AND_AUTH.ordinal }
                            )
                        }

                        ControlPanelTab.AUDIT_LOG -> {
                            AuditLogSection(
                                controlLogs = controlLogs,
                                selectedFilter = selectedLogFilter,
                                onFilterChange = { selectedLogFilter = it },
                                onClearLogs = onClearLogs,
                                onExportLog = {
                                    val intent = onExportLog()
                                    if (intent != null) {
                                        runCatching {
                                            context.startActivity(Intent.createChooser(intent, "Exportar registro"))
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun AuthorizationBadge(status: AuthorizationStatus) {
    val color = when (status) {
        AuthorizationStatus.AUTHORIZED -> SuccessGreen
        AuthorizationStatus.PENDING_LOCAL_APPROVAL,
        AuthorizationStatus.WAITING_PEER_APPROVAL -> WarningAmber
        AuthorizationStatus.REJECTED -> ErrorRed
        AuthorizationStatus.NONE -> TextMuted
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = when (status) {
                    AuthorizationStatus.AUTHORIZED -> "Autorizado"
                    AuthorizationStatus.WAITING_PEER_APPROVAL -> "Esperando PIN"
                    AuthorizationStatus.PENDING_LOCAL_APPROVAL -> "Aprobar"
                    AuthorizationStatus.REJECTED -> "Rechazado"
                    AuthorizationStatus.NONE -> "Sin sesión"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
private fun IncomingAuthorizationCard(
    request: PendingAuthorizationRequest,
    onApprove: (SessionPermissions) -> Unit,
    onReject: () -> Unit
) {
    var allowFiles by remember(request.requestId) { mutableStateOf(request.requestedPermissions.allowFiles) }
    var allowScreen by remember(request.requestId) { mutableStateOf(request.requestedPermissions.allowScreenShare) }
    var allowRemote by remember(request.requestId) { mutableStateOf(request.requestedPermissions.allowRemoteControl) }

    NavyCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CyanAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PhonelinkLock, contentDescription = null, tint = CyanAccent)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SOLICITUD DE AUTORIZACIÓN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.0.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CyanAccent
                    )
                    Text(
                        text = "${request.peerModel} quiere sincronizarse",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (request.codeMatched) SuccessGreen else WarningAmber).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, (if (request.codeMatched) SuccessGreen else WarningAmber).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PIN enviado: ${request.pairingCode.ifBlank { "----" }}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = if (request.codeMatched) "Código coincide" else "Verifica en el otro equipo",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (request.codeMatched) SuccessGreen else WarningAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            PermissionCheckRow("Permitir archivos y aplicaciones", allowFiles) { allowFiles = it }
            PermissionCheckRow("Permitir compartir pantalla en vivo", allowScreen) { allowScreen = it }
            PermissionCheckRow("Permitir control remoto del dispositivo", allowRemote) { allowRemote = it }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("auth_reject_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("RECHAZAR", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
                GradientPrimaryButton(
                    text = "AUTORIZAR",
                    height = 48.dp,
                    onClick = {
                        onApprove(SessionPermissions(allowFiles, allowScreen, allowRemote))
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("auth_approve_button")
                )
            }
        }
    }
}

@Composable
private fun SyncAndAuthSection(
    connectionState: ConnectionUiState,
    wirelessState: WirelessLinkState,
    discoveredPeers: List<DiscoveredPeerDevice>,
    allowRemoteControl: Boolean,
    manualIp: String,
    onManualIpChange: (String) -> Unit,
    manualPort: String,
    onManualPortChange: (String) -> Unit,
    manualPin: String,
    onManualPinChange: (String) -> Unit,
    reqAllowFiles: Boolean,
    onReqFilesChange: (Boolean) -> Unit,
    reqAllowScreen: Boolean,
    onReqScreenChange: (Boolean) -> Unit,
    reqAllowRemote: Boolean,
    onReqRemoteChange: (Boolean) -> Unit,
    onToggleAllowRemote: (Boolean) -> Unit,
    onStartWirelessHosting: () -> Unit,
    onStartWirelessDiscovery: () -> Unit,
    onRegenerateWirelessPin: () -> Unit,
    onConnectWirelessPeer: (host: String, port: Int, pin: String, permissions: SessionPermissions) -> Unit,
    onStopWireless: () -> Unit,
    onRefreshUsb: () -> Unit,
    onUpdateSessionPermissions: (SessionPermissions) -> Unit,
    onRevokeSession: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // TARJETA 1 · MODO SIN CABLE (MISMA APP EN WI-FI / ZONA WI-FI)
        NavyCard(highlighted = wirelessState.isHosting || connectionState.isWirelessConnected) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = CyanAccent)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SINCRONIZAR SIN CABLE (MISMA APP)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Conecta ambos teléfonos en el mismo Wi-Fi o Zona Wi-Fi",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavySurfaceElevated,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TU CÓDIGO DE AUTORIZACIÓN (PIN)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanAccent
                                )
                                Text(
                                    text = wirelessState.pairingCode,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 4.sp
                                    ),
                                    color = TextPrimary
                                )
                            }
                            IconButton(onClick = onRegenerateWirelessPin) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Generar nuevo PIN", tint = CyanAccent)
                            }
                        }

                        if (wirelessState.localIp.isNotBlank()) {
                            Text(
                                text = "IP local: ${wirelessState.localIp}" +
                                    if (wirelessState.localPort > 0) " · Puerto ${wirelessState.localPort}" else "",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = wirelessState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (wirelessState.isHosting) SuccessGreen else TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientPrimaryButton(
                        text = if (wirelessState.isHosting) "VISIBLE ACTIVO" else "HACER VISIBLE",
                        height = 46.dp,
                        onClick = onStartWirelessHosting,
                        leadingContent = {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wireless_host_button")
                    )
                    OutlinedButton(
                        onClick = onStartWirelessDiscovery,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("wireless_scan_button")
                    ) {
                        Icon(Icons.Rounded.WifiFind, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BUSCAR EQUIPOS", color = CyanAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (wirelessState.isScanning || wirelessState.isConnecting) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        color = CyanAccent,
                        trackColor = NavySurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (discoveredPeers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "TELÉFONOS CERCANOS DETECTADOS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    discoveredPeers.forEach { peer ->
                        Surface(
                            onClick = {
                                onManualIpChange(peer.hostAddress)
                                onManualPortChange(peer.port.toString())
                                val pinToUse = manualPin.ifBlank { wirelessState.pairingCode }
                                onConnectWirelessPeer(
                                    peer.hostAddress,
                                    peer.port,
                                    pinToUse,
                                    SessionPermissions(reqAllowFiles, reqAllowScreen, reqAllowRemote)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = NavySurfaceElevated,
                            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = CyanAccent)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(peer.displayName, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${peer.hostAddress}:${peer.port}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = TextSecondary
                                    )
                                }
                                Text("Enlazar", color = CyanAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "CONEXIÓN DIRECTA POR IP Y PIN",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = onManualIpChange,
                        label = { Text("IP del equipo") },
                        placeholder = { Text("192.168.43.1", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = NavyBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = manualPin,
                        onValueChange = { if (it.length <= 6) onManualPinChange(it) },
                        label = { Text("PIN") },
                        placeholder = { Text("4829", color = TextMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = NavyBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientPrimaryButton(
                        text = "PEDIR AUTORIZACIÓN WI-FI",
                        enabled = manualIp.isNotBlank() && !wirelessState.isConnecting,
                        height = 46.dp,
                        onClick = {
                            val parsedPort = manualPort.toIntOrNull() ?: 54821
                            onConnectWirelessPeer(
                                manualIp,
                                parsedPort,
                                manualPin,
                                SessionPermissions(reqAllowFiles, reqAllowScreen, reqAllowRemote)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wireless_connect_button")
                    )
                    if (wirelessState.isHosting || connectionState.isWirelessConnected) {
                        OutlinedButton(
                            onClick = onStopWireless,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Apagar", color = ErrorRed)
                        }
                    }
                }
            }
        }

        // TARJETA 2 · PERMISOS DE AUTORIZACIÓN Y ENLACE POR CABLE USB
        NavyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUTORIZACIÓN Y PERMISOS DE SESIÓN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.0.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CyanAccent
                    )
                    TextButton(onClick = onRefreshUsb) {
                        Icon(Icons.Rounded.Cable, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Revisar USB", color = CyanAccent)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Permitir control remoto en este equipo",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Bloquea o habilita comandos entrantes por USB o Wi-Fi",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = allowRemoteControl,
                        onCheckedChange = onToggleAllowRemote,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = ElectricBlue,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = NavySurfaceElevated
                        ),
                        modifier = Modifier.testTag("remote_allow_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                val activePerms = if (connectionState.isDataChannelReady) {
                    connectionState.grantedPermissions
                } else {
                    SessionPermissions(reqAllowFiles, reqAllowScreen, reqAllowRemote)
                }

                PermissionCheckRow("Enviar y recibir archivos/apps", activePerms.allowFiles) { checked ->
                    if (connectionState.isDataChannelReady) {
                        onUpdateSessionPermissions(activePerms.copy(allowFiles = checked))
                    } else {
                        onReqFilesChange(checked)
                    }
                }
                PermissionCheckRow("Compartir pantalla en tiempo real", activePerms.allowScreenShare) { checked ->
                    if (connectionState.isDataChannelReady) {
                        onUpdateSessionPermissions(activePerms.copy(allowScreenShare = checked))
                    } else {
                        onReqScreenChange(checked)
                    }
                }
                PermissionCheckRow("Órdenes de control remoto", activePerms.allowRemoteControl) { checked ->
                    if (connectionState.isDataChannelReady) {
                        onUpdateSessionPermissions(activePerms.copy(allowRemoteControl = checked))
                    } else {
                        onReqRemoteChange(checked)
                    }
                }

                if (connectionState.isDataChannelReady) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRevokeSession,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("revoke_session_button")
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("REVOCAR AUTORIZACIÓN Y DESCONECTAR", color = ErrorRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteDeckSection(
    connectionState: ConnectionUiState,
    canSendRemote: Boolean,
    peerTelemetry: PeerDeviceTelemetry?,
    urlInput: String,
    onUrlInputChange: (String) -> Unit,
    onSendCommand: (RemoteCommandType, String) -> Unit,
    onOpenLiveScreen: () -> Unit,
    onSwitchToSyncTab: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!canSendRemote) {
            NavyCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (!connectionState.isDataChannelReady) {
                            "Enlaza los dos teléfonos (por cable USB o en la pestaña Sincronizar sin cable) para usar el control remoto."
                        } else {
                            "Falta autorización activa de Control Remoto para ejecutar acciones en el otro equipo."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningAmber
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onSwitchToSyncTab) {
                        Text("Ir a Sincronizar y Autorizar", color = CyanAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Telemetría del equipo remoto
        NavyCard(
            highlighted = canSendRemote,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = peerTelemetry?.deviceModel?.ifBlank { null }
                            ?: connectionState.peerModel
                            ?: "DISPOSITIVO CONTROLADO",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSendCommand(RemoteCommandType.REQUEST_DEVICE_TELEMETRY, "") },
                        enabled = canSendRemote
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Actualizar", color = CyanAccent)
                    }
                }

                if (peerTelemetry != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryChip(
                            icon = Icons.Rounded.BatteryChargingFull,
                            label = "${peerTelemetry.batteryPercent}% · ${String.format(java.util.Locale.US, "%.1f°C", peerTelemetry.batteryTempC)}",
                            sublabel = if (peerTelemetry.isCharging) "Cargando" else "Batería",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            icon = Icons.Rounded.Storage,
                            label = formatBytes(peerTelemetry.freeStorageBytes),
                            sublabel = "Libre de ${formatBytes(peerTelemetry.totalStorageBytes)}",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            label = "${peerTelemetry.mediaVolumePercent}%",
                            sublabel = if (peerTelemetry.torchOn) "Linterna ON" else "Multimedia",
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "Pulsa «Actualizar» cuando el enlace esté autorizado para ver batería, volumen y almacenamiento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Consola de audio y multimedia
        NavyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "CONSOLA MULTIMEDIA Y VOLUMEN",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp, fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemoteActionButton(
                        label = "Subir vol.",
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.VOLUME_UP, "") },
                        modifier = Modifier.weight(1f).testTag("remote_vol_up")
                    )
                    RemoteActionButton(
                        label = "Bajar vol.",
                        icon = Icons.AutoMirrored.Rounded.VolumeDown,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.VOLUME_DOWN, "") },
                        modifier = Modifier.weight(1f).testTag("remote_vol_down")
                    )
                    RemoteActionButton(
                        label = "Silenciar",
                        icon = Icons.AutoMirrored.Rounded.VolumeOff,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.VOLUME_MUTE, "") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemoteActionButton(
                        label = "Anterior",
                        icon = Icons.Rounded.SkipPrevious,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.MEDIA_PREVIOUS, "") },
                        modifier = Modifier.weight(1f)
                    )
                    RemoteActionButton(
                        label = "Play / Pausa",
                        icon = Icons.Rounded.PlayArrow,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.MEDIA_PLAY_PAUSE, "") },
                        modifier = Modifier.weight(1f).testTag("remote_play_pause")
                    )
                    RemoteActionButton(
                        label = "Siguiente",
                        icon = Icons.Rounded.SkipNext,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.MEDIA_NEXT, "") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Hardware y acciones rápidas
        NavyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "HARDWARE Y LOCALIZACIÓN",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp, fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemoteActionButton(
                        label = if (peerTelemetry?.torchOn == true) "Apagar luz" else "Linterna",
                        icon = Icons.Rounded.FlashlightOn,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.TOGGLE_TORCH, "") },
                        modifier = Modifier.weight(1f).testTag("remote_torch_button")
                    )
                    RemoteActionButton(
                        label = "Hacer sonar",
                        icon = Icons.Rounded.NotificationsActive,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.RING_FIND_PHONE, "") },
                        modifier = Modifier.weight(1f).testTag("remote_ring_button")
                    )
                    RemoteActionButton(
                        label = "Detener",
                        icon = Icons.Rounded.NotificationsOff,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.STOP_RING, "") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemoteActionButton(
                        label = "Vibrar",
                        icon = Icons.Rounded.Vibration,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.VIBRATE_PULSE, "") },
                        modifier = Modifier.weight(1f).testTag("remote_vibrate_button")
                    )
                    RemoteActionButton(
                        label = "Pantalla",
                        icon = Icons.Rounded.Brightness6,
                        enabled = canSendRemote,
                        onClick = { onSendCommand(RemoteCommandType.OPEN_SYSTEM_DISPLAY_SETTINGS, "") },
                        modifier = Modifier.weight(1f)
                    )
                    RemoteActionButton(
                        label = "Ver en vivo",
                        icon = Icons.Rounded.Cast,
                        enabled = true,
                        onClick = onOpenLiveScreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Abrir URL en el dispositivo enlazado
        NavyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "ABRIR ENLACE EN EL OTRO EQUIPO",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp, fontWeight = FontWeight.Bold),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlInputChange,
                    placeholder = { Text("https://ejemplo.com", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanAccent,
                        unfocusedBorderColor = NavyBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                GradientPrimaryButton(
                    text = "ABRIR ENLACE REMOTAMENTE",
                    enabled = canSendRemote && urlInput.isNotBlank(),
                    height = 46.dp,
                    onClick = {
                        onSendCommand(RemoteCommandType.OPEN_URL, urlInput)
                        onUrlInputChange("")
                    },
                    leadingContent = {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = TextPrimary)
                    }
                )
            }
        }
    }
}

@Composable
private fun AuditLogSection(
    controlLogs: List<RemoteControlLogEntry>,
    selectedFilter: LogFilter,
    onFilterChange: (LogFilter) -> Unit,
    onClearLogs: () -> Unit,
    onExportLog: () -> Unit
) {
    val filtered = remember(controlLogs, selectedFilter) {
        when (selectedFilter) {
            LogFilter.ALL -> controlLogs
            LogFilter.SENT -> controlLogs.filter { it.direction == "ENVIADO" }
            LogFilter.RECEIVED -> controlLogs.filter { it.direction == "RECIBIDO" }
        }
    }

    NavyCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AUDITORÍA DE CONTROL (${filtered.size})",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp, fontWeight = FontWeight.Bold),
                    color = CyanAccent
                )
                Row {
                    TextButton(onClick = onExportLog) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exportar", color = CyanAccent)
                    }
                    if (controlLogs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = TextPrimary,
                            containerColor = NavySurfaceElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Text(
                    text = "Cada autorización y orden remota enviada o recibida (por cable USB o Wi-Fi) se registra aquí con hora y confirmación.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filtered.take(30).forEach { entry ->
                        ControlLogRow(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = CyanAccent,
                uncheckedColor = TextMuted,
                checkmarkColor = Color.Black
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(icon, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RemoteActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) CyanAccent.copy(alpha = 0.45f) else NavyBorder),
        modifier = modifier.height(64.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) CyanAccent else TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ControlLogRow(entry: RemoteControlLogEntry) {
    val badgeColor = when (entry.statusLabel) {
        "EJECUTADO" -> SuccessGreen
        "PENDIENTE" -> WarningAmber
        else -> ErrorRed
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.statusLabel == "EJECUTADO") Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = entry.statusLabel,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.direction} · ${entry.command.label}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = CyanAccent
                )
                Text(
                    text = entry.statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor
                )
            }
        }
    }
}
