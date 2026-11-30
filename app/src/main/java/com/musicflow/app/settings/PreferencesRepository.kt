package com.musicflow.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.musicflow.app.domain.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "musicflow_noapi_prefs")

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val audioOnlyByDefault: Boolean = true,
    val dataSaverEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUDIO_ONLY_DEFAULT = booleanPreferencesKey("audio_only_default")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            audioOnlyByDefault = prefs[Keys.AUDIO_ONLY_DEFAULT] ?: true,
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAudioOnlyByDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUDIO_ONLY_DEFAULT] = enabled }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }
}
