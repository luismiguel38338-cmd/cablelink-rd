package com.example

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.ConnectionUiState
import com.example.model.OptimizerStorageBreakdown
import com.example.model.PeerDeviceTelemetry
import com.example.model.RemoteCommandType
import com.example.model.RemoteControlLogEntry
import com.example.model.UsbHardwareStatus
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
    fun `remote control screen renders peer telemetry, audit log, and dispatches commands`() {
        var dispatchedCommand: RemoteCommandType? = null
        composeRule.setContent {
            CableLinkTheme {
                RemoteControlScreen(
                    connectionState = ConnectionUiState(
                        hardwareStatus = UsbHardwareStatus.CONNECTED_HOST,
                        peerModel = "Samsung Galaxy S24"
                    ),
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
                    onSendCommand = { cmd, _ -> dispatchedCommand = cmd },
                    onOpenLiveScreen = {},
                    onClearLogs = {},
                    onExportLog = { null },
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNode(hasText("CONTROL REMOTO")).assertExists()
        composeRule.onNode(hasText("88% · 32.0°C")).assertExists()
        composeRule.onNode(hasTestTag("remote_vol_up")).performScrollTo().performClick()
        assertEquals(RemoteCommandType.VOLUME_UP, dispatchedCommand)
        composeRule.onNode(hasText("ENVIADO · Hacer sonar teléfono")).performScrollTo().assertExists()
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
