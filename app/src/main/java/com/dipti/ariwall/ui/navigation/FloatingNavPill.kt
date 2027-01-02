package com.dipti.ariwall.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.ui.glass.frosted
import com.dipti.ariwall.ui.glass.glass
import com.dipti.ariwall.ui.glass.springPress
import com.dipti.ariwall.ui.theme.Motion
import kotlin.math.roundToInt

enum class AriWallTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        route = "home",
        label = "Explore",
        selectedIcon = Icons.Rounded.Wallpaper,
        unselectedIcon = Icons.Outlined.Wallpaper,
    ),
    CATEGORIES(
        route = "categories",
        label = "Categories",
        selectedIcon = Icons.Rounded.Category,
        unselectedIcon = Icons.Outlined.Category,
    ),
    FAVORITES(
        route = "favorites",
        label = "Favorites",
        selectedIcon = Icons.Rounded.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
    ),
    SETTINGS(
        route = "settings",
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

@Composable
fun FloatingNavPill(
    currentRoute: String?,
    favoritesCount: Int,
    onSelectTab: (AriWallTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pillShape = RoundedCornerShape(50)
    val tabBounds = remember { mutableStateMapOf<AriWallTab, Rect>() }

    // The highlight is one shape that travels between tabs and stretches to fit each of them.
    val selectedBounds = AriWallTab.entries.firstOrNull { it.route == currentRoute }?.let { tabBounds[it] }
    val highlight by animateRectAsState(
        targetValue = selectedBounds ?: Rect.Zero,
        animationSpec = Motion.glide(),
        label = "navHighlight",
    )

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .shadow(elevation = 18.dp, shape = pillShape, clip = false, spotColor = Color.Black)
                .glass(pillShape)
                .padding(6.dp),
        ) {
            if (selectedBounds != null) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(highlight.left.roundToInt(), highlight.top.roundToInt()) }
                        .size(
                            width = with(density) { highlight.width.coerceAtLeast(0f).toDp() },
                            height = with(density) { highlight.height.coerceAtLeast(0f).toDp() },
                        )
                        .frosted(pillShape, tint = MaterialTheme.colorScheme.primary, strength = 3.2f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AriWallTab.entries.forEach { tab ->
                    val isSelected = currentRoute == tab.route
                    val interactionSource = remember { MutableInteractionSource() }
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        },
                        label = "navContent",
                    )

                    Row(
                        modifier = Modifier
                            .onPlaced { tabBounds[tab] = it.boundsInParent() }
                            .springPress(interactionSource, pressedScale = 0.9f)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        onSelectTab(tab)
                                    }
                                },
                            )
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(21.dp),
                            )
                            if (tab == AriWallTab.FAVORITES && favoritesCount > 0 && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.tertiary),
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn() + expandHorizontally(Motion.glide()),
                            exit = fadeOut() + shrinkHorizontally(Motion.glide()),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(start = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
