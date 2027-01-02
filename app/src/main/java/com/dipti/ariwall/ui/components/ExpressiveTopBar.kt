package com.dipti.ariwall.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.ui.glass.GlassIconButton
import com.dipti.ariwall.ui.glass.GlassInputScale
import com.dipti.ariwall.ui.glass.GlassWeight
import com.dipti.ariwall.ui.glass.frosted
import com.dipti.ariwall.ui.glass.glassStyle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/**
 * Large title bar that turns into blurred glass as content scrolls beneath it. On devices
 * without blur support the bar becomes nearly opaque instead, so the title stays readable.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalHazeApi::class)
@Composable
fun ExpressiveTopBar(
    title: String,
    countLabel: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    backdrop: HazeState,
    isSyncing: Boolean = false,
    onRefreshClick: (() -> Unit)? = null,
    sortRecentFirst: Boolean = false,
    onToggleSortClick: (() -> Unit)? = null,
    isSearchActive: Boolean = false,
    onSearchToggleClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    LargeTopAppBar(
        modifier = Modifier.hazeEffect(state = backdrop, style = glassStyle(GlassWeight.REGULAR)) {
            alpha = scrollBehavior.state.collapsedFraction
            inputScale = GlassInputScale
        },
        navigationIcon = {
            if (onBackClick != null) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBackClick,
                    blur = false,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                )
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!countLabel.isNullOrBlank()) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        modifier = Modifier
                            .frosted(RoundedCornerShape(50), tint = MaterialTheme.colorScheme.secondary, strength = 1.6f)
                            .padding(horizontal = 11.dp, vertical = 4.dp),
                    )
                }
            }
        },
        actions = {
            trailingContent?.invoke()
            if (onSearchToggleClick != null) {
                GlassIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search wallpapers",
                    onClick = onSearchToggleClick,
                    isActive = isSearchActive,
                    blur = false,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (onToggleSortClick != null) {
                GlassIconButton(
                    icon = if (sortRecentFirst) Icons.Rounded.Schedule else Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = if (sortRecentFirst) "Sorted by newest" else "Sort by newest",
                    onClick = onToggleSortClick,
                    isActive = sortRecentFirst,
                    blur = false,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (onRefreshClick != null) {
                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh all albums",
                    onClick = onRefreshClick,
                    isBusy = isSyncing,
                    blur = false,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
        ),
        scrollBehavior = scrollBehavior,
    )
}
