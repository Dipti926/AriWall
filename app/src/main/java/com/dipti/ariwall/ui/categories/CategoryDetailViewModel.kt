package com.dipti.ariwall.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryDetailUiState(
    val category: WallpaperCategory,
    val wallpapers: List<Wallpaper> = emptyList(),
    val albums: List<WallpaperAlbum> = emptyList(),
    val selectedAlbumId: String? = null,
    val searchQuery: String = "",
    val selectedResolutionFilter: ResolutionFilter = ResolutionFilter.ALL,
    val sortRecentFirst: Boolean = false,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedAlbumId != null ||
            selectedResolutionFilter != ResolutionFilter.ALL
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class CategoryDetailViewModel(
    private val category: WallpaperCategory,
    private val wallpaperRepository: WallpaperRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val getWallpapersUseCase: GetWallpapersUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val debouncedSearchQuery = searchQuery.debounce(150L)
    private val selectedResolutionFilter = MutableStateFlow(ResolutionFilter.ALL)
    private val sortRecentFirst = MutableStateFlow(false)

    private val enabledAlbums = wallpaperRepository.observeAlbums()
        .map { list -> list.filter { it.isEnabled } }

    private val selectedAlbumIdFlow = preferencesRepository.settingsFlow
        .map { it.selectedSourceAlbumId }

    private val queryFlow = combine(
        debouncedSearchQuery,
        selectedAlbumIdFlow,
        selectedResolutionFilter,
        sortRecentFirst,
    ) { search, albumId, resolution, recentFirst ->
        WallpaperQuery(
            searchQuery = search,
            albumId = albumId,
            category = category,
            resolutionFilter = resolution,
            sortRecentFirst = recentFirst,
            portraitFirst = category != WallpaperCategory.WIDESCREEN,
        )
    }

    private val wallpapersFlow = queryFlow.flatMapLatest { query ->
        getWallpapersUseCase(query)
    }

    val uiState: StateFlow<CategoryDetailUiState> = combine(
        wallpapersFlow,
        enabledAlbums,
        selectedAlbumIdFlow,
        searchQuery,
        selectedResolutionFilter,
    ) { wallpapers, albums, persistedAlbumId, query, resolution ->
        val validAlbumId = persistedAlbumId?.takeIf { id -> albums.any { it.id == id } }
        CategoryDetailUiState(
            category = category,
            wallpapers = wallpapers,
            albums = albums,
            selectedAlbumId = validAlbumId,
            searchQuery = query,
            selectedResolutionFilter = resolution,
            sortRecentFirst = sortRecentFirst.value,
        )
    }.combine(sortRecentFirst) { state, recentFirst ->
        state.copy(sortRecentFirst = recentFirst)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoryDetailUiState(category = category),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    fun selectSource(albumId: String?) {
        viewModelScope.launch {
            preferencesRepository.updateSelectedSourceAlbumId(albumId)
        }
    }

    fun selectResolutionFilter(filter: ResolutionFilter) {
        selectedResolutionFilter.value = filter
    }

    fun toggleSortRecent() {
        sortRecentFirst.value = !sortRecentFirst.value
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedResolutionFilter.value = ResolutionFilter.ALL
        viewModelScope.launch {
            preferencesRepository.updateSelectedSourceAlbumId(null)
        }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            toggleFavoriteUseCase(id)
        }
    }

    fun onExpiredLink(httpCode: Int) {
        viewModelScope.launch {
            wallpaperRepository.refreshIfLinkExpired(httpCode)
        }
    }

    class Factory(
        private val category: WallpaperCategory,
        private val wallpaperRepository: WallpaperRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val getWallpapersUseCase: GetWallpapersUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CategoryDetailViewModel(
                category = category,
                wallpaperRepository = wallpaperRepository,
                preferencesRepository = preferencesRepository,
                getWallpapersUseCase = getWallpapersUseCase,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
            ) as T
        }
    }
}
