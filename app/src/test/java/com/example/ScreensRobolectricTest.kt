package com.example

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.AuthorizationStatus
import com.example.model.ConnectionMode
import com.example.model.ConnectionUiState
import com.example.model.DiscoveredPeerDevice
import com.example.model.OptimizerStorageBreakdown
import com.example.model.PeerDeviceTelemetry
import com.example.model.PendingAuthorizationRequest
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.SessionPermissions
import com.example.model.UsbHardwareStatus
import com.example.model.WirelessLinkState
import com.example.ui.screens.OptimizerScreen
import com.example.ui.screens.RemoteControlScreen
import com.example.ui.theme.CableLinkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `remote control panel renders authorized wireless telemetry, deck commands, and audit tab`() {
        var dispatchedCommand: RemoteCommandType? = null
        composeRule.setContent {
            CableLinkTheme {
                RemoteControlScreen(
                    connectionState = ConnectionUiState(
                        hardwareStatus = UsbHardwareStatus.CONNECTED_WIRELESS,
                        connectionMode = ConnectionMode.WIRELESS_LINK,
                        peerModel = "Samsung Galaxy S24",
                        activeUsbModeLabel = "Sin cable · Wi-Fi",
                        authorizationStatus = AuthorizationStatus.AUTHORIZED,
                        grantedPermissions = SessionPermissions(true, true, true)
                    ),
                    wirelessState = WirelessLinkState(
                        isHosting = true,
                        localIp = "192.168.1.42",
                        localPort = 54821,
                        pairingCode = "4829"
                    ),
                    discoveredPeers = emptyList(),
                    pendingAuthRequest = null,
                    peerTelemetry = PeerDeviceTelemetry(
                        deviceModel = "Samsung Galaxy S24",
                        batteryPercent = 88,
                        isCharging = true,
                        batteryTempC = 32.0f,
                        freeStorageBytes = 50_000_000_000L,
                        totalStorageBytes = 128_000_000_000L,
                        mediaVolumePercent = 65,
                        torchOn = false
                    ),
                    controlLogs = listOf(
                        RemoteControlLogEntry(
                            id = "log-1",
                            command = RemoteCommandType.RING_FIND_PHONE,
                            direction = "ENVIADO",
                            peerName = "Samsung Galaxy S24",
                            timeLabel = "12:00:00",
                            statusLabel = "EJECUTADO",
                            detail = "Timbre activado"
                        )
                    ),
                    allowRemoteControl = true,
                    onToggleAllowRemote = {},
                    onRefreshUsb = {},
                    onStartWirelessHosting = {},
                    onStartWirelessDiscovery = {},
                    onRegenerateWirelessPin = {},
                    onConnectWirelessPeer = { _, _, _, _ -> },
                    onStopWireless = {},
                    onRespondAuthorization = { _, _ -> },
                    onUpdateSessionPermissions = {},
                    onRevokeSession = {},
                    onSendCommand = { cmd, _ -> dispatchedCommand = cmd },
                    onOpenLiveScreen = {},
                    onClearLogs = {},
                    onExportLog = { null },
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNode(hasText("PANEL DE CONTROL")).assertExists()
        composeRule.onNode(hasText("88% · 32.0°C")).assertExists()
        composeRule.onNode(hasTestTag("remote_vol_up")).performScrollTo().performClick()
        assertEquals(RemoteCommandType.VOLUME_UP, dispatchedCommand)

        composeRule.onNode(hasTestTag("panel_tab_audit_log")).performClick()
        composeRule.onNode(hasText("ENVIADO · Hacer sonar teléfono")).performScrollTo().assertExists()
    }

    @Test
    fun `remote control panel displays incoming authorization request and approves session`() {
        var approvedState: Boolean? = null
        var hostedClicked = false
        composeRule.setContent {
            CableLinkTheme {
                RemoteControlScreen(
                    connectionState = ConnectionUiState(
                        hardwareStatus = UsbHardwareStatus.CONNECTED_WIRELESS,
                        connectionMode = ConnectionMode.WIRELESS_LINK,
                        peerModel = "Xiaomi 14",
                        authorizationStatus = AuthorizationStatus.PENDING_LOCAL_APPROVAL
                    ),
                    wirelessState = WirelessLinkState(
                        isHosting = true,
                        localIp = "192.168.43.1",
                        localPort = 54821,
                        pairingCode = "7314"
                    ),
                    discoveredPeers = listOf(
                        DiscoveredPeerDevice("CableLink-Xiaomi14", "Xiaomi 14", "192.168.43.25", 54821)
                    ),
                    pendingAuthRequest = PendingAuthorizationRequest(
                        requestId = "req-9",
                        peerModel = "Xiaomi 14",
                        transportLabel = "Sin cable · Wi-Fi",
                        pairingCode = "7314",
                        requestedPermissions = SessionPermissions(true, true, true),
                        codeMatched = true
                    ),
                    peerTelemetry = null,
                    controlLogs = emptyList(),
                    allowRemoteControl = true,
                    onToggleAllowRemote = {},
                    onRefreshUsb = {},
                    onStartWirelessHosting = { hostedClicked = true },
                    onStartWirelessDiscovery = {},
                    onRegenerateWirelessPin = {},
                    onConnectWirelessPeer = { _, _, _, _ -> },
                    onStopWireless = {},
                    onRespondAuthorization = { approved, _ -> approvedState = approved },
                    onUpdateSessionPermissions = {},
                    onRevokeSession = {},
                    onSendCommand = { _, _ -> },
                    onOpenLiveScreen = {},
                    onClearLogs = {},
                    onExportLog = { null },
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNode(hasText("SOLICITUD DE AUTORIZACIÓN")).assertExists()
        composeRule.onNode(hasText("7314")).performScrollTo().assertExists()
        composeRule.onNode(hasTestTag("wireless_host_button")).performScrollTo().performClick()
        assertTrue(hostedClicked)

        composeRule.onNode(hasTestTag("auth_approve_button")).performScrollTo().performClick()
        assertEquals(true, approvedState)
    }

    @Test
    fun `optimizer screen renders metrics and triggers cleanup and benchmark`() {
        var cleaned = false
        var benchmarked = false
        composeRule.setContent {
            CableLinkTheme {
                OptimizerScreen(
                    state = OptimizerStorageBreakdown(
                        internalFreeBytes = 32_000_000_000L,
                        internalTotalBytes = 128_000_000_000L,
                        ramAvailableBytes = 3_000_000_000L,
                        ramTotalBytes = 8_000_000_000L,
                        batteryPercent = 76,
                        batteryTempC = 30.5f,
                        batteryHealthLabel = "Óptima",
                        appCacheBytes = 4_200_000L,
                        partialTransfersBytes = 1_024_000L,
                        receivedCableLinkFilesCount = 14,
                        receivedCableLinkBytes = 250_000_000L
                    ),
                    feedbackMessage = null,
                    onClearFeedback = {},
                    onRefreshScan = {},
                    onCleanStorage = { _, _ -> cleaned = true },
                    onRunBenchmark = { benchmarked = true },
                    onBuildSystemIntent = { Intent(it) },
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNode(hasText("OPTIMIZADOR")).assertExists()
        composeRule.onNode(hasTestTag("optimizer_clean_button")).performScrollTo().performClick()
        assertTrue(cleaned)
        composeRule.onNode(hasTestTag("optimizer_benchmark_button")).performScrollTo().performClick()
        assertTrue(benchmarked)
    }
}
