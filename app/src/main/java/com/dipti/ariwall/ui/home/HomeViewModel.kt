package com.dipti.ariwall.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.SyncAlbumUseCase
import com.dipti.ariwall.domain.usecase.ToggleFavoriteUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val wallpapers: List<Wallpaper> = emptyList(),
    val totalCount: Int = 0,
    val selectedFilter: WallpaperFilter = WallpaperFilter.ALL,
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val wallpaperRepository: WallpaperRepository,
    private val getWallpapersUseCase: GetWallpapersUseCase,
    private val syncAlbumUseCase: SyncAlbumUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(WallpaperFilter.ALL)
    private val isRefreshing = MutableStateFlow(false)
    private val isInitialLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val filteredWallpapers = selectedFilter.flatMapLatest { filter ->
        getWallpapersUseCase(filter)
    }

    private val totalCountFlow = wallpaperRepository.observeWallpapers()

    val uiState: StateFlow<HomeUiState> = combine(
        filteredWallpapers,
        totalCountFlow,
        selectedFilter,
        isRefreshing,
        isInitialLoading,
    ) { filtered, allItems, filter, refreshing, initialLoading ->
        HomeUiState(
            wallpapers = filtered,
            totalCount = allItems.size,
            selectedFilter = filter,
            isRefreshing = refreshing,
            isInitialLoading = initialLoading && allItems.isEmpty(),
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
            val cached = wallpaperRepository.observeWallpapers().first()
            if (cached.isEmpty()) {
                refreshAlbum()
            } else {
                isInitialLoading.value = false
            }
        }
    }

    fun selectFilter(filter: WallpaperFilter) {
        selectedFilter.value = filter
    }

    fun refreshAlbum() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            syncAlbumUseCase()
                .onFailure { error ->
                    errorMessage.value = error.message ?: "Unable to sync album right now."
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
