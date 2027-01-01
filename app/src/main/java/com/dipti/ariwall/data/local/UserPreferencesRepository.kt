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
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dipti.ariwall.domain.model.AutoRotateSource
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.model.WallpaperTarget
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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
            val rotationMinutes = prefs[KEY_AUTO_ROTATE_INTERVAL_MINUTES]
                // Up to v2.1 the interval was stored in hours.
                ?: prefs[KEY_AUTO_ROTATE_INTERVAL_HOURS]?.times(60)
                ?: UserSettings.DEFAULT_AUTO_ROTATE_INTERVAL_MINUTES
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
                dohEnabled = prefs[KEY_DOH_ENABLED] ?: false,
                autoRotateEnabled = prefs[KEY_AUTO_ROTATE_ENABLED] ?: false,
                autoRotateIntervalMinutes = rotationMinutes,
                autoRotateTarget = WallpaperTarget.entries.firstOrNull {
                    it.name == prefs[KEY_AUTO_ROTATE_TARGET]
                } ?: WallpaperTarget.BOTH,
                autoRotateSource = AutoRotateSource.fromId(prefs[KEY_AUTO_ROTATE_SOURCE]),
                autoRotateSourceId = prefs[KEY_AUTO_ROTATE_SOURCE_ID]?.takeIf { it.isNotBlank() },
                autoRotateAllowMetered = prefs[KEY_AUTO_ROTATE_ALLOW_METERED] ?: false,
                autoRotateLastRotatedAtMs = prefs[KEY_AUTO_ROTATE_LAST_ROTATED_MS],
                autoRotateNextDueAtMs = prefs[KEY_AUTO_ROTATE_NEXT_DUE_MS]
                    ?: prefs[KEY_AUTO_ROTATE_LAST_ROTATED_MS]?.plus(RotationSchedule.intervalMs(rotationMinutes)),
                autoRotateCurrentWallpaperId = prefs[KEY_AUTO_ROTATE_CURRENT_ID],
                learnTasteEnabled = prefs[KEY_LEARN_TASTE] ?: true,
                enabledSourceIds = prefs[KEY_ENABLED_SOURCE_IDS]
                    ?: WallpaperSource.defaultEnabledIds(),
                unsplashAccessKey = SecureKeyStore.decrypt(prefs[KEY_UNSPLASH_ACCESS_KEY]),
                pexelsApiKey = SecureKeyStore.decrypt(prefs[KEY_PEXELS_API_KEY]),
                wallhavenApiKey = SecureKeyStore.decrypt(prefs[KEY_WALLHAVEN_API_KEY]),
                githubToken = SecureKeyStore.decrypt(prefs[KEY_GITHUB_TOKEN]),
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

    suspend fun updateDohEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DOH_ENABLED] = enabled
        }
    }

    suspend fun updateAutoRotateEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_ENABLED] = enabled
        }
    }

    suspend fun updateAutoRotateIntervalMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_INTERVAL_MINUTES] = minutes.coerceIn(
                RotationSchedule.MIN_INTERVAL_MINUTES,
                RotationSchedule.MAX_INTERVAL_MINUTES,
            )
        }
    }

    suspend fun updateAutoRotateNextDueAt(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_NEXT_DUE_MS] = timestampMs
        }
    }

    suspend fun clearAutoRotateCurrentWallpaper() {
        dataStore.edit { prefs -> prefs.remove(KEY_AUTO_ROTATE_CURRENT_ID) }
    }

    suspend fun updateLearnTasteEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_LEARN_TASTE] = enabled }
    }

    suspend fun updateAutoRotateTarget(target: WallpaperTarget) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_TARGET] = target.name
        }
    }

    suspend fun updateAutoRotateSource(source: AutoRotateSource, sourceId: String? = null) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_SOURCE] = source.id
            if (sourceId.isNullOrBlank()) {
                prefs.remove(KEY_AUTO_ROTATE_SOURCE_ID)
            } else {
                prefs[KEY_AUTO_ROTATE_SOURCE_ID] = sourceId.trim()
            }
        }
    }

    suspend fun updateAutoRotateAllowMetered(allow: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_ALLOW_METERED] = allow
        }
    }

    suspend fun recordAutoRotation(wallpaperId: String, rotatedAtMs: Long, nextDueAtMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_ROTATE_LAST_ROTATED_MS] = rotatedAtMs
            prefs[KEY_AUTO_ROTATE_NEXT_DUE_MS] = nextDueAtMs
            prefs[KEY_AUTO_ROTATE_CURRENT_ID] = wallpaperId
        }
    }

    suspend fun updateSourceEnabled(source: WallpaperSource, enabled: Boolean) {
        dataStore.edit { prefs ->
            val current = (prefs[KEY_ENABLED_SOURCE_IDS] ?: WallpaperSource.defaultEnabledIds()).toMutableSet()
            if (enabled) current.add(source.id) else current.remove(source.id)
            prefs[KEY_ENABLED_SOURCE_IDS] = current
        }
    }

    suspend fun updateUnsplashAccessKey(key: String) {
        dataStore.edit { prefs ->
            val trimmed = key.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_UNSPLASH_ACCESS_KEY)
            else prefs[KEY_UNSPLASH_ACCESS_KEY] = SecureKeyStore.encrypt(trimmed)
        }
    }

    suspend fun updatePexelsApiKey(key: String) {
        dataStore.edit { prefs ->
            val trimmed = key.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_PEXELS_API_KEY)
            else prefs[KEY_PEXELS_API_KEY] = SecureKeyStore.encrypt(trimmed)
        }
    }

    suspend fun updateWallhavenApiKey(key: String) {
        dataStore.edit { prefs ->
            val trimmed = key.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_WALLHAVEN_API_KEY)
            else prefs[KEY_WALLHAVEN_API_KEY] = SecureKeyStore.encrypt(trimmed)
        }
    }

    suspend fun updateGitHubToken(token: String) {
        dataStore.edit { prefs ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) prefs.remove(KEY_GITHUB_TOKEN)
            else prefs[KEY_GITHUB_TOKEN] = SecureKeyStore.encrypt(trimmed)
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
        val KEY_DOH_ENABLED = booleanPreferencesKey("doh_enabled")
        val KEY_AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
        val KEY_AUTO_ROTATE_INTERVAL_HOURS = intPreferencesKey("auto_rotate_interval_hours")
        val KEY_AUTO_ROTATE_INTERVAL_MINUTES = intPreferencesKey("auto_rotate_interval_minutes")
        val KEY_AUTO_ROTATE_NEXT_DUE_MS = longPreferencesKey("auto_rotate_next_due_ms")
        val KEY_AUTO_ROTATE_CURRENT_ID = stringPreferencesKey("auto_rotate_current_wallpaper_id")
        val KEY_LEARN_TASTE = booleanPreferencesKey("learn_taste_enabled")
        val KEY_AUTO_ROTATE_TARGET = stringPreferencesKey("auto_rotate_target")
        val KEY_AUTO_ROTATE_SOURCE = stringPreferencesKey("auto_rotate_source")
        val KEY_AUTO_ROTATE_SOURCE_ID = stringPreferencesKey("auto_rotate_source_id")
        val KEY_AUTO_ROTATE_ALLOW_METERED = booleanPreferencesKey("auto_rotate_allow_metered")
        val KEY_AUTO_ROTATE_LAST_ROTATED_MS = longPreferencesKey("auto_rotate_last_rotated_ms")
        val KEY_ENABLED_SOURCE_IDS = stringSetPreferencesKey("enabled_source_ids")
        val KEY_UNSPLASH_ACCESS_KEY = stringPreferencesKey("unsplash_access_key")
        val KEY_PEXELS_API_KEY = stringPreferencesKey("pexels_api_key")
        val KEY_WALLHAVEN_API_KEY = stringPreferencesKey("wallhaven_api_key")
        val KEY_GITHUB_TOKEN = stringPreferencesKey("github_token")
    }
}
