package com.dipti.ariwall.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dipti.ariwall.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.userSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ariwall_settings",
)

interface SyncSettingsStore {
    suspend fun getCurrentSettings(): UserSettings
    suspend fun updateSyncMetadata(
        syncedAtMs: Long,
        albumTitle: String?,
        albumUrl: String? = null,
    )
}

class UserPreferencesRepository(
    context: Context,
) : SyncSettingsStore {
    private val dataStore = context.applicationContext.userSettingsDataStore

    val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserSettings(
                albumUrl = prefs[KEY_ALBUM_URL]?.takeIf { it.isNotBlank() }
                    ?: UserSettings.DEFAULT_ALBUM_URL,
                dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR] ?: false,
                trueOledDarkEnabled = prefs[KEY_TRUE_OLED_DARK] ?: true,
                selectedSourceAlbumId = prefs[KEY_SELECTED_SOURCE_ALBUM_ID]?.takeIf { it.isNotBlank() },
                foregroundSyncIntervalMinutes = prefs[KEY_FOREGROUND_SYNC_INTERVAL_MINUTES]
                    ?: UserSettings.DEFAULT_FOREGROUND_SYNC_MINUTES,
                lastSyncedAtMs = prefs[KEY_LAST_SYNCED_AT_MS],
                albumTitle = prefs[KEY_ALBUM_TITLE]?.takeIf { it.isNotBlank() },
                galleryFolderName = UserSettings.DEFAULT_GALLERY_FOLDER,
            )
        }

    override suspend fun getCurrentSettings(): UserSettings = settingsFlow.first()

    suspend fun updateAlbumUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[KEY_ALBUM_URL] = url.trim()
        }
    }

    suspend fun updateDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun updateTrueOledDarkEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TRUE_OLED_DARK] = enabled
        }
    }

    suspend fun updateSelectedSourceAlbumId(albumId: String?) {
        dataStore.edit { prefs ->
            if (albumId.isNullOrBlank()) {
                prefs.remove(KEY_SELECTED_SOURCE_ALBUM_ID)
            } else {
                prefs[KEY_SELECTED_SOURCE_ALBUM_ID] = albumId.trim()
            }
        }
    }

    suspend fun updateForegroundSyncIntervalMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_FOREGROUND_SYNC_INTERVAL_MINUTES] = minutes.coerceAtLeast(0)
        }
    }

    override suspend fun updateSyncMetadata(
        syncedAtMs: Long,
        albumTitle: String?,
        albumUrl: String?,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SYNCED_AT_MS] = syncedAtMs
            if (albumTitle.isNullOrBlank()) {
                prefs.remove(KEY_ALBUM_TITLE)
            } else {
                prefs[KEY_ALBUM_TITLE] = albumTitle.trim()
            }
            if (!albumUrl.isNullOrBlank()) {
                prefs[KEY_ALBUM_URL] = albumUrl.trim()
            }
        }
    }

    private companion object {
        val KEY_ALBUM_URL = stringPreferencesKey("album_url")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val KEY_TRUE_OLED_DARK = booleanPreferencesKey("true_oled_dark_enabled")
        val KEY_SELECTED_SOURCE_ALBUM_ID = stringPreferencesKey("selected_source_album_id")
        val KEY_FOREGROUND_SYNC_INTERVAL_MINUTES = intPreferencesKey("foreground_sync_interval_minutes")
        val KEY_LAST_SYNCED_AT_MS = longPreferencesKey("last_synced_at_ms")
        val KEY_ALBUM_TITLE = stringPreferencesKey("album_title")
    }
}
