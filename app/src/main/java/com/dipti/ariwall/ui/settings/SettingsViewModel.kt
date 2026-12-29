package com.dipti.ariwall.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.UserSettings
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
    val albumUrlInput: String = UserSettings.DEFAULT_ALBUM_URL,
    val savedAlbumUrl: String = UserSettings.DEFAULT_ALBUM_URL,
    val dynamicColorEnabled: Boolean = false,
    val lastSyncedAtMs: Long? = null,
    val albumTitle: String? = null,
    val totalWallpapers: Int = 0,
    val galleryFolderName: String = UserSettings.DEFAULT_GALLERY_FOLDER,
    val diskCacheBytes: Long = 0L,
    val isSyncing: Boolean = false,
    val isClearingCache: Boolean = false,
    val syncStatusMessage: String? = null,
    val isSyncError: Boolean = false,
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

    private var urlInputInitialized = false

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.settingsFlow,
                wallpaperRepository.observeWallpapers(),
            ) { settings, wallpapers ->
                settings to wallpapers.size
            }.collect { (settings, totalCount) ->
                _uiState.update { current ->
                    val nextInput = if (!urlInputInitialized) {
                        urlInputInitialized = true
                        settings.albumUrl
                    } else {
                        current.albumUrlInput
                    }
                    current.copy(
                        albumUrlInput = nextInput,
                        savedAlbumUrl = settings.albumUrl,
                        dynamicColorEnabled = settings.dynamicColorEnabled,
                        lastSyncedAtMs = settings.lastSyncedAtMs,
                        albumTitle = settings.albumTitle,
                        totalWallpapers = totalCount,
                        galleryFolderName = settings.galleryFolderName,
                    )
                }
            }
        }
        refreshCacheSize()
    }

    fun onAlbumUrlChanged(newUrl: String) {
        _uiState.update {
            it.copy(
                albumUrlInput = newUrl,
                syncStatusMessage = null,
                isSyncError = false,
            )
        }
    }

    fun resetAlbumUrlToDefault() {
        _uiState.update {
            it.copy(
                albumUrlInput = UserSettings.DEFAULT_ALBUM_URL,
                syncStatusMessage = null,
                isSyncError = false,
            )
        }
    }

    fun testAndSyncAlbum() {
        val candidateUrl = _uiState.value.albumUrlInput.trim()
        if (candidateUrl.isBlank() || _uiState.value.isSyncing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    syncStatusMessage = null,
                    isSyncError = false,
                )
            }

            syncAlbumUseCase(candidateUrl)
                .onSuccess { result ->
                    val titlePart = result.albumTitle?.let { "\"$it\" • " }.orEmpty()
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = "Synced ${titlePart}${result.totalCount} wallpapers found.",
                            isSyncError = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = error.message ?: "Failed to sync album URL.",
                            isSyncError = true,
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
                    syncStatusMessage = "Image cache cleared.",
                    isSyncError = false,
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
