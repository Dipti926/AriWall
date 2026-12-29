package com.dipti.ariwall.ui.categories

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.ui.components.ExpressiveTopBar
import com.dipti.ariwall.ui.components.InteractiveSearchModal
import com.dipti.ariwall.ui.components.ResolutionFilterRow
import com.dipti.ariwall.ui.components.SearchTriggerPill
import com.dipti.ariwall.ui.components.SourceSwitcherPill
import com.dipti.ariwall.ui.components.WallpaperCard
import com.dipti.ariwall.ui.components.rememberAdaptiveColumnCount

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun CategoryDetailScreen(
    uiState: CategoryDetailUiState,
    thumbnailImageLoader: ImageLoader,
    onBackClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSource: (String?) -> Unit,
    onSelectResolutionFilter: (ResolutionFilter) -> Unit,
    onToggleSortRecent: () -> Unit,
    onResetFilters: () -> Unit,
    onWallpaperClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onExpiredLink: (Int) -> Unit,
    onThumbnailCached: (Wallpaper, String?) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val gridState = rememberLazyStaggeredGridState()
    val columns = rememberAdaptiveColumnCount()
    var showSearchModal by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveTopBar(
                title = uiState.category.title,
                countLabel = "${uiState.wallpapers.size}",
                scrollBehavior = scrollBehavior,
                onBackClick = onBackClick,
                sortRecentFirst = uiState.sortRecentFirst,
                onToggleSortClick = onToggleSortRecent,
            )
        },
    ) { innerPadding ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 4.dp,
                bottom = 36.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            item(span = StaggeredGridItemSpan.FullLine, key = "category-search") {
                SearchTriggerPill(
                    query = uiState.searchQuery,
                    placeholder = "Search in ${uiState.category.title}...",
                    onClick = { showSearchModal = true },
                    onClearClick = onClearSearch,
                )
            }

            if (uiState.albums.isNotEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine, key = "category-source") {
                    SourceSwitcherPill(
                        albums = uiState.albums,
                        selectedAlbumId = uiState.selectedAlbumId,
                        onSelectAlbum = onSelectSource,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            item(span = StaggeredGridItemSpan.FullLine, key = "category-resolution") {
                ResolutionFilterRow(
                    selectedFilter = uiState.selectedResolutionFilter,
                    onFilterSelected = onSelectResolutionFilter,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            if (uiState.wallpapers.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine, key = "category-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.size(68.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No matching wallpapers",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Try adjusting your source, search term, or resolution filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (uiState.hasActiveFilters) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterAltOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            } else {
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

    if (showSearchModal) {
        InteractiveSearchModal(
            query = uiState.searchQuery,
            results = uiState.wallpapers,
            albums = uiState.albums,
            selectedAlbumId = uiState.selectedAlbumId,
            selectedResolutionFilter = uiState.selectedResolutionFilter,
            thumbnailImageLoader = thumbnailImageLoader,
            onQueryChange = onSearchQueryChange,
            onClearQuery = onClearSearch,
            onSelectAlbum = onSelectSource,
            onSelectResolutionFilter = onSelectResolutionFilter,
            onWallpaperClick = onWallpaperClick,
            onToggleFavorite = onToggleFavorite,
            onExpiredLink = onExpiredLink,
            onDismiss = { showSearchModal = false },
        )
    }
}
