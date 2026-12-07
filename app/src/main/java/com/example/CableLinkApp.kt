package com.example

import android.app.Application
import com.example.data.CableLinkDatabase
import com.example.data.FeedbackNotifier
import com.example.data.HistoryRepository
import com.example.data.SettingsDataStore
import com.example.media.ContactsVcfHelper
import com.example.media.DeviceOptimizerHelper
import com.example.media.InstalledAppsRepository
import com.example.media.MediaStorageHelper
import com.example.media.ScreenCastEngine
import com.example.update.PlayUpdateManager
import com.example.usb.ConnectionLogger
import com.example.usb.RemoteDeviceExecutor
import com.example.usb.UsbLinkManager
import com.example.usb.WirelessSyncEngine

/**
 * Contenedor principal de dependencias a nivel de aplicación de CABLELINK RD (LM Produce).
 * Garantiza que la conexión USB o inalámbrica y el registro sobrevivan a cambios de pantalla y rotaciones.
 */
class CableLinkApp : Application() {

    val database: CableLinkDatabase by lazy { CableLinkDatabase.getInstance(this) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.historyDao()) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val mediaStorageHelper: MediaStorageHelper by lazy { MediaStorageHelper(this) }
    val installedAppsRepository: InstalledAppsRepository by lazy { InstalledAppsRepository(this) }
    val contactsVcfHelper: ContactsVcfHelper by lazy { ContactsVcfHelper(this) }
    val deviceOptimizerHelper: DeviceOptimizerHelper by lazy { DeviceOptimizerHelper(this) }
    val feedbackNotifier: FeedbackNotifier by lazy { FeedbackNotifier(this) }
    val screenCastEngine: ScreenCastEngine by lazy { ScreenCastEngine(this) }
    val playUpdateManager: PlayUpdateManager by lazy { PlayUpdateManager(this) }
    val connectionLogger: ConnectionLogger by lazy { ConnectionLogger(this) }
    val remoteDeviceExecutor: RemoteDeviceExecutor by lazy { RemoteDeviceExecutor(this, connectionLogger) }
    val wirelessSyncEngine: WirelessSyncEngine by lazy { WirelessSyncEngine(this, connectionLogger) }

    val usbLinkManager: UsbLinkManager by lazy {
        UsbLinkManager(
            context = this,
            mediaStorage = mediaStorageHelper,
            historyRepository = historyRepository,
            settingsDataStore = settingsDataStore,
            feedbackNotifier = feedbackNotifier,
            screenCastEngine = screenCastEngine,
            logger = connectionLogger,
            remoteDeviceExecutor = remoteDeviceExecutor,
            wirelessSyncEngine = wirelessSyncEngine
        )
    }
}
