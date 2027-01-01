package com.dipti.ariwall.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.domain.model.CategorySummary
import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val categories: List<CategorySummary> = emptyList(),
    val albums: List<WallpaperAlbum> = emptyList(),
    val selectedAlbumId: String? = null,
    val totalWallpapers: Int = 0,
)

class CategoriesViewModel(
    private val wallpaperRepository: WallpaperRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val enabledAlbums = wallpaperRepository.observeAlbums()
        .map { list -> list.filter { it.isEnabled } }

    private val selectedAlbumIdFlow = preferencesRepository.settingsFlow
        .map { it.selectedSourceAlbumId }

    val uiState: StateFlow<CategoriesUiState> = combine(
        wallpaperRepository.observeWallpapers(),
        enabledAlbums,
        selectedAlbumIdFlow,
    ) { allWallpapers, albums, persistedAlbumId ->
        val validAlbumId = persistedAlbumId?.takeIf { id -> albums.any { it.id == id } }
        val deduplicated = allWallpapers.distinctBy { it.baseUrl }
        val scoped = if (validAlbumId != null) {
            deduplicated.filter { it.albumId == validAlbumId }
        } else {
            deduplicated
        }

        val byCategory = HashMap<WallpaperCategory, MutableList<Wallpaper>>()
        PhoneFit.rank(scoped).forEach { wallpaper ->
            wallpaper.categories.forEach { byCategory.getOrPut(it) { mutableListOf() }.add(wallpaper) }
        }

        val usedPreviewIds = mutableSetOf<String>()
        val summaries = WallpaperCategory.entries.mapNotNull { category ->
            val matching = byCategory[category].orEmpty()
            if (matching.isEmpty()) {
                null
            } else {
                val preview = matching.firstOrNull { it.id !in usedPreviewIds } ?: matching.first()
                usedPreviewIds.add(preview.id)
                CategorySummary(
                    category = category,
                    count = matching.size,
                    previewWallpaper = preview,
                )
            }
        }

        CategoriesUiState(
            categories = summaries,
            albums = albums,
            selectedAlbumId = validAlbumId,
            totalWallpapers = scoped.size,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState(),
    )

    fun selectSource(albumId: String?) {
        viewModelScope.launch {
            preferencesRepository.updateSelectedSourceAlbumId(albumId)
        }
    }

    class Factory(
        private val wallpaperRepository: WallpaperRepository,
        private val preferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CategoriesViewModel(
                wallpaperRepository = wallpaperRepository,
                preferencesRepository = preferencesRepository,
            ) as T
        }
    }
}
