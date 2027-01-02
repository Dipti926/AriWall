package com.dipti.ariwall.ui.editor

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.cache.OriginalImageCache
import com.dipti.ariwall.data.taste.WallpaperFeedback
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.ApplyWallpaperUseCase
import com.dipti.ariwall.domain.usecase.DownloadWallpaperUseCase
import com.dipti.ariwall.domain.usecase.ShareWallpaperUseCase
import com.dipti.ariwall.ui.preview.MessageTone
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface StudioEditorEvent {
    data class ShowMessage(
        val message: String,
        val tone: MessageTone = MessageTone.NEUTRAL,
        val actionLabel: String? = null,
        val galleryUriString: String? = null,
    ) : StudioEditorEvent

    data class LaunchIntent(val intent: Intent) : StudioEditorEvent
}

data class StudioEditorUiState(
    val wallpaper: Wallpaper? = null,
    val originalInfo: OriginalImageInfo? = null,
    val isLoadingOriginal: Boolean = true,
    val loadError: String? = null,
    val params: WallpaperEditParams = WallpaperEditParams(),
    val showSetSheet: Boolean = false,
    val isProcessing: Boolean = false,
    val processingLabel: String? = null,
    val applyingTarget: WallpaperTarget? = null,
)

class StudioEditorViewModel(
    private val wallpaperId: String,
    private val editedCacheDir: File,
    private val wallpaperRepository: WallpaperRepository,
    private val originalImageCache: OriginalImageCache,
    private val applyWallpaperUseCase: ApplyWallpaperUseCase,
    private val downloadWallpaperUseCase: DownloadWallpaperUseCase,
    private val shareWallpaperUseCase: ShareWallpaperUseCase,
    private val wallpaperFeedback: WallpaperFeedback,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioEditorUiState())
    val uiState: StateFlow<StudioEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudioEditorEvent>()
    val events: SharedFlow<StudioEditorEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val wallpaper = wallpaperRepository.getWallpaperById(wallpaperId)
            if (wallpaper == null) {
                _uiState.update {
                    it.copy(isLoadingOriginal = false, loadError = "Wallpaper not found.")
                }
                return@launch
            }
            _uiState.update { it.copy(wallpaper = wallpaper) }

            originalImageCache.getOrDownload(wallpaper)
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(originalInfo = info, isLoadingOriginal = false, loadError = null)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingOriginal = false,
                            loadError = err.message ?: "Failed to load original image.",
                        )
                    }
                }
        }
    }

    fun updateBrightness(value: Float) {
        _uiState.update { it.copy(params = it.params.copy(brightness = value.coerceIn(-1f, 1f))) }
    }

    fun updateContrast(value: Float) {
        _uiState.update { it.copy(params = it.params.copy(contrast = value.coerceIn(0.5f, 2f))) }
    }

    fun updateSaturation(value: Float) {
        _uiState.update { it.copy(params = it.params.copy(saturation = value.coerceIn(0f, 2f))) }
    }

    fun selectEffect(effect: OpticalEffect) {
        _uiState.update { it.copy(params = it.params.copy(effect = effect)) }
    }

    fun updateEffectIntensity(value: Float) {
        _uiState.update { it.copy(params = it.params.copy(effectIntensity = value.coerceIn(0f, 1f))) }
    }

    fun updateFraming(zoom: Float, panX: Float, panY: Float) {
        _uiState.update {
            it.copy(
                params = it.params.copy(
                    zoom = zoom.coerceIn(1f, 4f),
                    panX = panX.coerceIn(-1f, 1f),
                    panY = panY.coerceIn(-1f, 1f),
                )
            )
        }
    }

    fun resetEdits() {
        _uiState.update { it.copy(params = WallpaperEditParams()) }
    }

    fun openSetSheet() {
        if (_uiState.value.originalInfo == null) return
        _uiState.update { it.copy(showSetSheet = true) }
    }

    fun dismissSetSheet() {
        if (!_uiState.value.isProcessing) {
            _uiState.update { it.copy(showSetSheet = false) }
        }
    }

    fun applyEdited(target: WallpaperTarget) {
        val info = _uiState.value.originalInfo ?: return
        val params = _uiState.value.params
        if (_uiState.value.isProcessing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingLabel = "Rendering...",
                    applyingTarget = target,
                )
            }

            val fileResult = if (params.isModified) {
                val outFile = buildTempOutputFile(info.mimeType)
                WallpaperEditorRenderer.renderToFile(info.file, outFile, params, info.mimeType)
            } else {
                Result.success(info.file)
            }

            fileResult
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isProcessing = false, processingLabel = null, applyingTarget = null)
                    }
                    _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Failed to render edits.", MessageTone.ERROR))
                }
                .onSuccess { readyFile ->
                    applyWallpaperUseCase(readyFile, target)
                        .onSuccess {
                            _uiState.update {
                                it.copy(
                                    isProcessing = false,
                                    processingLabel = null,
                                    applyingTarget = null,
                                    showSetSheet = false,
                                )
                            }
                            _events.emit(StudioEditorEvent.ShowMessage("Edited wallpaper set on ${target.label}!", MessageTone.SUCCESS))
                            _uiState.value.wallpaper?.let { wallpaperFeedback.onSetManually(it) }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(isProcessing = false, processingLabel = null, applyingTarget = null)
                            }
                            _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Failed to apply wallpaper.", MessageTone.ERROR))
                        }
                }
        }
    }

    fun downloadEdited() {
        val info = _uiState.value.originalInfo ?: return
        val wallpaper = _uiState.value.wallpaper ?: return
        val params = _uiState.value.params
        if (_uiState.value.isProcessing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingLabel = "Saving...") }
            val fileResult = if (params.isModified) {
                val outFile = buildTempOutputFile(info.mimeType)
                WallpaperEditorRenderer.renderToFile(info.file, outFile, params, info.mimeType)
            } else {
                Result.success(info.file)
            }

            fileResult
                .onFailure { err ->
                    _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                    _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Failed to render edits.", MessageTone.ERROR))
                }
                .onSuccess { readyFile ->
                    val suffix = if (params.isModified) "${wallpaper.id}_edit" else wallpaper.id
                    downloadWallpaperUseCase(readyFile, suffix, info.mimeType)
                        .onSuccess { savedUri ->
                            _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                            viewModelScope.launch { wallpaperFeedback.onDownloaded(wallpaper) }
                            _events.emit(
                                StudioEditorEvent.ShowMessage(
                                    message = "Saved to Pictures/AlbumWalls",
                                    tone = MessageTone.SUCCESS,
                                    actionLabel = "Open",
                                    galleryUriString = savedUri,
                                )
                            )
                        }
                        .onFailure { err ->
                            _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                            _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Download failed.", MessageTone.ERROR))
                        }
                }
        }
    }

    fun shareEdited() = exportTo(
        prepare = shareWallpaperUseCase::invoke,
        onLaunched = { wallpaperFeedback.onShared(it) },
    )

    fun setEditedWithAnotherApp() = exportTo(
        prepare = shareWallpaperUseCase::setWithAnotherApp,
        onLaunched = { wallpaper ->
            _uiState.update { it.copy(showSetSheet = false) }
            wallpaperFeedback.onSetManually(wallpaper)
        },
    )

    private fun exportTo(
        prepare: suspend (File, String, String) -> Result<Intent>,
        onLaunched: suspend (Wallpaper) -> Unit,
    ) {
        val info = _uiState.value.originalInfo ?: return
        val wallpaper = _uiState.value.wallpaper ?: return
        val params = _uiState.value.params
        if (_uiState.value.isProcessing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingLabel = "Preparing...") }
            val fileResult = if (params.isModified) {
                val outFile = buildTempOutputFile(info.mimeType)
                WallpaperEditorRenderer.renderToFile(info.file, outFile, params, info.mimeType)
            } else {
                Result.success(info.file)
            }

            fileResult
                .onFailure { err ->
                    _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                    _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Failed to render edits.", MessageTone.ERROR))
                }
                .onSuccess { readyFile ->
                    val suffix = if (params.isModified) "${wallpaper.id}_edit" else wallpaper.id
                    prepare(readyFile, suffix, info.mimeType)
                        .onSuccess { intent ->
                            _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                            _events.emit(StudioEditorEvent.LaunchIntent(intent))
                            onLaunched(wallpaper)
                        }
                        .onFailure { err ->
                            _uiState.update { it.copy(isProcessing = false, processingLabel = null) }
                            _events.emit(StudioEditorEvent.ShowMessage(err.message ?: "Share failed.", MessageTone.ERROR))
                        }
                }
        }
    }

    private fun buildTempOutputFile(mimeType: String): File {
        if (!editedCacheDir.exists()) editedCacheDir.mkdirs()
        // Keep only latest 3 rendered files to stay lean on storage
        editedCacheDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(2)
            ?.forEach { it.delete() }
        val ext = when (mimeType.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        return File(editedCacheDir, "ariwall_edit_${System.currentTimeMillis()}.$ext")
    }

    class Factory(
        private val wallpaperId: String,
        private val editedCacheDir: File,
        private val wallpaperRepository: WallpaperRepository,
        private val originalImageCache: OriginalImageCache,
        private val applyWallpaperUseCase: ApplyWallpaperUseCase,
        private val downloadWallpaperUseCase: DownloadWallpaperUseCase,
        private val shareWallpaperUseCase: ShareWallpaperUseCase,
    private val wallpaperFeedback: WallpaperFeedback,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioEditorViewModel(
                wallpaperId = wallpaperId,
                editedCacheDir = editedCacheDir,
                wallpaperRepository = wallpaperRepository,
                originalImageCache = originalImageCache,
                applyWallpaperUseCase = applyWallpaperUseCase,
                downloadWallpaperUseCase = downloadWallpaperUseCase,
                shareWallpaperUseCase = shareWallpaperUseCase,
                wallpaperFeedback = wallpaperFeedback,
            ) as T
        }
    }
}
