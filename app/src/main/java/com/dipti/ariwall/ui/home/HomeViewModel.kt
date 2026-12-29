package com.dipti.ariwall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val wallpapers: List<Wallpaper> = emptyList(),
    val albums: List<WallpaperAlbum> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val selectedAlbumId: String? = null,
    val selectedResolutionFilter: ResolutionFilter = ResolutionFilter.ALL,
    val sortRecentFirst: Boolean = false,
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedAlbumId != null ||
            selectedResolutionFilter != ResolutionFilter.ALL
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class HomeViewModel(
    private val wallpaperRepository: WallpaperRepository,
    private val getWallpapersUseCase: GetWallpapersUseCase,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val debouncedSearchQuery = searchQuery.debounce(150L)
    private val selectedAlbumId = MutableStateFlow<String?>(null)
    private val selectedResolutionFilter = MutableStateFlow(ResolutionFilter.ALL)
    private val sortRecentFirst = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val isInitialLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val enabledAlbums = wallpaperRepository.observeAlbums()
        .map { list -> list.filter { it.isEnabled } }

    private val queryFlow = combine(
        debouncedSearchQuery,
        selectedAlbumId,
        selectedResolutionFilter,
        sortRecentFirst,
    ) { search, albumId, resolution, recentFirst ->
        WallpaperQuery(
            searchQuery = search,
            albumId = albumId,
            resolutionFilter = resolution,
            sortRecentFirst = recentFirst,
        )
    }

    private val filteredWallpapers = queryFlow.flatMapLatest { query ->
        getWallpapersUseCase(query)
    }

    private val totalCountFlow = wallpaperRepository.observeEnabledWallpapers()
        .map { items -> items.distinctBy { it.baseUrl }.size }

    private val controlStateFlow = combine(
        searchQuery,
        selectedAlbumId,
        selectedResolutionFilter,
        sortRecentFirst,
        isRefreshing,
    ) { query, albumId, resolution, recentFirst, refreshing ->
        ControlSnapshot(query, albumId, resolution, recentFirst, refreshing)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        filteredWallpapers,
        enabledAlbums,
        totalCountFlow,
        controlStateFlow,
        isInitialLoading,
    ) { filtered, albums, totalCount, controls, initialLoading ->
        // Reset album filter automatically if the selected album was disabled/removed
        val validAlbumId = controls.selectedAlbumId?.takeIf { selected ->
            albums.any { it.id == selected }
        }
        HomeUiState(
            wallpapers = filtered,
            albums = albums,
            totalCount = totalCount,
            searchQuery = controls.searchQuery,
            selectedAlbumId = validAlbumId,
            selectedResolutionFilter = controls.selectedResolutionFilter,
            sortRecentFirst = controls.sortRecentFirst,
            isRefreshing = controls.isRefreshing,
            isInitialLoading = initialLoading && totalCount == 0,
            errorMessage = errorMessage.value,
        )
    }.combine(errorMessage) { state, error ->
        state.copy(errorMessage = error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            wallpaperRepository.ensureDefaultAlbumsSeeded()
            val allAlbums = wallpaperRepository.observeAlbums().first()
            val cached = wallpaperRepository.observeEnabledWallpapers().first()
            val hasUnsyncedEnabledAlbum = allAlbums.any { it.isEnabled && it.lastSyncedAtMs == null }

            if (cached.isEmpty() || hasUnsyncedEnabledAlbum) {
                if (cached.isNotEmpty()) {
                    isInitialLoading.value = false
                }
                refreshAllAlbums()
            } else {
                isInitialLoading.value = false
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    fun selectAlbum(albumId: String?) {
        selectedAlbumId.value = albumId
    }

    fun selectResolutionFilter(filter: ResolutionFilter) {
        selectedResolutionFilter.value = filter
    }

    fun toggleSortRecent() {
        sortRecentFirst.value = !sortRecentFirst.value
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedAlbumId.value = null
        selectedResolutionFilter.value = ResolutionFilter.ALL
    }

    fun refreshAllAlbums() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            val result = syncAlbumUseCase()
            if (result.totalAlbumsAttempted == 0) {
                errorMessage.value = "All albums are disabled. Enable at least one album in Settings."
            } else if (result.failedAlbums.isNotEmpty()) {
                val failedNames = result.failedAlbums.joinToString(", ") { it.first }
                errorMessage.value = if (result.succeededAlbums > 0) {
                    "Updated ${result.succeededAlbums}/${result.totalAlbumsAttempted} albums. Failed: $failedNames"
                } else {
                    "Unable to sync albums: $failedNames"
                }
            }
            isRefreshing.value = false
            isInitialLoading.value = false
        }
    }

    fun onExpiredLink(httpCode: Int) {
        viewModelScope.launch {
            val refreshed = wallpaperRepository.refreshIfLinkExpired(httpCode)
            if (refreshed) {
                errorMessage.value = null
            }
        }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            toggleFavoriteUseCase(id)
        }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    private data class ControlSnapshot(
        val searchQuery: String,
        val selectedAlbumId: String?,
        val selectedResolutionFilter: ResolutionFilter,
        val sortRecentFirst: Boolean,
        val isRefreshing: Boolean,
    )

    class Factory(
        private val wallpaperRepository: WallpaperRepository,
        private val getWallpapersUseCase: GetWallpapersUseCase,
        private val syncAlbumUseCase: SyncAlbumUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                wallpaperRepository = wallpaperRepository,
                getWallpapersUseCase = getWallpapersUseCase,
                syncAlbumUseCase = syncAlbumUseCase,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
            ) as T
        }
    }
}
