package com.dipti.ariwall.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.network.HttpException
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.dipti.ariwall.domain.model.Wallpaper

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WallpaperCard(
    wallpaper: Wallpaper,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onExpiredLink: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isFastScrolling: Boolean = false,
    onThumbnailCached: ((String?) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "cardScale",
    )

    val favScale by animateFloatAsState(
        targetValue = if (wallpaper.isFavorite) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "favScale",
    )

    val favTint by animateColorAsState(
        targetValue = if (wallpaper.isFavorite) {
            MaterialTheme.colorScheme.tertiary
        } else {
            Color.White.copy(alpha = 0.92f)
        },
        label = "favTint",
    )

    var imageState by remember(wallpaper.thumbnailUrl) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    val cardShape = RoundedCornerShape(24.dp)

    val imageModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "wallpaper-${wallpaper.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }

    val imageRequest = remember(wallpaper.thumbnailUrl, isFastScrolling) {
        ImageRequest.Builder(context)
            .data(wallpaper.thumbnailUrl)
            .allowHardware(true)
            .crossfade(if (isFastScrolling) 0 else 220)
            .build()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        ),
        tonalElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(wallpaper.aspectRatio),
        ) {
            if (imageState is AsyncImagePainter.State.Loading || imageState is AsyncImagePainter.State.Empty) {
                if (isFastScrolling) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    )
                } else {
                    ShimmerPlaceholder(modifier = Modifier.fillMaxSize())
                }
            }

            AsyncImage(
                model = imageRequest,
                imageLoader = imageLoader,
                contentDescription = wallpaper.title.ifBlank { "Wallpaper" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(imageModifier),
                onState = { state ->
                    imageState = state
                    when (state) {
                        is AsyncImagePainter.State.Success -> {
                            onThumbnailCached?.invoke(state.result.diskCacheKey)
                        }
                        is AsyncImagePainter.State.Error -> {
                            val error = state.result.throwable
                            if (error is HttpException) {
                                val code = error.response.code
                                if (code == 403 || code == 404) {
                                    onExpiredLink(code)
                                }
                            }
                        }
                        else -> Unit
                    }
                },
            )

            if (imageState is AsyncImagePainter.State.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = "Failed to load thumbnail",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            val badgeLabel = wallpaper.effectiveResolutionLabel
            if (badgeLabel.isNotBlank()) {
                val shortBadge = when (badgeLabel) {
                    "2K / QHD" -> "2K"
                    else -> badgeLabel
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = Color.White.copy(alpha = 0.20f),
                    ),
                ) {
                    Text(
                        text = shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f),
                            )
                        )
                    ),
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = favScale
                        scaleY = favScale
                    },
                shape = CircleShape,
                color = if (wallpaper.isFavorite) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.90f)
                } else {
                    Color.Black.copy(alpha = 0.48f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (wallpaper.isFavorite) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                    } else {
                        Color.White.copy(alpha = 0.2f)
                    },
                ),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleFavorite()
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (wallpaper.isFavorite) {
                            Icons.Rounded.Favorite
                        } else {
                            Icons.Rounded.FavoriteBorder
                        },
                        contentDescription = if (wallpaper.isFavorite) {
                            "Remove from favorites"
                        } else {
                            "Add to favorites"
                        },
                        tint = favTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
