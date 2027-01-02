package com.dipti.ariwall.ui.settings

import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.BuildConfig
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.remote.AppReleaseInfo
import com.dipti.ariwall.data.remote.GitHubUpdateChecker
import com.dipti.ariwall.data.sync.AutoRotateScheduler
import com.dipti.ariwall.data.sync.WallpaperRotationEngine
import com.dipti.ariwall.data.taste.TasteRepository
import com.dipti.ariwall.domain.model.AutoRotateSource
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.ClearCacheUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val albums: List<WallpaperAlbum> = emptyList(),
    val dynamicColorEnabled: Boolean = false,
    val trueOledDarkEnabled: Boolean = true,
    val foregroundSyncIntervalMinutes: Int = UserSettings.DEFAULT_FOREGROUND_SYNC_MINUTES,
    val lastSyncedAtMs: Long? = null,
    val totalWallpapers: Int = 0,
    val galleryFolderName: String = UserSettings.DEFAULT_GALLERY_FOLDER,
    val dohEnabled: Boolean = false,
    val enabledSourceIds: Set<String> = WallpaperSource.defaultEnabledIds(),
    val unsplashAccessKey: String = "",
    val pexelsApiKey: String = "",
    val wallhavenApiKey: String = "",
    val githubToken: String = "",
    val autoRotateEnabled: Boolean = false,
    val autoRotateIntervalMinutes: Int = UserSettings.DEFAULT_AUTO_ROTATE_INTERVAL_MINUTES,
    val autoRotateTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val autoRotateSource: AutoRotateSource = AutoRotateSource.ALL_ALBUMS,
    val autoRotateSourceId: String? = null,
    val autoRotateAllowMetered: Boolean = false,
    val autoRotateLastRotatedAtMs: Long? = null,
    val autoRotateNextDueAtMs: Long? = null,
    val learnTasteEnabled: Boolean = true,
    val learnedLikes: List<String> = emptyList(),
    val hasLearnedTaste: Boolean = false,
    val isBatteryUnrestricted: Boolean = true,
    val diskCacheBytes: Long = 0L,
    val isSyncing: Boolean = false,
    val isAddingAlbum: Boolean = false,
    val isClearingCache: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val availableUpdate: AppReleaseInfo? = null,
    val updateStatusMessage: String? = null,
    val statusMessage: String? = null,
    val isStatusError: Boolean = false,
) {
    val cacheSizeLabel: String
        get() = OriginalImageInfo.formatBytes(diskCacheBytes)
}

class SettingsViewModel(
    private val appContext: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val clearCacheUseCase: ClearCacheUseCase,
    private val gitHubUpdateChecker: GitHubUpdateChecker,
    private val tasteRepository: TasteRepository,
    private val rotationEngine: WallpaperRotationEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            wallpaperRepository.ensureDefaultAlbumsSeeded()
            combine(
                preferencesRepository.settingsFlow,
                wallpaperRepository.observeAlbums(),
                wallpaperRepository.observeEnabledCount(),
            ) { settings, albums, enabledCount ->
                Triple(settings, albums, enabledCount)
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
                        dohEnabled = settings.dohEnabled,
                        enabledSourceIds = settings.enabledSourceIds,
                        unsplashAccessKey = settings.unsplashAccessKey,
                        pexelsApiKey = settings.pexelsApiKey,
                        wallhavenApiKey = settings.wallhavenApiKey,
                        githubToken = settings.githubToken,
                        autoRotateEnabled = settings.autoRotateEnabled,
                        autoRotateIntervalMinutes = settings.autoRotateIntervalMinutes,
                        autoRotateTarget = settings.autoRotateTarget,
                        autoRotateSource = settings.autoRotateSource,
                        autoRotateSourceId = settings.autoRotateSourceId,
                        autoRotateAllowMetered = settings.autoRotateAllowMetered,
                        autoRotateLastRotatedAtMs = settings.autoRotateLastRotatedAtMs,
                        autoRotateNextDueAtMs = settings.autoRotateNextDueAtMs,
                        learnTasteEnabled = settings.learnTasteEnabled,
                    )
                }
            }
        }
        viewModelScope.launch {
            tasteRepository.observeProfile().collect { profile ->
                _uiState.update {
                    it.copy(learnedLikes = profile.topLikes(limit = 4), hasLearnedTaste = !profile.isEmpty)
                }
            }
        }
        onScreenVisible()
    }

    fun onScreenVisible() {
        refreshCacheSize()
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        _uiState.update {
            it.copy(
                isBatteryUnrestricted =
                    powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true,
            )
        }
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

    fun toggleDoh(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateDohEnabled(enabled)
        }
    }

    fun toggleSourceEnabled(source: WallpaperSource, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateSourceEnabled(source, enabled)
        }
    }

    fun saveApiKeys(
        unsplashKey: String,
        pexelsKey: String,
        wallhavenKey: String,
        githubToken: String,
    ) {
        viewModelScope.launch {
            preferencesRepository.updateUnsplashAccessKey(unsplashKey)
            preferencesRepository.updatePexelsApiKey(pexelsKey)
            preferencesRepository.updateWallhavenApiKey(wallhavenKey)
            preferencesRepository.updateGitHubToken(githubToken)
            _uiState.update {
                it.copy(
                    statusMessage = "API keys saved securely.",
                    isStatusError = false,
                )
            }
        }
    }

    fun setForegroundSyncInterval(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.updateForegroundSyncIntervalMinutes(minutes)
        }
    }

    fun toggleAutoRotate(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) restartRotationInterval(_uiState.value.autoRotateIntervalMinutes)
            preferencesRepository.updateAutoRotateEnabled(enabled)
            AutoRotateScheduler.sync(appContext, preferencesRepository)
        }
    }

    fun setAutoRotateIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.updateAutoRotateIntervalMinutes(minutes)
            restartRotationInterval(minutes)
            AutoRotateScheduler.sync(appContext, preferencesRepository)
        }
    }

    private suspend fun restartRotationInterval(minutes: Int) {
        preferencesRepository.updateAutoRotateNextDueAt(
            System.currentTimeMillis() + RotationSchedule.intervalMs(minutes)
        )
    }

    fun toggleLearnTaste(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateLearnTasteEnabled(enabled) }
    }

    fun resetTaste() {
        viewModelScope.launch {
            tasteRepository.reset()
            refillRotationQueue()
        }
    }

    /** Upcoming wallpapers were chosen under the old settings, so pick new ones. */
    private suspend fun refillRotationQueue() {
        withContext(Dispatchers.IO) { rotationEngine.discardQueue() }
        val settings = preferencesRepository.getCurrentSettings()
        if (settings.autoRotateEnabled) {
            AutoRotateScheduler.enqueuePrefetch(appContext, settings.autoRotateAllowMetered, replace = true)
        }
    }

    fun setAutoRotateTarget(target: WallpaperTarget) {
        viewModelScope.launch {
            preferencesRepository.updateAutoRotateTarget(target)
        }
    }

    fun setAutoRotateSource(source: AutoRotateSource, sourceId: String? = null) {
        viewModelScope.launch {
            preferencesRepository.updateAutoRotateSource(source, sourceId)
            refillRotationQueue()
        }
    }

    fun toggleAutoRotateAllowMetered(allow: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAutoRotateAllowMetered(allow)
            if (_uiState.value.autoRotateEnabled) {
                AutoRotateScheduler.enqueuePrefetch(appContext, allow, replace = true)
            }
        }
    }

    fun rotateNow() {
        AutoRotateScheduler.rotateNow(appContext)
        _uiState.update {
            it.copy(
                statusMessage = "Changing wallpaper…",
                isStatusError = false,
            )
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateStatusMessage = null) }
            gitHubUpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                .onSuccess { release ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = release,
                            updateStatusMessage = if (release == null) {
                                "You're up to date (v${BuildConfig.VERSION_NAME})."
                            } else {
                                "Update available: ${release.tagName}"
                            },
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = "Update check failed: ${err.message ?: "network error"}",
                        )
                    }
                }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(availableUpdate = null) }
    }

    fun downloadAndInstallUpdate(release: AppReleaseInfo) {
        gitHubUpdateChecker.downloadAndInstallApk(release) { errorMsg ->
            _uiState.update {
                it.copy(updateStatusMessage = errorMsg)
            }
        }
        _uiState.update {
            it.copy(
                availableUpdate = null,
                updateStatusMessage = "Downloading ${release.tagName}...",
            )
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
        private val appContext: Context,
        private val preferencesRepository: UserPreferencesRepository,
        private val wallpaperRepository: WallpaperRepository,
        private val syncAlbumUseCase: SyncAlbumUseCase,
        private val clearCacheUseCase: ClearCacheUseCase,
        private val gitHubUpdateChecker: GitHubUpdateChecker,
    private val tasteRepository: TasteRepository,
    private val rotationEngine: WallpaperRotationEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                appContext = appContext.applicationContext,
                preferencesRepository = preferencesRepository,
                wallpaperRepository = wallpaperRepository,
                syncAlbumUseCase = syncAlbumUseCase,
                clearCacheUseCase = clearCacheUseCase,
                gitHubUpdateChecker = gitHubUpdateChecker,
                tasteRepository = tasteRepository,
                rotationEngine = rotationEngine,
            ) as T
        }
    }
}
