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
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.ImageLoader
import com.dipti.ariwall.data.sync.ForegroundSyncEvent
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.ui.components.AlbumFilterRow
import com.dipti.ariwall.ui.components.ExpressiveTopBar
import com.dipti.ariwall.ui.components.InteractiveSearchModal
import com.dipti.ariwall.ui.components.SearchTriggerPill
import com.dipti.ariwall.ui.components.ShimmerPlaceholder
import com.dipti.ariwall.ui.components.SourceSelectorChipRow
import com.dipti.ariwall.ui.components.SourceSwitcherPill
import com.dipti.ariwall.ui.components.WallpaperCard
import com.dipti.ariwall.ui.components.rememberAdaptiveColumnCount
import com.dipti.ariwall.ui.glass.FrostedIcon
import com.dipti.ariwall.ui.glass.FrostedPanel
import com.dipti.ariwall.ui.glass.GlassSnackbarHost
import com.dipti.ariwall.ui.theme.Motion
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    pagedWallpapersFlow: Flow<PagingData<Wallpaper>>,
    autoSyncEvents: SharedFlow<ForegroundSyncEvent>,
    thumbnailImageLoader: ImageLoader,
    onSelectSource: (WallpaperSource?) -> Unit,
    onToggleFourK: () -> Unit,
    onSelectOrientation: (OrientationMode) -> Unit,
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
    val backdrop = rememberHazeState()
    val gridState = rememberLazyStaggeredGridState()
    val snackbarHostState = remember { SnackbarHostState() }
    val pagingItems = pagedWallpapersFlow.collectAsLazyPagingItems()
    val isPagingInitialLoading = pagingItems.loadState.refresh is LoadState.Loading && pagingItems.itemCount == 0
    val isPagingRefreshing = uiState.isRefreshing || (pagingItems.loadState.refresh is LoadState.Loading && pagingItems.itemCount > 0)

    // Tick once when the pull is far enough to refresh, so it can be felt without looking.
    val pullState = rememberPullToRefreshState()
    val haptics = LocalHapticFeedback.current
    val isPullArmed by remember { derivedStateOf { pullState.distanceFraction >= 1f } }
    LaunchedEffect(isPullArmed) {
        if (isPullArmed && !isPagingRefreshing) {
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }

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
        uiState.selectedSource != null -> uiState.selectedSource.shortLabel
        uiState.totalCount > 0 -> "${uiState.totalCount}"
        else -> null
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = {
            GlassSnackbarHost(
                hostState = snackbarHostState,
                backdrop = backdrop,
                modifier = Modifier.padding(bottom = 92.dp),
            )
        },
        topBar = {
            ExpressiveTopBar(
                title = "AriWall",
                countLabel = countBadge,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                isSyncing = isPagingRefreshing,
                onRefreshClick = {
                    onRefresh()
                    pagingItems.refresh()
                },
                sortRecentFirst = uiState.sortRecentFirst,
                onToggleSortClick = onToggleSortRecent,
                isSearchActive = uiState.isSearchExpanded,
                onSearchToggleClick = onToggleSearchExpanded,
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isPagingRefreshing,
            onRefresh = {
                onRefresh()
                pagingItems.refresh()
            },
            modifier = Modifier.fillMaxSize(),
            state = pullState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = isPagingRefreshing,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = innerPadding.calculateTopPadding()),
                )
            },
        ) {
            val columns = rememberAdaptiveColumnCount()
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(backdrop),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = 116.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
            ) {
                item(span = StaggeredGridItemSpan.FullLine, key = "search-bar") {
                    SearchTriggerPill(
                        query = uiState.searchQuery,
                        placeholder = "Search all sources, 4K, AMOLED, mood...",
                        onClick = onToggleSearchExpanded,
                        onClearClick = onClearSearch,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                    )
                }

                item(span = StaggeredGridItemSpan.FullLine, key = "source-chips") {
                    SourceSelectorChipRow(
                        selectedSource = uiState.selectedSource,
                        enabledSourceIds = uiState.enabledSourceIds,
                        fourKOnly = uiState.fourKOnly,
                        orientationMode = uiState.orientationMode,
                        onSelectSource = onSelectSource,
                        onToggleFourK = onToggleFourK,
                        onSelectOrientation = onSelectOrientation,
                    )
                }

                // Show Google Photos album switcher when specifically viewing Google Photos
                if (uiState.selectedSource == WallpaperSource.GOOGLE_PHOTOS && uiState.albums.isNotEmpty()) {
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

                // Non-blocking warning banner when one or more sources fail or need an API key
                if (uiState.sourceWarnings.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine, key = "source-warnings-banner") {
                        SourceWarningBanner(
                            message = uiState.sourceWarnings.joinToString(" • "),
                            onRetry = { pagingItems.retry() },
                        )
                    }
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
                                onRetry = {
                                    onRefresh()
                                    pagingItems.refresh()
                                },
                                onDismiss = onDismissError,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                when {
                    isPagingInitialLoading -> {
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

                    pagingItems.loadState.refresh is LoadState.Error && pagingItems.itemCount == 0 -> {
                        val err = (pagingItems.loadState.refresh as LoadState.Error).error
                        item(span = StaggeredGridItemSpan.FullLine, key = "paging-error") {
                            EmptyAlbumState(
                                hasCachedTotal = false,
                                hasActiveFilters = uiState.hasActiveFilters,
                                searchQuery = err.message ?: uiState.searchQuery,
                                onRefresh = { pagingItems.retry() },
                                onResetFilters = onResetFilters,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp, horizontal = 24.dp),
                            )
                        }
                    }

                    pagingItems.itemCount == 0 -> {
                        item(span = StaggeredGridItemSpan.FullLine, key = "empty-state") {
                            EmptyAlbumState(
                                hasCachedTotal = uiState.totalCount > 0,
                                hasActiveFilters = uiState.hasActiveFilters,
                                searchQuery = uiState.searchQuery,
                                onRefresh = { pagingItems.refresh() },
                                onResetFilters = onResetFilters,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp, horizontal = 24.dp),
                            )
                        }
                    }

                    else -> {
                        items(
                            count = pagingItems.itemCount,
                            key = { index -> pagingItems.peek(index)?.id ?: "item-$index" },
                        ) { index ->
                            val raw = pagingItems[index] ?: return@items
                            val wallpaper = if (raw.id in uiState.favoriteIds) {
                                raw.copy(isFavorite = true)
                            } else {
                                raw.copy(isFavorite = false)
                            }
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
                                modifier = Modifier.animateItem(placementSpec = Motion.screen),
                            )
                        }

                        if (pagingItems.loadState.append is LoadState.Loading) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "append-loader") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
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
private fun SourceWarningBanner(
    message: String,
    onRetry: () -> Unit,
) {
    FrostedPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRetry,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry failed sources",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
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
        FrostedIcon(if (hasActiveFilters) Icons.Rounded.SearchOff else Icons.Rounded.Wallpaper)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (hasCachedTotal || hasActiveFilters) {
                "No matching wallpapers"
            } else {
                "Ready to explore"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                searchQuery.isNotBlank() ->
                    "No wallpapers matched \"$searchQuery\". Try switching sources or clearing filters."
                hasActiveFilters ->
                    "Try switching sources or resolution chips to view more wallpapers."
                else ->
                    "Pull down or tap refresh to fetch wallpapers from your enabled sources."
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
                Text(text = "Refresh Feed")
            }
        }
    }
}
