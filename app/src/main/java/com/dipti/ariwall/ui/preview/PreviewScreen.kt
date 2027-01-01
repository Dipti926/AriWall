package com.dipti.ariwall.ui.preview

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.dipti.ariwall.ui.glass.GlassIconButton
import com.dipti.ariwall.ui.glass.GlassSnackbarHost
import com.dipti.ariwall.ui.glass.GlassWeight
import com.dipti.ariwall.ui.glass.LocalGlassBackdrop
import com.dipti.ariwall.ui.glass.glass
import com.dipti.ariwall.ui.theme.Motion
import com.dipti.ariwall.ui.theme.OverlayClip
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun PreviewScreen(
    uiState: PreviewUiState,
    events: SharedFlow<PreviewEvent>,
    thumbnailImageLoader: ImageLoader,
    originalImageLoader: ImageLoader,
    onBackClick: () -> Unit,
    onSetWallpaperClick: () -> Unit,
    onSelectTarget: (com.dipti.ariwall.domain.model.WallpaperTarget) -> Unit,
    onUseAnotherApp: () -> Unit,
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

    val scope = rememberCoroutineScope()
    val backdrop = rememberHazeState()
    val dismissThreshold = with(LocalDensity.current) { 120.dp.toPx() }
    var dismissDrag by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val dismissProgress = (abs(dismissDrag) / (dismissThreshold * 2.5f)).coerceIn(0f, 1f)

    fun clampOffset(value: Offset, forScale: Float): Offset {
        val maxX = ((forScale - 1f) * viewportSize.width) / 2f
        val maxY = ((forScale - 1f) * viewportSize.height) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    fun animateZoom(targetScale: Float, targetOffset: Offset) {
        settleJob?.cancel()
        val startScale = scale
        val startOffset = offset
        settleJob = scope.launch {
            animate(0f, 1f, animationSpec = Motion.glide()) { progress, _ ->
                scale = lerp(startScale, targetScale, progress).coerceAtLeast(0.8f)
                offset = lerp(startOffset, targetOffset, progress)
            }
        }
    }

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
                    when (event.tone) {
                        MessageTone.SUCCESS -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        MessageTone.ERROR -> haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        MessageTone.NEUTRAL -> Unit
                    }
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

                is PreviewEvent.LaunchIntent -> {
                    runCatching { context.startActivity(event.intent) }
                }
            }
        }
    }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        settleJob?.cancel()
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        offset = if (nextScale > 1f) clampOffset(offset + panChange * nextScale, nextScale) else Offset.Zero
    }

    // At normal size a vertical swipe puts the wallpaper away; once zoomed in, dragging pans instead.
    val dismissState = rememberDraggableState { delta ->
        val wasArmed = abs(dismissDrag) > dismissThreshold
        dismissDrag += delta
        if (!wasArmed && abs(dismissDrag) > dismissThreshold) {
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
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
                boundsTransform = { _, _ -> Motion.sharedBounds },
                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(24.dp)),
            )
        }
    } else {
        Modifier
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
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
                        onDoubleTap = { tap ->
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            if (scale > 1.2f) {
                                animateZoom(1f, Offset.Zero)
                            } else {
                                // Zoom towards the tapped spot rather than the middle of the screen.
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val target = (center - tap) * (DOUBLE_TAP_ZOOM - 1f)
                                animateZoom(DOUBLE_TAP_ZOOM, clampOffset(target, DOUBLE_TAP_ZOOM))
                            }
                        },
                    )
                }
                .draggable(
                    state = dismissState,
                    orientation = Orientation.Vertical,
                    enabled = scale <= 1.01f,
                    onDragStopped = { velocity ->
                        if (abs(dismissDrag) > dismissThreshold || abs(velocity) > DISMISS_VELOCITY) {
                            onBackClick()
                        } else {
                            animate(dismissDrag, 0f, velocity, Motion.glide()) { value, _ -> dismissDrag = value }
                        }
                    },
                )
                .transformable(state = transformableState, canPan = { scale > 1.01f }),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(backdrop),
            ) {
                if (wallpaper != null) {
                    val thumbnailRequest = remember(wallpaper.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(wallpaper.thumbnailUrl)
                            .build()
                    }

                    // Soft glow of the picture's own colours around images that do not fill the screen.
                    // Blur needs Android 12; an unblurred copy would only be distracting, so skip it there.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        AsyncImage(
                            model = thumbnailRequest,
                            imageLoader = thumbnailImageLoader,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.5f * (1f - dismissProgress),
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(56.dp),
                        )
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
                                val shrink = 1f - dismissProgress * 0.18f
                                scaleX = scale * shrink
                                scaleY = scale * shrink
                                translationX = offset.x
                                translationY = offset.y + dismissDrag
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
                                    val shrink = 1f - dismissProgress * 0.18f
                                    scaleX = scale * shrink
                                    scaleY = scale * shrink
                                    translationX = offset.x
                                    translationY = offset.y + dismissDrag
                                }
                                .then(sharedElementModifier),
                        )
                    }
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
                                        Color.Black.copy(alpha = 0.42f),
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
                                        Color.Black.copy(alpha = 0.46f),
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
                run {
                    Box(
                        modifier = Modifier
                            .glass(CircleShape, GlassWeight.THIN)
                            .padding(18.dp),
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
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBackClick,
                        size = 46.dp,
                        tint = Color.White,
                    )

                    AnimatedVisibility(
                        visible = uiState.originalInfo != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        uiState.originalInfo?.let { info ->
                            Text(
                                text = info.resolutionAndSizeLabel(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier
                                    .glass(RoundedCornerShape(50), GlassWeight.THIN)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            )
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
                Text(
                    text = "Photo by $author on $sourceLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier
                        .glass(RoundedCornerShape(50), GlassWeight.THIN)
                        .clickable(enabled = !targetUrl.isNullOrBlank()) {
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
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
                    animationSpec = Motion.pop(),
                    label = "previewFavScale",
                )
                val favColor by animateColorAsState(
                    targetValue = if (isFavorite) MaterialTheme.colorScheme.tertiary else Color.White,
                    label = "previewFavColor",
                )

                Box(modifier = Modifier.glass(RoundedCornerShape(50))) {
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

                        GlassIconButton(
                            blur = false,
                            size = 46.dp,
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Edit in Studio",
                            enabled = uiState.originalInfo != null,
                            tint = Color.White,
                            onClick = onEditClick,
                        )

                        GlassIconButton(
                            blur = false,
                            size = 46.dp,
                            icon = Icons.Rounded.Download,
                            contentDescription = "Download original",
                            isBusy = uiState.isDownloading,
                            enabled = uiState.originalInfo != null,
                            tint = Color.White,
                            onClick = onDownloadClick,
                        )

                        GlassIconButton(
                            blur = false,
                            size = 46.dp,
                            icon = Icons.Rounded.Share,
                            contentDescription = "Share original",
                            isBusy = uiState.isSharing,
                            enabled = uiState.originalInfo != null,
                            tint = Color.White,
                            onClick = onShareClick,
                        )

                        GlassIconButton(
                            blur = false,
                            size = 46.dp,
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                            tint = favColor,
                            haptic = if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.Confirm,
                            modifier = Modifier.graphicsLayer {
                                scaleX = favScale
                                scaleY = favScale
                            },
                            onClick = onFavoriteClick,
                        )
                    }
                }
            }

            // Snackbar positioned above floating action bar
            GlassSnackbarHost(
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
                onUseAnotherApp = onUseAnotherApp,
                onDismiss = onDismissSetSheet,
            )
        }
    }
}

private const val DOUBLE_TAP_ZOOM = 2.5f
private const val DISMISS_VELOCITY = 2_200f
