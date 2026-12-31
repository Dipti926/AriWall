package com.dipti.ariwall.ui.preview

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PreviewScreen(
    uiState: PreviewUiState,
    events: SharedFlow<PreviewEvent>,
    thumbnailImageLoader: ImageLoader,
    originalImageLoader: ImageLoader,
    onBackClick: () -> Unit,
    onSetWallpaperClick: () -> Unit,
    onSelectTarget: (com.dipti.ariwall.domain.model.WallpaperTarget) -> Unit,
    onDismissSetSheet: () -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onEditClick: () -> Unit,
    onRetryOriginal: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var chromeVisible by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    // Synchronize Android system bars with chrome visibility and restore on exit
    DisposableEffect(chromeVisible, view) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is PreviewEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed && event.galleryUriString != null) {
                        val openIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(event.galleryUriString), "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(openIntent) }
                    }
                }

                is PreviewEvent.LaunchShareIntent -> {
                    runCatching { context.startActivity(event.intent) }
                }
            }
        }
    }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        if (nextScale > 1f) {
            val maxX = ((nextScale - 1f) * viewportSize.width) / 2f
            val maxY = ((nextScale - 1f) * viewportSize.height) / 2f
            offset = Offset(
                x = (offset.x + panChange.x * nextScale).coerceIn(-maxX, maxX),
                y = (offset.y + panChange.y * nextScale).coerceIn(-maxY, maxY),
            )
        } else {
            offset = Offset.Zero
        }
    }

    val wallpaper = uiState.wallpaper
    val sharedElementModifier = if (
        wallpaper != null && sharedTransitionScope != null && animatedVisibilityScope != null
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "wallpaper-${wallpaper.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        chromeVisible = !chromeVisible
                    },
                    onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .transformable(state = transformableState),
    ) {
        if (wallpaper != null) {
            val thumbnailRequest = remember(wallpaper.thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(wallpaper.thumbnailUrl)
                    .build()
            }

            // Instant cached thumbnail underlay while =s0 downloads
            AsyncImage(
                model = thumbnailRequest,
                imageLoader = thumbnailImageLoader,
                contentDescription = "Wallpaper preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .then(if (uiState.originalInfo == null) sharedElementModifier else Modifier),
            )

            // Full-resolution =s0 display capped at 4096px to guarantee zero OpenGL texture crashes
            uiState.originalInfo?.let { info ->
                val originalRequest = remember(info.file.absolutePath) {
                    ImageRequest.Builder(context)
                        .data(info.file)
                        .size(Size(4096, 4096))
                        .build()
                }
                AsyncImage(
                    model = originalRequest,
                    imageLoader = originalImageLoader,
                    contentDescription = "Full resolution wallpaper",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                        .then(sharedElementModifier),
                )
            }
        }

        // Subtle edge scrims when chrome is visible
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f),
                                )
                            )
                        ),
                )
            }
        }

        // Center-bottom loading ring while =s0 downloads
        AnimatedVisibility(
            visible = uiState.isLoadingOriginal,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.58f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier.padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val progress = uiState.downloadProgress
                    if (progress != null && progress > 0f) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(38.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.18f),
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(38.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Error pill with retry if original image download failed
        AnimatedVisibility(
            visible = uiState.loadError != null && !uiState.isLoadingOriginal && chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                onClick = onRetryOriginal,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = uiState.loadError ?: "Tap to retry full-res download",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        // Top floating chrome: Back button + resolution/size pill
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBackClick()
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = uiState.originalInfo != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.originalInfo?.let { info ->
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Black.copy(alpha = 0.58f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        ) {
                            Text(
                                text = info.resolutionAndSizeLabel(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Author Attribution Pill (Unsplash / Pexels)
        AnimatedVisibility(
            visible = chromeVisible && !wallpaper?.authorName.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 20.dp, end = 20.dp),
        ) {
            val author = wallpaper?.authorName.orEmpty()
            val sourceLabel = wallpaper?.source?.shortLabel.orEmpty()
            val targetUrl = wallpaper?.authorUrl
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.64f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                onClick = {
                    if (!targetUrl.isNullOrBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                        }
                    }
                },
            ) {
                Text(
                    text = "Photo by $author on $sourceLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Bottom floating Expressive Action Bar
        AnimatedVisibility(
            visible = chromeVisible && wallpaper != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            val isFavorite = wallpaper?.isFavorite == true
            val favScale by animateFloatAsState(
                targetValue = if (isFavorite) 1.15f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "previewFavScale",
            )
            val favColor by animateColorAsState(
                targetValue = if (isFavorite) MaterialTheme.colorScheme.tertiary else Color.White,
                label = "previewFavColor",
            )

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                tonalElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetWallpaperClick()
                        },
                        enabled = uiState.originalInfo != null && !uiState.isApplying,
                        shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Set",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }

                    ActionCircleButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "Edit in Studio",
                        isBusy = false,
                        enabled = uiState.originalInfo != null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onEditClick()
                        },
                    )

                    ActionCircleButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = "Download original",
                        isBusy = uiState.isDownloading,
                        enabled = uiState.originalInfo != null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDownloadClick()
                        },
                    )

                    ActionCircleButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share original",
                        isBusy = uiState.isSharing,
                        enabled = uiState.originalInfo != null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShareClick()
                        },
                    )

                    ActionCircleButton(
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                        iconTint = favColor,
                        isBusy = false,
                        enabled = true,
                        modifier = Modifier.graphicsLayer {
                            scaleX = favScale
                            scaleY = favScale
                        },
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFavoriteClick()
                        },
                    )
                }
            }
        }

        // Snackbar positioned above floating action bar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 16.dp, end = 16.dp),
        )
    }

    if (uiState.showSetSheet) {
        SetWallpaperSheet(
            isApplying = uiState.isApplying,
            applyingTarget = uiState.applyingTarget,
            onSelectTarget = onSelectTarget,
            onDismiss = onDismissSetSheet,
        )
    }
}

@Composable
private fun ActionCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
) {
    Surface(
        modifier = modifier.size(46.dp),
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.12f else 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        onClick = { if (enabled && !isBusy) onClick() },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = iconTint.copy(alpha = if (enabled) 1f else 0.4f),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}
