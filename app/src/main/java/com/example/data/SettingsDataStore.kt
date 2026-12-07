package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.ScreenQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "cablelink_settings")

/**
 * Almacena las preferencias locales de CABLELINK RD mediante Jetpack DataStore.
 */
class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DESTINATION_FOLDER = stringPreferencesKey("destination_folder")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SOUND_ON_COMPLETE = booleanPreferencesKey("sound_on_complete")
        val VIBRATE_ON_COMPLETE = booleanPreferencesKey("vibrate_on_complete")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val qualityName = prefs[Keys.DEFAULT_QUALITY] ?: ScreenQuality.HD.name
        val quality = ScreenQuality.entries.firstOrNull { it.name == qualityName } ?: ScreenQuality.HD
        AppSettings(
            destinationFolderName = prefs[Keys.DESTINATION_FOLDER] ?: "CableLink",
            defaultScreenQuality = quality,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            soundOnComplete = prefs[Keys.SOUND_ON_COMPLETE] ?: true,
            vibrateOnComplete = prefs[Keys.VIBRATE_ON_COMPLETE] ?: false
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
}
