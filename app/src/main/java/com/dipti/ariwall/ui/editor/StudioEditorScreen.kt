package com.dipti.ariwall.ui.editor

import android.content.Intent
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.ui.preview.SetWallpaperSheet
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

@Composable
fun StudioEditorScreen(
    uiState: StudioEditorUiState,
    events: SharedFlow<StudioEditorEvent>,
    originalImageLoader: ImageLoader,
    onBackClick: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onSelectEffect: (OpticalEffect) -> Unit,
    onEffectIntensityChange: (Float) -> Unit,
    onFramingChange: (Float, Float, Float) -> Unit,
    onResetClick: () -> Unit,
    onOpenSetSheet: () -> Unit,
    onDismissSetSheet: () -> Unit,
    onApplyTarget: (WallpaperTarget) -> Unit,
    onDownloadClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var chromeVisible by remember { mutableStateOf(true) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Color, 1 = Effects
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val params = uiState.params

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is StudioEditorEvent.ShowMessage -> {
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
                is StudioEditorEvent.LaunchShareIntent -> {
                    runCatching { context.startActivity(event.intent) }
                }
            }
        }
    }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextZoom = (params.zoom * zoomChange).coerceIn(1f, 4f)
        if (nextZoom <= 1.01f) {
            onFramingChange(1f, 0f, 0f)
        } else {
            val maxX = ((nextZoom - 1f) * viewportSize.width / 2f).coerceAtLeast(1f)
            val maxY = ((nextZoom - 1f) * viewportSize.height / 2f).coerceAtLeast(1f)
            val nextPanX = (params.panX + panChange.x * nextZoom / maxX).coerceIn(-1f, 1f)
            val nextPanY = (params.panY + panChange.y * nextZoom / maxY).coerceIn(-1f, 1f)
            onFramingChange(nextZoom, nextPanX, nextPanY)
        }
    }

    // Hardware-accelerated live ColorMatrix filter
    val composeColorFilter = remember(params.brightness, params.contrast, params.saturation, isComparingOriginal) {
        if (isComparingOriginal) {
            null
        } else {
            ColorFilter.colorMatrix(ColorMatrix(params.toAndroidColorMatrix().array))
        }
    }

    // Hardware-accelerated RenderEffect / AGSL RuntimeShader (API 31/33+)
    val liveRenderEffect = remember(
        params.effect,
        params.effectIntensity,
        viewportSize,
        isComparingOriginal,
    ) {
        if (isComparingOriginal || params.effect == OpticalEffect.NONE || params.effectIntensity <= 0.01f) {
            null
        } else when {
            params.effect == OpticalEffect.ATMOSPHERE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val radius = (params.effectIntensity * 42f).coerceAtLeast(1f)
                RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP).asComposeRenderEffect()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && viewportSize.width > 0 && viewportSize.height > 0 -> {
                val agsl = WallpaperEditorRenderer.buildAgslShader(params.effect)
                if (agsl != null) {
                    runCatching {
                        val shader = RuntimeShader(agsl).apply {
                            setFloatUniform("resolution", viewportSize.width.toFloat(), viewportSize.height.toFloat())
                            setFloatUniform("intensity", params.effectIntensity)
                        }
                        RenderEffect.createRuntimeShaderEffect(shader, "contents").asComposeRenderEffect()
                    }.getOrNull()
                } else {
                    null
                }
            }
            else -> null
        }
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
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        isComparingOriginal = true
                    },
                    onPress = {
                        tryAwaitRelease()
                        isComparingOriginal = false
                    },
                )
            }
            .transformable(state = transformableState),
    ) {
        val info = uiState.originalInfo
        if (info != null) {
            val imageRequest = remember(info.file.absolutePath) {
                ImageRequest.Builder(context)
                    .data(info.file)
                    .size(Size(4096, 4096))
                    .build()
            }

            val maxPanX = ((params.zoom - 1f) * viewportSize.width / 2f).coerceAtLeast(0f)
            val maxPanY = ((params.zoom - 1f) * viewportSize.height / 2f).coerceAtLeast(0f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = params.zoom
                        scaleY = params.zoom
                        translationX = params.panX * maxPanX
                        translationY = params.panY * maxPanY
                        renderEffect = liveRenderEffect
                    },
            ) {
                AsyncImage(
                    model = imageRequest,
                    imageLoader = originalImageLoader,
                    contentDescription = "Studio editor preview",
                    contentScale = ContentScale.Crop,
                    colorFilter = composeColorFilter,
                    modifier = Modifier.fillMaxSize(),
                )

                // Lightweight Canvas fallback preview for Grid/Dot Grid on API < 33
                if (
                    !isComparingOriginal &&
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                    params.effectIntensity > 0.01f &&
                    (params.effect == OpticalEffect.GRID || params.effect == OpticalEffect.DOT_GRID)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val t = params.effectIntensity
                        val cell = (minOf(size.width, size.height) * (0.04f + 0.07f * t)).coerceAtLeast(20f)
                        if (params.effect == OpticalEffect.GRID) {
                            val lineCol = Color.White.copy(alpha = 0.16f + 0.22f * t)
                            var x = cell
                            while (x < size.width) {
                                drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                                x += cell
                            }
                            var y = cell
                            while (y < size.height) {
                                drawLine(lineCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                                y += cell
                            }
                        } else {
                            val dotCol = Color.Black.copy(alpha = 0.35f + 0.35f * t)
                            val radius = cell * (0.10f + 0.14f * t)
                            var y = cell / 2f
                            while (y < size.height) {
                                var x = cell / 2f
                                while (x < size.width) {
                                    drawCircle(dotCol, radius = radius, center = Offset(x, y))
                                    x += cell
                                }
                                y += cell
                            }
                        }
                    }
                }
            }
        } else if (uiState.isLoadingOriginal) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Text(
                text = uiState.loadError ?: "Unable to open image in editor.",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
            )
        }

        // Hold-to-Compare "Original" badge
        AnimatedVisibility(
            visible = isComparingOriginal,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 72.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            ) {
                Text(
                    text = "Original",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }

        // Top Bar Chrome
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
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    onClick = onBackClick,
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

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                ) {
                    Text(
                        text = "Hold to compare • Tap to hide",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetClick()
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset edits",
                            tint = if (params.isModified) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Bottom Studio Control Panel
        AnimatedVisibility(
            visible = chromeVisible && uiState.originalInfo != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Tab Switcher: Color Grading vs Optical Effects
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EditorTabPill(
                            label = "Color",
                            icon = Icons.Rounded.Tune,
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            modifier = Modifier.weight(1f),
                        )
                        EditorTabPill(
                            label = "Effects",
                            icon = Icons.Rounded.AutoAwesome,
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (activeTab == 0) {
                        EditorSliderRow(
                            label = "Brightness",
                            valueText = "${(params.brightness * 100).roundToInt()}",
                            value = params.brightness,
                            valueRange = -1f..1f,
                            onValueChange = onBrightnessChange,
                        )
                        EditorSliderRow(
                            label = "Contrast",
                            valueText = "${((params.contrast - 1f) * 100).roundToInt()}",
                            value = params.contrast,
                            valueRange = 0.5f..2.0f,
                            onValueChange = onContrastChange,
                        )
                        EditorSliderRow(
                            label = "Saturation",
                            valueText = "${((params.saturation - 1f) * 100).roundToInt()}",
                            value = params.saturation,
                            valueRange = 0f..2.0f,
                            onValueChange = onSaturationChange,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OpticalEffect.entries.forEach { effect ->
                                val selected = params.effect == effect
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                        },
                                    ),
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectEffect(effect)
                                    },
                                ) {
                                    Text(
                                        text = effect.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        if (params.effect != OpticalEffect.NONE) {
                            EditorSliderRow(
                                label = "Intensity",
                                valueText = "${(params.effectIntensity * 100).roundToInt()}%",
                                value = params.effectIntensity,
                                valueRange = 0f..1f,
                                onValueChange = onEffectIntensityChange,
                            )
                        } else {
                            Text(
                                text = "Select an optical effect to customize intensity.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Action Bar: Apply, Download, Share
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenSetSheet()
                            },
                            enabled = !uiState.isProcessing,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            if (uiState.isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(uiState.processingLabel ?: "Working...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Apply Wallpaper")
                            }
                        }

                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            onClick = { if (!uiState.isProcessing) onDownloadClick() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Download edited",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            onClick = { if (!uiState.isProcessing) onShareClick() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share edited",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp),
        )
    }

    if (uiState.showSetSheet) {
        SetWallpaperSheet(
            isApplying = uiState.isProcessing,
            applyingTarget = uiState.applyingTarget,
            onSelectTarget = onApplyTarget,
            onDismiss = onDismissSetSheet,
        )
    }
}

@Composable
private fun EditorTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
            },
        ),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.height(28.dp),
        )
    }
}
