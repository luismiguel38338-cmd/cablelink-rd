package com.example

import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CableLinkDatabase
import com.example.data.HistoryRepository
import com.example.data.SettingsDataStore
import com.example.model.ScreenQuality
import com.example.model.UsbHardwareStatus
import com.example.update.PlayUpdateManager
import com.example.usb.ConnectionLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: CableLinkDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CableLinkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches CABLELINK RD`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("CABLELINK RD", appName)
    }

    @Test
    fun `history repository inserts and clears transfer records`() = runTest {
        val repo = HistoryRepository(database.historyDao())
        repo.recordTransfer(
            title = "Video_cumpleanos.mp4",
            type = "ARCHIVO",
            direction = "ENVIADO",
            sizeBytes = 850_000_000L,
            completed = true
        )
        val list = repo.historyFlow.first()
        assertEquals(1, list.size)
        assertEquals("Video_cumpleanos.mp4", list.first().title)
        assertEquals("COMPLETADO", list.first().status)

        repo.clearHistory()
        val emptyList = repo.historyFlow.first()
        assertEquals(0, emptyList.size)
    }

    @Test
    fun `settings datastore persists extended options and resets cleanly`() = runTest {
        val store = SettingsDataStore(context)
        store.updateKeepConnectionScreenOff(false)
        store.updateAutoReconnectUsb(false)
        store.updateConnectionTimeoutSeconds(20)
        store.updateWifiOnlyUpdates(true)
        store.updateUsbChunkSizeKb(128)
        store.updateDefaultScreenQuality(ScreenQuality.AHORRO)

        val updated = store.settingsFlow.first()
        assertFalse(updated.keepConnectionScreenOff)
        assertFalse(updated.autoReconnectUsb)
        assertEquals(20, updated.connectionTimeoutSeconds)
        assertTrue(updated.wifiOnlyUpdates)
        assertEquals(128, updated.usbChunkSizeKb)
        assertEquals(ScreenQuality.AHORRO, updated.defaultScreenQuality)

        store.resetDefaults()
        val restored = store.settingsFlow.first()
        assertTrue(restored.keepConnectionScreenOff)
        assertTrue(restored.autoReconnectUsb)
        assertEquals(10, restored.connectionTimeoutSeconds)
        assertEquals(0, restored.usbChunkSizeKb)
    }

    @Test
    fun `connection logger records and exports non-empty diagnostic file`() {
        val logger = ConnectionLogger(context)
        logger.clear()
        logger.record("HARDWARE", "Cable USB conectado")
        logger.record("LATIDO", "Pong recibido en 4 ms")

        assertEquals(2, logger.logsFlow.value.size)
        val file = logger.exportLogToFile()
        assertTrue(file.exists())
        val content = file.readText()
        assertTrue(content.contains("Cable USB conectado"))
        assertTrue(content.contains("Pong recibido en 4 ms"))
    }

    @Test
    fun `simulated new version surfaces update available state`() {
        val manager = PlayUpdateManager(context)
        assertFalse(manager.state.value.updateAvailable)

        manager.simulateAvailableUpdateForTest("v1.4.0", "Reconexión USB mejorada y Herramientas")
        assertTrue(manager.state.value.updateAvailable)
        assertEquals("v1.4.0", manager.state.value.latestVersionName)
        assertNotNull(manager.state.value.releaseNotes)
    }

    @Test
    fun `usb link manager handles 10 rapid connect and detach cycles cleanly without crashing`() {
        val app = context.applicationContext as CableLinkApp
        val manager = app.usbLinkManager

        repeat(10) {
            context.sendBroadcast(Intent("android.hardware.usb.action.USB_STATE").apply {
                putExtra("connected", true)
                putExtra("configured", true)
            })
            context.sendBroadcast(Intent(UsbManager.ACTION_USB_DEVICE_DETACHED))
        }

        val state = manager.connectionState.value
        assertEquals(UsbHardwareStatus.DISCONNECTED, state.hardwareStatus)
    }

    @Test
    fun `settings datastore persists remote control privacy flag`() = runTest {
        val store = SettingsDataStore(context)
        assertTrue(store.settingsFlow.first().allowRemoteControl)
        store.updateAllowRemoteControl(false)
        assertFalse(store.settingsFlow.first().allowRemoteControl)
        store.resetDefaults()
        assertTrue(store.settingsFlow.first().allowRemoteControl)
    }

    @Test
    fun `remote device executor blocks commands when privacy toggle is disabled and records logs`() {
        val logger = ConnectionLogger(context)
        logger.clear()
        val executor = com.example.usb.RemoteDeviceExecutor(context, logger)
        val payload = com.example.usb.CableProtocol.RemoteCommandPayload(
            commandId = "c1",
            command = com.example.model.RemoteCommandType.VOLUME_UP,
            argument = "",
            sentAtMillis = 100L
        )
        val blockedAck = executor.execute(payload, allowRemoteControl = false)
        assertFalse(blockedAck.executed)
        assertTrue(blockedAck.message.contains("desactivado"))

        val telemetryAck = executor.execute(
            payload.copy(command = com.example.model.RemoteCommandType.REQUEST_DEVICE_TELEMETRY),
            allowRemoteControl = true
        )
        assertTrue(telemetryAck.executed)
        assertNotNull(telemetryAck.telemetry)
    }

    @Test
    fun `device optimizer helper cleans cache and computes SHA256 and MD5`() = runTest {
        val helper = com.example.media.DeviceOptimizerHelper(context)
        val dummyFile = java.io.File(context.cacheDir, "temp_test.bin")
        dummyFile.writeBytes(ByteArray(4096) { 7 })

        val healthBefore = helper.scanDeviceHealth()
        assertTrue(healthBefore.appCacheBytes >= 4096L)

        val freed = helper.cleanAppCacheAndTemps(includePartials = true, includeLogsAndUpdates = false)
        assertTrue(freed >= 4096L)

        val hashFile = java.io.File(context.filesDir, "verify_sample.txt")
        hashFile.writeText("abc", Charsets.UTF_8)
        val hashes = helper.computeFileHashes(android.net.Uri.fromFile(hashFile))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hashes.sha256)
        assertEquals("900150983cd24fb0d6963f7d28e17f72", hashes.md5)
    }

    @get:org.junit.Rule
    val composeRule = androidx.compose.ui.test.junit4.createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches and renders animated splash and home quick tiles`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNode(hasText("CABLELINK RD")).assertExists()

        // Avanzar pasando la animación de bienvenida (~1.25 s) hasta Inicio
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.onNode(hasText("EMPEZAR")).assertExists()
        composeRule.onNode(hasTestTag("home_remote_control_card")).assertExists()
        composeRule.onNode(hasTestTag("home_optimizer_card")).assertExists()
        composeRule.onNode(hasTestTag("home_tools_card")).assertExists()
    }
}
