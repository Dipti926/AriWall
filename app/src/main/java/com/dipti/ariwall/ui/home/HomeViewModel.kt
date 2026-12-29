package com.dipti.ariwall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.sync.ForegroundAutoSyncController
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
    val isSearchExpanded: Boolean = false,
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
    private val preferencesRepository: UserPreferencesRepository,
    private val foregroundAutoSyncController: ForegroundAutoSyncController,
    private val getWallpapersUseCase: GetWallpapersUseCase,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val debouncedSearchQuery = searchQuery.debounce(150L)
    private val isSearchExpanded = MutableStateFlow(false)
    private val selectedResolutionFilter = MutableStateFlow(ResolutionFilter.ALL)
    private val sortRecentFirst = MutableStateFlow(false)
    private val isManualRefreshing = MutableStateFlow(false)
    private val isInitialLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val enabledAlbums = wallpaperRepository.observeAlbums()
        .map { list -> list.filter { it.isEnabled } }

    private val selectedAlbumIdFlow = preferencesRepository.settingsFlow
        .map { it.selectedSourceAlbumId }

    private val isRefreshingFlow = combine(
        isManualRefreshing,
        foregroundAutoSyncController.state,
    ) { manual, autoState ->
        manual || autoState.isAutoSyncing
    }

    private val queryFlow = combine(
        debouncedSearchQuery,
        selectedAlbumIdFlow,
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
        selectedAlbumIdFlow,
        selectedResolutionFilter,
        sortRecentFirst,
        isRefreshingFlow,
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
        val validAlbumId = controls.selectedAlbumId?.takeIf { selected ->
            albums.any { it.id == selected }
        }
        HomeUiState(
            wallpapers = filtered,
            albums = albums,
            totalCount = totalCount,
            searchQuery = controls.searchQuery,
            isSearchExpanded = isSearchExpanded.value || controls.searchQuery.isNotEmpty(),
            selectedAlbumId = validAlbumId,
            selectedResolutionFilter = controls.selectedResolutionFilter,
            sortRecentFirst = controls.sortRecentFirst,
            isRefreshing = controls.isRefreshing,
            isInitialLoading = initialLoading && totalCount == 0,
            errorMessage = errorMessage.value,
        )
    }.combine(isSearchExpanded) { state, expanded ->
        state.copy(isSearchExpanded = expanded || state.searchQuery.isNotEmpty())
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
            val cached = wallpaperRepository.observeEnabledWallpapers().first()
            if (cached.isNotEmpty()) {
                isInitialLoading.value = false
            } else {
                // Wait for the foreground auto-sync controller to finish its initial sync
                foregroundAutoSyncController.state.first { !it.isAutoSyncing && it.lastAutoSyncedAtMs != null }
                isInitialLoading.value = false
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleSearchExpanded() {
        val next = !isSearchExpanded.value
        isSearchExpanded.value = next
        if (!next) {
            searchQuery.value = ""
        }
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    fun selectAlbum(albumId: String?) {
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

    fun refreshAllAlbums() {
        if (isManualRefreshing.value) return
        viewModelScope.launch {
            isManualRefreshing.value = true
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
            isManualRefreshing.value = false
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
        private val preferencesRepository: UserPreferencesRepository,
        private val foregroundAutoSyncController: ForegroundAutoSyncController,
        private val getWallpapersUseCase: GetWallpapersUseCase,
        private val syncAlbumUseCase: SyncAlbumUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                wallpaperRepository = wallpaperRepository,
                preferencesRepository = preferencesRepository,
                foregroundAutoSyncController = foregroundAutoSyncController,
                getWallpapersUseCase = getWallpapersUseCase,
                syncAlbumUseCase = syncAlbumUseCase,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
            ) as T
        }
    }
}
