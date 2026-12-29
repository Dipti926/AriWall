package com.dipti.ariwall.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.ClearCacheUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val albums: List<WallpaperAlbum> = emptyList(),
    val dynamicColorEnabled: Boolean = false,
    val trueOledDarkEnabled: Boolean = true,
    val foregroundSyncIntervalMinutes: Int = UserSettings.DEFAULT_FOREGROUND_SYNC_MINUTES,
    val lastSyncedAtMs: Long? = null,
    val totalWallpapers: Int = 0,
    val galleryFolderName: String = UserSettings.DEFAULT_GALLERY_FOLDER,
    val diskCacheBytes: Long = 0L,
    val isSyncing: Boolean = false,
    val isAddingAlbum: Boolean = false,
    val isClearingCache: Boolean = false,
    val statusMessage: String? = null,
    val isStatusError: Boolean = false,
) {
    val cacheSizeLabel: String
        get() = OriginalImageInfo.formatBytes(diskCacheBytes)
}

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val clearCacheUseCase: ClearCacheUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            wallpaperRepository.ensureDefaultAlbumsSeeded()
            combine(
                preferencesRepository.settingsFlow,
                wallpaperRepository.observeAlbums(),
                wallpaperRepository.observeEnabledWallpapers(),
            ) { settings, albums, enabledWallpapers ->
                Triple(settings, albums, enabledWallpapers.distinctBy { it.baseUrl }.size)
            }.collect { (settings, albums, enabledCount) ->
                _uiState.update { current ->
                    current.copy(
                        albums = albums,
                        dynamicColorEnabled = settings.dynamicColorEnabled,
                        trueOledDarkEnabled = settings.trueOledDarkEnabled,
                        foregroundSyncIntervalMinutes = settings.foregroundSyncIntervalMinutes,
                        lastSyncedAtMs = settings.lastSyncedAtMs,
                        totalWallpapers = enabledCount,
                        galleryFolderName = settings.galleryFolderName,
                    )
                }
            }
        }
        refreshCacheSize()
    }

    fun refreshAllAlbums() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    statusMessage = null,
                    isStatusError = false,
                )
            }

            val result = syncAlbumUseCase()
            val (message, isError) = when {
                result.totalAlbumsAttempted == 0 ->
                    "No albums enabled. Turn on at least one album to sync." to true
                result.failedAlbums.isEmpty() ->
                    "Synced ${result.succeededAlbums} album(s) • ${result.totalWallpapers} wallpapers ready." to false
                result.succeededAlbums > 0 ->
                    "Synced ${result.succeededAlbums}/${result.totalAlbumsAttempted} albums. Failed: ${
                        result.failedAlbums.joinToString(", ") { it.first }
                    }" to true
                else ->
                    "Failed to sync albums: ${result.failedAlbums.joinToString(", ") { it.first }}" to true
            }

            _uiState.update {
                it.copy(
                    isSyncing = false,
                    statusMessage = message,
                    isStatusError = isError,
                )
            }
        }
    }

    fun toggleAlbumEnabled(albumId: String, enabled: Boolean) {
        viewModelScope.launch {
            wallpaperRepository.setAlbumEnabled(albumId, enabled)
        }
    }

    fun addAlbum(name: String, url: String) {
        if (_uiState.value.isAddingAlbum || url.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAddingAlbum = true,
                    statusMessage = null,
                    isStatusError = false,
                )
            }

            wallpaperRepository.addAlbum(name, url)
                .onSuccess { added ->
                    _uiState.update {
                        it.copy(
                            isAddingAlbum = false,
                            statusMessage = "Added \"${added.name}\" (${added.itemCount} wallpapers).",
                            isStatusError = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isAddingAlbum = false,
                            statusMessage = error.message ?: "Could not add album.",
                            isStatusError = true,
                        )
                    }
                }
        }
    }

    fun editAlbum(albumId: String, newName: String, newUrl: String) {
        viewModelScope.launch {
            val existing = _uiState.value.albums.firstOrNull { it.id == albumId } ?: return@launch
            val nameChanged = newName.isNotBlank() && newName.trim() != existing.name
            val urlChanged = newUrl.isNotBlank() && newUrl.trim() != existing.url

            if (nameChanged) {
                wallpaperRepository.renameAlbum(albumId, newName)
            }
            if (urlChanged) {
                wallpaperRepository.updateAlbumUrl(albumId, newUrl)
                wallpaperRepository.syncSingleAlbum(albumId)
                    .onSuccess { res ->
                        _uiState.update {
                            it.copy(
                                statusMessage = "Updated & synced \"${newName.ifBlank { existing.name }}\" (${res.totalCount} wallpapers).",
                                isStatusError = false,
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                statusMessage = err.message ?: "Updated URL, but sync failed.",
                                isStatusError = true,
                            )
                        }
                    }
            } else if (nameChanged) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Renamed album to \"${newName.trim()}\".",
                        isStatusError = false,
                    )
                }
            }
        }
    }

    fun removeAlbum(albumId: String) {
        viewModelScope.launch {
            val removedName = _uiState.value.albums.firstOrNull { it.id == albumId }?.name
            wallpaperRepository.removeAlbum(albumId)
            if (removedName != null) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Removed \"$removedName\".",
                        isStatusError = false,
                    )
                }
            }
        }
    }

    fun toggleDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateDynamicColorEnabled(enabled)
        }
    }

    fun toggleTrueOledDark(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateTrueOledDarkEnabled(enabled)
        }
    }

    fun setForegroundSyncInterval(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.updateForegroundSyncIntervalMinutes(minutes)
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val size = clearCacheUseCase.getCacheSizeBytes()
            _uiState.update { it.copy(diskCacheBytes = size) }
        }
    }

    fun clearCache() {
        if (_uiState.value.isClearingCache) return
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true) }
            val remainingBytes = clearCacheUseCase()
            _uiState.update {
                it.copy(
                    diskCacheBytes = remainingBytes,
                    isClearingCache = false,
                    statusMessage = "Image cache cleared.",
                    isStatusError = false,
                )
            }
        }
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val syncAlbumUseCase: SyncAlbumUseCase,
        private val clearCacheUseCase: ClearCacheUseCase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                preferencesRepository = preferencesRepository,
                wallpaperRepository = wallpaperRepository,
                syncAlbumUseCase = syncAlbumUseCase,
                clearCacheUseCase = clearCacheUseCase,
            ) as T
        }
    }
}
