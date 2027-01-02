package com.dipti.ariwall.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.dipti.ariwall.domain.model.CategorySummary
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.ui.components.ExpressiveTopBar
import com.dipti.ariwall.ui.components.SourceSwitcherPill
import com.dipti.ariwall.ui.glass.FrostedIcon
import com.dipti.ariwall.ui.glass.GlassStroke
import com.dipti.ariwall.ui.glass.photoBadge
import com.dipti.ariwall.ui.glass.springPress
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    thumbnailImageLoader: ImageLoader,
    onSelectSource: (String?) -> Unit,
    onCategoryClick: (WallpaperCategory) -> Unit,
    onThumbnailCached: (Wallpaper, String?) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val backdrop = rememberHazeState()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveTopBar(
                title = "Categories",
                countLabel = if (uiState.categories.isNotEmpty()) "${uiState.categories.size} groups" else null,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                trailingContent = if (uiState.albums.isNotEmpty()) {
                    {
                        SourceSwitcherPill(
                            albums = uiState.albums,
                            selectedAlbumId = uiState.selectedAlbumId,
                            onSelectAlbum = onSelectSource,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                } else null,
            )
        },
    ) { innerPadding ->
        if (uiState.categories.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 88.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                FrostedIcon(Icons.Rounded.Category)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No categories yet",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sync your albums in Explore or Settings to browse curated categories automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(backdrop),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = 116.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = uiState.categories,
                    key = { _, item -> item.category.id },
                    span = { index, _ ->
                        if (index == 0 && uiState.categories.size % 2 == 1) {
                            GridItemSpan(2)
                        } else {
                            GridItemSpan(1)
                        }
                    },
                ) { index, summary ->
                    val isHero = index == 0 && uiState.categories.size % 2 == 1
                    CategoryCard(
                        summary = summary,
                        isHero = isHero,
                        thumbnailImageLoader = thumbnailImageLoader,
                        onClick = { onCategoryClick(summary.category) },
                        onThumbnailCached = { cacheKey ->
                            onThumbnailCached(summary.previewWallpaper, cacheKey)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    summary: CategorySummary,
    isHero: Boolean,
    thumbnailImageLoader: ImageLoader,
    onClick: () -> Unit,
    onThumbnailCached: (String?) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val shape = RoundedCornerShape(28.dp)
    val imageRequest = remember(summary.previewWallpaper.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(summary.previewWallpaper.thumbnailUrl)
            .allowHardware(true)
            .crossfade(220)
            .build()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (isHero) 1.75f else 0.94f)
            .springPress(interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onClick()
                },
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = GlassStroke,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageRequest,
                imageLoader = thumbnailImageLoader,
                contentDescription = summary.category.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success) {
                        onThumbnailCached(state.result.diskCacheKey)
                    }
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.36f),
                                Color.Black.copy(alpha = 0.84f),
                            )
                        )
                    ),
            )

            Text(
                text = "${summary.count}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .photoBadge(RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = summary.category.title,
                        style = if (isHero) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = summary.category.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = if (isHero) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
