package com.dipti.ariwall.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import com.dipti.ariwall.data.sync.ForegroundSyncEvent
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.ui.components.AlbumFilterRow
import com.dipti.ariwall.ui.components.ExpressiveTopBar
import com.dipti.ariwall.ui.components.InteractiveSearchModal
import com.dipti.ariwall.ui.components.ResolutionFilterRow
import com.dipti.ariwall.ui.components.SearchTriggerPill
import com.dipti.ariwall.ui.components.ShimmerPlaceholder
import com.dipti.ariwall.ui.components.SourceSwitcherPill
import com.dipti.ariwall.ui.components.WallpaperCard
import com.dipti.ariwall.ui.components.rememberAdaptiveColumnCount
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    autoSyncEvents: SharedFlow<ForegroundSyncEvent>,
    thumbnailImageLoader: ImageLoader,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearchExpanded: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectAlbum: (String?) -> Unit,
    onSelectResolutionFilter: (ResolutionFilter) -> Unit,
    onToggleSortRecent: () -> Unit,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onWallpaperClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onExpiredLink: (Int) -> Unit,
    onThumbnailCached: (Wallpaper, String?) -> Unit,
    onDismissError: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val gridState = rememberLazyStaggeredGridState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(autoSyncEvents) {
        autoSyncEvents.collect { event ->
            when (event) {
                is ForegroundSyncEvent.NewWallpapersFound -> {
                    val noun = if (event.count == 1) "wallpaper" else "wallpapers"
                    snackbarHostState.showSnackbar(
                        message = "Synced • ${event.count} new $noun added",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val countBadge = when {
        uiState.totalCount == 0 -> null
        uiState.hasActiveFilters -> "${uiState.wallpapers.size} / ${uiState.totalCount}"
        else -> "${uiState.totalCount}"
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 92.dp),
            )
        },
        topBar = {
            ExpressiveTopBar(
                title = "AriWall",
                countLabel = countBadge,
                scrollBehavior = scrollBehavior,
                isSyncing = uiState.isRefreshing,
                onRefreshClick = onRefresh,
                sortRecentFirst = uiState.sortRecentFirst,
                onToggleSortClick = onToggleSortRecent,
                isSearchActive = uiState.isSearchExpanded,
                onSearchToggleClick = onToggleSearchExpanded,
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val columns = rememberAdaptiveColumnCount()
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 4.dp,
                    bottom = 116.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
            ) {
                item(span = StaggeredGridItemSpan.FullLine, key = "search-bar") {
                    SearchTriggerPill(
                        query = uiState.searchQuery,
                        onClick = onToggleSearchExpanded,
                        onClearClick = onClearSearch,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                    )
                }

                if (uiState.albums.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine, key = "source-switcher-row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SourceSwitcherPill(
                                albums = uiState.albums,
                                selectedAlbumId = uiState.selectedAlbumId,
                                onSelectAlbum = onSelectAlbum,
                            )
                            AlbumFilterRow(
                                albums = uiState.albums,
                                selectedAlbumId = uiState.selectedAlbumId,
                                onSelectAlbum = onSelectAlbum,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item(span = StaggeredGridItemSpan.FullLine, key = "resolution-filter-row") {
                    ResolutionFilterRow(
                        selectedFilter = uiState.selectedResolutionFilter,
                        onFilterSelected = onSelectResolutionFilter,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }

                item(span = StaggeredGridItemSpan.FullLine, key = "error-banner") {
                    AnimatedVisibility(
                        visible = !uiState.errorMessage.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        uiState.errorMessage?.let { msg ->
                            ErrorBannerCard(
                                message = msg,
                                onRetry = onRefresh,
                                onDismiss = onDismissError,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                when {
                    uiState.isInitialLoading -> {
                        val skeletonRatios = listOf(0.55f, 0.72f, 0.65f, 0.52f, 0.75f, 0.58f)
                        items(skeletonRatios.size, key = { "skeleton-$it" }) { idx ->
                            ShimmerPlaceholder(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(skeletonRatios[idx])
                                    .clip(RoundedCornerShape(24.dp)),
                            )
                        }
                    }

                    uiState.wallpapers.isEmpty() -> {
                        item(span = StaggeredGridItemSpan.FullLine, key = "empty-state") {
                            EmptyAlbumState(
                                hasCachedTotal = uiState.totalCount > 0,
                                hasActiveFilters = uiState.hasActiveFilters,
                                searchQuery = uiState.searchQuery,
                                onRefresh = onRefresh,
                                onResetFilters = onResetFilters,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp, horizontal = 24.dp),
                            )
                        }
                    }

                    else -> {
                        items(
                            items = uiState.wallpapers,
                            key = { it.id },
                        ) { wallpaper ->
                            WallpaperCard(
                                wallpaper = wallpaper,
                                imageLoader = thumbnailImageLoader,
                                isFastScrolling = gridState.isScrollInProgress,
                                onClick = { onWallpaperClick(wallpaper.id) },
                                onToggleFavorite = { onToggleFavorite(wallpaper.id) },
                                onExpiredLink = onExpiredLink,
                                onThumbnailCached = { key -> onThumbnailCached(wallpaper, key) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isSearchExpanded) {
        InteractiveSearchModal(
            query = uiState.searchQuery,
            results = uiState.wallpapers,
            albums = uiState.albums,
            selectedAlbumId = uiState.selectedAlbumId,
            selectedResolutionFilter = uiState.selectedResolutionFilter,
            thumbnailImageLoader = thumbnailImageLoader,
            onQueryChange = onSearchQueryChange,
            onClearQuery = onClearSearch,
            onSelectAlbum = onSelectAlbum,
            onSelectResolutionFilter = onSelectResolutionFilter,
            onWallpaperClick = onWallpaperClick,
            onToggleFavorite = onToggleFavorite,
            onExpiredLink = onExpiredLink,
            onDismiss = onToggleSearchExpanded,
        )
    }
}

@Composable
private fun ErrorBannerCard(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRetry,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry sync",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyAlbumState(
    hasCachedTotal: Boolean,
    hasActiveFilters: Boolean,
    searchQuery: String,
    onRefresh: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (hasActiveFilters) Icons.Rounded.SearchOff else Icons.Rounded.Wallpaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (hasCachedTotal || hasActiveFilters) {
                "No matching wallpapers"
            } else {
                "Ready to sync your albums"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                searchQuery.isNotBlank() ->
                    "No wallpapers matched \"$searchQuery\". Try keywords like AMOLED, 4K, QHD, portrait, or an album name."
                hasActiveFilters ->
                    "Try switching sources or resolution chips to view more wallpapers."
                else ->
                    "Pull down or tap refresh to sync your shared Google Photos albums."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))
        if (hasActiveFilters) {
            Button(
                onClick = onResetFilters,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "Reset Filters")
            }
        } else {
            Button(
                onClick = onRefresh,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "Refresh All Albums")
            }
        }
    }
}
