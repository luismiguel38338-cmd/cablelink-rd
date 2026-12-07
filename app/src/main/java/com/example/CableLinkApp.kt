package com.example

import android.app.Application
import com.example.data.CableLinkDatabase
import com.example.data.FeedbackNotifier
import com.example.data.HistoryRepository
import com.example.data.SettingsDataStore
import com.example.media.InstalledAppsRepository
import com.example.media.MediaStorageHelper
import com.example.media.ScreenCastEngine
import com.example.usb.UsbLinkManager

/**
 * Contenedor principal de dependencias de CABLELINK RD (LM Produce).
 */
class CableLinkApp : Application() {

    val database: CableLinkDatabase by lazy { CableLinkDatabase.getInstance(this) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.historyDao()) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val mediaStorageHelper: MediaStorageHelper by lazy { MediaStorageHelper(this) }
    val installedAppsRepository: InstalledAppsRepository by lazy { InstalledAppsRepository(this) }
    val feedbackNotifier: FeedbackNotifier by lazy { FeedbackNotifier(this) }
    val screenCastEngine: ScreenCastEngine by lazy { ScreenCastEngine(this) }

    val usbLinkManager: UsbLinkManager by lazy {
        UsbLinkManager(
            context = this,
            mediaStorage = mediaStorageHelper,
            historyRepository = historyRepository,
            settingsDataStore = settingsDataStore,
            feedbackNotifier = feedbackNotifier,
            screenCastEngine = screenCastEngine
        )
    }
}
