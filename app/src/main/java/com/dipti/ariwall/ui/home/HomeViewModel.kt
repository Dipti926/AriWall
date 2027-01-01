package com.dipti.ariwall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.remote.UnifiedWallpaperPagingSource
import com.dipti.ariwall.data.remote.UnifiedWallpaperRepository
import com.dipti.ariwall.data.sync.ForegroundAutoSyncController
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val wallpapers: List<Wallpaper> = emptyList(),
    val albums: List<WallpaperAlbum> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val enabledSourceIds: Set<String> = WallpaperSource.defaultEnabledIds(),
    val selectedSource: WallpaperSource? = null,
    val fourKOnly: Boolean = false,
    val orientationMode: OrientationMode = OrientationMode.ALL,
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val selectedAlbumId: String? = null,
    val selectedResolutionFilter: ResolutionFilter = ResolutionFilter.ALL,
    val sortRecentFirst: Boolean = false,
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = false,
    val sourceWarnings: List<String> = emptyList(),
    val errorMessage: String? = null,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedSource != null ||
            fourKOnly ||
            orientationMode != OrientationMode.ALL ||
            selectedAlbumId != null ||
            selectedResolutionFilter != ResolutionFilter.ALL
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class HomeViewModel(
    private val wallpaperRepository: WallpaperRepository,
    private val unifiedWallpaperRepository: UnifiedWallpaperRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val foregroundAutoSyncController: ForegroundAutoSyncController,
    private val getWallpapersUseCase: GetWallpapersUseCase,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val debouncedSearchQuery = searchQuery.debounce(180L)
    private val isSearchExpanded = MutableStateFlow(false)
    private val selectedSource = MutableStateFlow<WallpaperSource?>(null)
    private val fourKOnly = MutableStateFlow(false)
    private val orientationMode = MutableStateFlow(OrientationMode.ALL)
    private val selectedResolutionFilter = MutableStateFlow(ResolutionFilter.ALL)
    private val sortRecentFirst = MutableStateFlow(false)
    private val isManualRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val refreshTick = MutableStateFlow(0L)
    private var handledRefreshTick = 0L

    private val enabledAlbums = wallpaperRepository.observeAlbums()
        .map { list -> list.filter { it.isEnabled } }

    private val selectedAlbumIdFlow = preferencesRepository.settingsFlow
        .map { it.selectedSourceAlbumId }

    private val enabledSourceIdsFlow = preferencesRepository.settingsFlow
        .map { it.enabledSourceIds }

    private val favoriteIdsFlow = wallpaperRepository.observeFavorites()
        .map { list -> list.map { it.id }.toSet() }

    private val sourceFilterFlow: Flow<SourceQueryFilter> = combine(
        selectedSource,
        debouncedSearchQuery,
        fourKOnly,
        orientationMode,
        combine(
            refreshTick,
            enabledSourceIdsFlow.distinctUntilChanged(),
            selectedAlbumIdFlow.distinctUntilChanged(),
            sortRecentFirst,
        ) { tick, _, albumId, recentFirst -> Triple(tick, albumId, recentFirst) },
    ) { source, query, fourK, orientation, (tick, albumId, recentFirst) ->
        // A refresh applies to the one feed it was requested for, not to every later filter change.
        val isNewRefresh = tick > handledRefreshTick
        handledRefreshTick = tick
        SourceQueryFilter(
            selectedSource = source,
            searchQuery = query,
            fourKOnly = fourK,
            orientation = orientation,
            // The album switcher is only on screen while browsing Google Photos.
            albumId = albumId.takeIf { source == WallpaperSource.GOOGLE_PHOTOS },
            sortRecentFirst = recentFirst,
            forceRefresh = isNewRefresh,
        )
    }

    val pagedWallpapers: Flow<PagingData<Wallpaper>> = sourceFilterFlow
        .flatMapLatest { filter ->
            Pager(
                config = PagingConfig(
                    pageSize = 30,
                    prefetchDistance = 8,
                    initialLoadSize = 30,
                    enablePlaceholders = false,
                ),
                pagingSourceFactory = {
                    UnifiedWallpaperPagingSource(
                        unifiedRepository = unifiedWallpaperRepository,
                        filter = filter,
                    )
                },
            ).flow
        }
        .cachedIn(viewModelScope)

    private val isRefreshingFlow = combine(
        isManualRefreshing,
        foregroundAutoSyncController.state,
    ) { manual, autoState ->
        manual || autoState.isAutoSyncing
    }

    // Searching several thousand stored wallpapers is only worth doing while the search is open.
    private val searchWallpapersFlow = isSearchExpanded.flatMapLatest { expanded ->
        if (expanded) searchResultsFlow() else flowOf(emptyList())
    }

    private fun searchResultsFlow(): Flow<List<Wallpaper>> = combine(
        wallpaperRepository.observeWallpapers(),
        debouncedSearchQuery,
        selectedAlbumIdFlow,
        selectedResolutionFilter,
        sortRecentFirst,
    ) { allCached, search, albumId, resolution, recentFirst ->
        GetWallpapersUseCase.filterAndSearch(
            wallpapers = allCached,
            query = WallpaperQuery(
                searchQuery = search,
                albumId = albumId,
                resolutionFilter = resolution,
                sortRecentFirst = recentFirst,
                portraitFirst = true,
            ),
        )
    }.flowOn(Dispatchers.Default)

    private val totalCountFlow = wallpaperRepository.observeTotalCount()

    private val filterSnapshotFlow = combine(
        selectedSource,
        fourKOnly,
        orientationMode,
        enabledSourceIdsFlow,
        favoriteIdsFlow,
    ) { source, fourK, orientation, enabledSources, favIds ->
        FilterSnapshot(source, fourK, orientation, enabledSources, favIds)
    }

    private val controlSnapshotFlow = combine(
        searchQuery,
        selectedAlbumIdFlow,
        selectedResolutionFilter,
        sortRecentFirst,
        isRefreshingFlow,
    ) { query, albumId, resolution, recentFirst, refreshing ->
        ControlSnapshot(query, albumId, resolution, recentFirst, refreshing)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        searchWallpapersFlow,
        enabledAlbums,
        totalCountFlow,
        filterSnapshotFlow,
        controlSnapshotFlow,
    ) { cachedResults, albums, totalCount, filters, controls ->
        val validAlbumId = controls.selectedAlbumId?.takeIf { selected ->
            albums.any { it.id == selected }
        }
        HomeUiState(
            wallpapers = cachedResults,
            albums = albums,
            favoriteIds = filters.favoriteIds,
            enabledSourceIds = filters.enabledSourceIds,
            selectedSource = filters.selectedSource,
            fourKOnly = filters.fourKOnly,
            orientationMode = filters.orientationMode,
            totalCount = totalCount,
            searchQuery = controls.searchQuery,
            isSearchExpanded = isSearchExpanded.value,
            selectedAlbumId = validAlbumId,
            selectedResolutionFilter = controls.selectedResolutionFilter,
            sortRecentFirst = controls.sortRecentFirst,
            isRefreshing = controls.isRefreshing,
            sourceWarnings = unifiedWallpaperRepository.sourceWarnings.value,
            errorMessage = errorMessage.value,
        )
    }.combine(isSearchExpanded) { state, expanded ->
        state.copy(isSearchExpanded = expanded)
    }.combine(unifiedWallpaperRepository.sourceWarnings) { state, warnings ->
        state.copy(sourceWarnings = warnings)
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
        }
    }

    fun selectSource(source: WallpaperSource?) {
        selectedSource.value = source
    }

    fun toggleFourKOnly() {
        fourKOnly.value = !fourKOnly.value
        selectedResolutionFilter.value = if (fourKOnly.value) ResolutionFilter.UHD_4K else ResolutionFilter.ALL
    }

    fun selectOrientationMode(mode: OrientationMode) {
        orientationMode.value = mode
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleSearchExpanded() {
        isSearchExpanded.value = !isSearchExpanded.value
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
        fourKOnly.value = filter == ResolutionFilter.UHD_4K
    }

    fun toggleSortRecent() {
        sortRecentFirst.value = !sortRecentFirst.value
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedSource.value = null
        fourKOnly.value = false
        orientationMode.value = OrientationMode.ALL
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
            if (selectedSource.value == null || selectedSource.value == WallpaperSource.GOOGLE_PHOTOS) {
                runCatching { syncAlbumUseCase() }
            }
            refreshTick.value = System.currentTimeMillis()
            isManualRefreshing.value = false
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

    private data class FilterSnapshot(
        val selectedSource: WallpaperSource?,
        val fourKOnly: Boolean,
        val orientationMode: OrientationMode,
        val enabledSourceIds: Set<String>,
        val favoriteIds: Set<String>,
    )

    private data class ControlSnapshot(
        val searchQuery: String,
        val selectedAlbumId: String?,
        val selectedResolutionFilter: ResolutionFilter,
        val sortRecentFirst: Boolean,
        val isRefreshing: Boolean,
    )

    class Factory(
        private val wallpaperRepository: WallpaperRepository,
        private val unifiedWallpaperRepository: UnifiedWallpaperRepository,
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
                unifiedWallpaperRepository = unifiedWallpaperRepository,
                preferencesRepository = preferencesRepository,
                foregroundAutoSyncController = foregroundAutoSyncController,
                getWallpapersUseCase = getWallpapersUseCase,
                syncAlbumUseCase = syncAlbumUseCase,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
            ) as T
        }
    }
}
