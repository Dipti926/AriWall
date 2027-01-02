package com.dipti.ariwall.ui.preview

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.cache.OriginalImageCache
import com.dipti.ariwall.data.remote.UnifiedWallpaperRepository
import com.dipti.ariwall.data.taste.WallpaperFeedback
import com.dipti.ariwall.domain.model.ExpiredImageUrlException
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.ApplyWallpaperUseCase
import com.dipti.ariwall.domain.usecase.DownloadWallpaperUseCase
import com.dipti.ariwall.domain.usecase.ShareWallpaperUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lets the screen pair a message with matching haptic feedback. */
enum class MessageTone { NEUTRAL, SUCCESS, ERROR }

sealed interface PreviewEvent {
    data class ShowMessage(
        val message: String,
        val tone: MessageTone = MessageTone.NEUTRAL,
        val actionLabel: String? = null,
        val galleryUriString: String? = null,
    ) : PreviewEvent

    data class LaunchIntent(val intent: Intent) : PreviewEvent
}

data class PreviewUiState(
    val wallpaper: Wallpaper? = null,
    val originalInfo: OriginalImageInfo? = null,
    val isLoadingOriginal: Boolean = true,
    val downloadProgress: Float? = null,
    val loadError: String? = null,
    val isApplying: Boolean = false,
    val applyingTarget: WallpaperTarget? = null,
    val isDownloading: Boolean = false,
    val isSharing: Boolean = false,
    val showSetSheet: Boolean = false,
)

class PreviewViewModel(
    private val wallpaperId: String,
    private val wallpaperRepository: WallpaperRepository,
    private val unifiedWallpaperRepository: UnifiedWallpaperRepository,
    private val originalImageCache: OriginalImageCache,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val applyWallpaperUseCase: ApplyWallpaperUseCase,
    private val downloadWallpaperUseCase: DownloadWallpaperUseCase,
    private val shareWallpaperUseCase: ShareWallpaperUseCase,
    private val wallpaperFeedback: WallpaperFeedback,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PreviewUiState())
    val uiState: StateFlow<PreviewUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<PreviewEvent>()
    val events: SharedFlow<PreviewEvent> = _events.asSharedFlow()

    private var hasRetriedAfterRefresh = false
    private var startedOriginalDownload = false

    init {
        viewModelScope.launch {
            wallpaperRepository.observeWallpaper(wallpaperId).collect { wallpaper ->
                _uiState.update { it.copy(wallpaper = wallpaper) }
                if (wallpaper != null && !startedOriginalDownload) {
                    startedOriginalDownload = true
                    loadOriginalImage(wallpaper)
                }
            }
        }
    }

    fun retryLoadOriginal() {
        val current = _uiState.value.wallpaper ?: return
        hasRetriedAfterRefresh = false
        loadOriginalImage(current)
    }

    private fun loadOriginalImage(wallpaper: Wallpaper) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingOriginal = true,
                    downloadProgress = null,
                    loadError = null,
                )
            }

            val result = originalImageCache.getOrDownload(wallpaper) { read, total ->
                val progress = if (total > 0L) {
                    (read.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
                _uiState.update { state ->
                    if (state.isLoadingOriginal) state.copy(downloadProgress = progress) else state
                }
            }

            result
                .onSuccess { info ->
                    if (
                        wallpaper.width == 0 ||
                        wallpaper.height == 0 ||
                        (wallpaper.title.isBlank() && !info.suggestedTitle.isNullOrBlank())
                    ) {
                        wallpaperRepository.updateMetadataFromOriginal(
                            wallpaperId = wallpaper.id,
                            width = info.width,
                            height = info.height,
                            title = info.suggestedTitle,
                        )
                    }
                    _uiState.update {
                        it.copy(
                            originalInfo = info,
                            isLoadingOriginal = false,
                            downloadProgress = 1f,
                            loadError = null,
                        )
                    }
                }
                .onFailure { throwable ->
                    if (throwable is ExpiredImageUrlException && !hasRetriedAfterRefresh) {
                        hasRetriedAfterRefresh = true
                        val refreshed = wallpaperRepository.refreshIfLinkExpired(throwable.httpCode)
                        val updatedWallpaper = wallpaperRepository.getWallpaperById(wallpaperId)
                        if (refreshed && updatedWallpaper != null) {
                            loadOriginalImage(updatedWallpaper)
                            return@onFailure
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingOriginal = false,
                            downloadProgress = null,
                            loadError = throwable.message ?: "Failed to download original wallpaper.",
                        )
                    }
                }
        }
    }

    fun openSetSheet() {
        if (_uiState.value.originalInfo == null) {
            viewModelScope.launch {
                _events.emit(PreviewEvent.ShowMessage("Still loading full-resolution image..."))
            }
            return
        }
        _uiState.update { it.copy(showSetSheet = true) }
    }

    fun dismissSetSheet() {
        if (!_uiState.value.isApplying) {
            _uiState.update { it.copy(showSetSheet = false) }
        }
    }

    fun applyWallpaper(target: WallpaperTarget) {
        val info = _uiState.value.originalInfo ?: return
        if (_uiState.value.isApplying) return

        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, applyingTarget = target) }
            applyWallpaperUseCase(info.file, target)
                .onSuccess {
                    _uiState.value.wallpaper?.let { wall ->
                        viewModelScope.launch { unifiedWallpaperRepository.triggerDownloadIfNeeded(wall) }
                        viewModelScope.launch { wallpaperFeedback.onSetManually(wall) }
                    }
                    _uiState.update {
                        it.copy(isApplying = false, applyingTarget = null, showSetSheet = false)
                    }
                    _events.emit(PreviewEvent.ShowMessage("Wallpaper set on ${target.label}!", MessageTone.SUCCESS))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isApplying = false, applyingTarget = null) }
                    _events.emit(
                        PreviewEvent.ShowMessage(error.message ?: "Failed to apply wallpaper.", MessageTone.ERROR)
                    )
                }
        }
    }

    fun setWithAnotherApp() {
        val info = _uiState.value.originalInfo ?: return
        val wallpaper = _uiState.value.wallpaper ?: return
        if (_uiState.value.isApplying) return

        viewModelScope.launch {
            shareWallpaperUseCase.setWithAnotherApp(info.file, wallpaper.id, info.mimeType)
                .onSuccess { chooserIntent ->
                    _uiState.update { it.copy(showSetSheet = false) }
                    _events.emit(PreviewEvent.LaunchIntent(chooserIntent))
                    unifiedWallpaperRepository.triggerDownloadIfNeeded(wallpaper)
                    wallpaperFeedback.onSetManually(wallpaper)
                }
                .onFailure { error ->
                    _events.emit(
                        PreviewEvent.ShowMessage(
                            error.message ?: "Could not hand the wallpaper to another app.",
                            MessageTone.ERROR,
                        )
                    )
                }
        }
    }

    fun downloadOriginal() {
        val info = _uiState.value.originalInfo
        val wallpaper = _uiState.value.wallpaper
        if (info == null || wallpaper == null) {
            viewModelScope.launch {
                _events.emit(PreviewEvent.ShowMessage("Wait for full-resolution image to finish loading."))
            }
            return
        }
        if (_uiState.value.isDownloading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDownloading = true) }
            downloadWallpaperUseCase(
                sourceFile = info.file,
                wallpaperId = wallpaper.id,
                mimeType = info.mimeType,
            )
                .onSuccess { savedUri ->
                    viewModelScope.launch { unifiedWallpaperRepository.triggerDownloadIfNeeded(wallpaper) }
                    viewModelScope.launch { wallpaperFeedback.onDownloaded(wallpaper) }
                    _uiState.update { it.copy(isDownloading = false) }
                    _events.emit(
                        PreviewEvent.ShowMessage(
                            message = "Saved to Pictures/AlbumWalls",
                            tone = MessageTone.SUCCESS,
                            actionLabel = "Open",
                            galleryUriString = savedUri,
                        )
                    )
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isDownloading = false) }
                    _events.emit(
                        PreviewEvent.ShowMessage(error.message ?: "Download failed.", MessageTone.ERROR)
                    )
                }
        }
    }

    fun shareOriginal() {
        val info = _uiState.value.originalInfo
        val wallpaper = _uiState.value.wallpaper
        if (info == null || wallpaper == null) {
            viewModelScope.launch {
                _events.emit(PreviewEvent.ShowMessage("Wait for full-resolution image to finish loading."))
            }
            return
        }
        if (_uiState.value.isSharing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSharing = true) }
            shareWallpaperUseCase(
                sourceFile = info.file,
                wallpaperId = wallpaper.id,
                mimeType = info.mimeType,
            )
                .onSuccess { chooserIntent ->
                    _uiState.update { it.copy(isSharing = false) }
                    _events.emit(PreviewEvent.LaunchIntent(chooserIntent))
                    wallpaperFeedback.onShared(wallpaper)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSharing = false) }
                    _events.emit(
                        PreviewEvent.ShowMessage(error.message ?: "Unable to share wallpaper.", MessageTone.ERROR)
                    )
                }
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch {
            toggleFavoriteUseCase(wallpaperId)
        }
    }

    class Factory(
        private val wallpaperId: String,
        private val wallpaperRepository: WallpaperRepository,
        private val unifiedWallpaperRepository: UnifiedWallpaperRepository,
        private val originalImageCache: OriginalImageCache,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
        private val applyWallpaperUseCase: ApplyWallpaperUseCase,
        private val downloadWallpaperUseCase: DownloadWallpaperUseCase,
        private val shareWallpaperUseCase: ShareWallpaperUseCase,
    private val wallpaperFeedback: WallpaperFeedback,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PreviewViewModel(
                wallpaperId = wallpaperId,
                wallpaperRepository = wallpaperRepository,
                unifiedWallpaperRepository = unifiedWallpaperRepository,
                originalImageCache = originalImageCache,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
                applyWallpaperUseCase = applyWallpaperUseCase,
                downloadWallpaperUseCase = downloadWallpaperUseCase,
                shareWallpaperUseCase = shareWallpaperUseCase,
                wallpaperFeedback = wallpaperFeedback,
            ) as T
        }
    }
}
