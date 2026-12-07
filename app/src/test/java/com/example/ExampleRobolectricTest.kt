package com.example

import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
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

    @get:org.junit.Rule
    val composeRule = androidx.compose.ui.test.junit4.createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches and renders splash and home without crashing`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNode(androidx.compose.ui.test.hasText("CABLELINK RD")).assertExists()

        // Avanzar pasando la animación de bienvenida (~1.1 s) hasta Inicio
        composeRule.mainClock.advanceTimeBy(1500L)
        composeRule.onNode(androidx.compose.ui.test.hasText("EMPEZAR")).assertExists()
    }
}
