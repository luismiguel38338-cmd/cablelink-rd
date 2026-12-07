package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.ScreenQuality
import com.example.update.AutoUpdateMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "cablelink_settings")

/**
 * Almacena todas las preferencias locales de CABLELINK RD mediante Jetpack DataStore.
 */
class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DESTINATION_FOLDER = stringPreferencesKey("destination_folder")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SOUND_ON_COMPLETE = booleanPreferencesKey("sound_on_complete")
        val VIBRATE_ON_COMPLETE = booleanPreferencesKey("vibrate_on_complete")
        val KEEP_CONNECTION_SCREEN_OFF = booleanPreferencesKey("keep_connection_screen_off")
        val AUTO_RECONNECT_USB = booleanPreferencesKey("auto_reconnect_usb")
        val KEEP_ALIVE_PING = booleanPreferencesKey("keep_alive_ping")
        val CONNECTION_TIMEOUT_SECONDS = intPreferencesKey("connection_timeout_seconds")
        val USB_CHUNK_SIZE_KB = intPreferencesKey("usb_chunk_size_kb")
        val VERIFY_SHA256 = booleanPreferencesKey("verify_sha256")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val WIFI_ONLY_UPDATES = booleanPreferencesKey("wifi_only_updates")
        val AUTO_UPDATE_MODE = stringPreferencesKey("auto_update_mode")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")
        val ALLOW_REMOTE_CONTROL = booleanPreferencesKey("allow_remote_control")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val qualityName = prefs[Keys.DEFAULT_QUALITY] ?: ScreenQuality.HD.name
        val quality = ScreenQuality.entries.firstOrNull { it.name == qualityName } ?: ScreenQuality.HD
        val updateModeName = prefs[Keys.AUTO_UPDATE_MODE] ?: AutoUpdateMode.FLEXIBLE.name
        val updateMode = AutoUpdateMode.entries.firstOrNull { it.name == updateModeName } ?: AutoUpdateMode.FLEXIBLE
        val chunkKb = prefs[Keys.USB_CHUNK_SIZE_KB] ?: 0
        val timeoutSec = (prefs[Keys.CONNECTION_TIMEOUT_SECONDS] ?: 10).coerceIn(5, 30)

        AppSettings(
            destinationFolderName = prefs[Keys.DESTINATION_FOLDER] ?: "CableLink",
            defaultScreenQuality = quality,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            soundOnComplete = prefs[Keys.SOUND_ON_COMPLETE] ?: true,
            vibrateOnComplete = prefs[Keys.VIBRATE_ON_COMPLETE] ?: false,
            keepConnectionScreenOff = prefs[Keys.KEEP_CONNECTION_SCREEN_OFF] ?: true,
            autoReconnectUsb = prefs[Keys.AUTO_RECONNECT_USB] ?: true,
            keepAlivePingEnabled = prefs[Keys.KEEP_ALIVE_PING] ?: true,
            connectionTimeoutSeconds = timeoutSec,
            usbChunkSizeKb = if (chunkKb == 0) 0 else chunkKb.coerceIn(32, 128),
            verifySha256 = prefs[Keys.VERIFY_SHA256] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            wifiOnlyUpdates = prefs[Keys.WIFI_ONLY_UPDATES] ?: false,
            autoUpdateMode = updateMode,
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK_MILLIS] ?: 0L,
            allowRemoteControl = prefs[Keys.ALLOW_REMOTE_CONTROL] ?: true
        )
    }

    suspend fun updateDestinationFolder(folderName: String) {
        val sanitized = folderName.trim().replace(Regex("[^a-zA-Z0-9_\\- ]"), "").ifEmpty { "CableLink" }
        context.settingsDataStore.edit { it[Keys.DESTINATION_FOLDER] = sanitized }
    }

    suspend fun updateDefaultScreenQuality(quality: ScreenQuality) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.name }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateSoundOnComplete(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ON_COMPLETE] = enabled }
    }

    suspend fun updateVibrateOnComplete(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VIBRATE_ON_COMPLETE] = enabled }
    }

    suspend fun updateKeepConnectionScreenOff(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_CONNECTION_SCREEN_OFF] = enabled }
    }

    suspend fun updateAutoReconnectUsb(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_RECONNECT_USB] = enabled }
    }

    suspend fun updateKeepAlivePing(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_ALIVE_PING] = enabled }
    }

    suspend fun updateConnectionTimeoutSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.CONNECTION_TIMEOUT_SECONDS] = seconds.coerceIn(5, 30) }
    }

    suspend fun updateUsbChunkSizeKb(sizeKb: Int) {
        context.settingsDataStore.edit { it[Keys.USB_CHUNK_SIZE_KB] = sizeKb }
    }

    suspend fun updateVerifySha256(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VERIFY_SHA256] = enabled }
    }

    suspend fun updateAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun updateWifiOnlyUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WIFI_ONLY_UPDATES] = enabled }
    }

    suspend fun updateAutoUpdateMode(mode: AutoUpdateMode) {
        context.settingsDataStore.edit { it[Keys.AUTO_UPDATE_MODE] = mode.name }
    }

    suspend fun updateLastUpdateCheckMillis(timestamp: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_UPDATE_CHECK_MILLIS] = timestamp }
    }

    suspend fun updateAllowRemoteControl(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALLOW_REMOTE_CONTROL] = enabled }
    }

    suspend fun resetDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }
}
