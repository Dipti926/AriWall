package com.dipti.ariwall.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.ui.theme.Motion
import com.dipti.ariwall.ui.theme.ProvideHaptics
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * The content that glass surfaces blur. Null where nothing is behind them to blur, in which case
 * they fall back to a plain translucent fill.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<HazeState?> { null }

enum class GlassWeight(internal val blur: Dp, internal val tint: Float, internal val fallbackTint: Float) {
    /** Small controls floating over a photo. */
    THIN(blur = 18.dp, tint = 0.28f, fallbackTint = 0.62f),

    /** Navigation and toolbars. */
    REGULAR(blur = 26.dp, tint = 0.46f, fallbackTint = 0.90f),

    /** Sheets and dialogs carrying text. */
    THICK(blur = 36.dp, tint = 0.66f, fallbackTint = 0.96f),
}

/**
 * Colour tint of a glass surface over its blurred backdrop. Blur needs Android 12; older versions
 * get the more opaque [GlassWeight.fallbackTint] so text stays readable over busy images.
 */
@Composable
fun glassStyle(weight: GlassWeight): HazeStyle {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    return HazeStyle(
        backgroundColor = MaterialTheme.colorScheme.background,
        tint = HazeTint(base.copy(alpha = weight.tint)),
        blurRadius = weight.blur,
        noiseFactor = 0.04f,
        fallbackTint = HazeTint(base.copy(alpha = weight.fallbackTint)),
    )
}

/** Blurring a third of the pixels looks the same once blurred, and costs the GPU far less. */
@OptIn(ExperimentalHazeApi::class)
val GlassInputScale: HazeInputScale = HazeInputScale.Fixed(0.33f)

/** Light catching the rim: brightest along the top edge, as if lit from above. */
private val GlassRim = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.34f),
    0.45f to Color.White.copy(alpha = 0.08f),
    1f to Color.White.copy(alpha = 0.16f),
)

/** Real backdrop blur. Use for surfaces that float above scrolling content or photos. */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.glass(
    shape: Shape,
    weight: GlassWeight = GlassWeight.REGULAR,
    backdrop: HazeState? = LocalGlassBackdrop.current,
): Modifier {
    val style = glassStyle(weight)
    val surface = if (backdrop != null) {
        clip(shape).hazeEffect(state = backdrop, style = style) { inputScale = GlassInputScale }
    } else {
        clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = weight.fallbackTint))
    }
    return surface.border(0.75.dp, GlassRim, shape)
}

/**
 * Glass look without blur, for elements inside scrolling lists: there is nothing behind them to
 * blur, and a blur per list item would cost frames.
 */
fun Modifier.frosted(shape: Shape, tint: Color = Color.White, strength: Float = 1f): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(tint.copy(alpha = 0.11f * strength), tint.copy(alpha = 0.055f * strength))
        )
    )
    .border(0.75.dp, GlassRim, shape)

/** Smoked glass for small badges on top of a photo inside a list. */
fun Modifier.photoBadge(shape: Shape, tint: Color = Color.Black.copy(alpha = 0.42f)): Modifier = this
    .clip(shape)
    .background(tint)
    .border(0.75.dp, GlassRim, shape)

/** Shrinks slightly while pressed and springs back. */
@Composable
fun Modifier.springPress(interactionSource: InteractionSource, pressedScale: Float = 0.94f): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = Motion.press(),
        label = "springPress",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Round icon button on glass. With [blur] off it can be used inside scrolling content. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    isActive: Boolean = false,
    blur: Boolean = true,
    haptic: HapticFeedbackType = HapticFeedbackType.ContextClick,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val highlight by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f) else Color.Transparent,
        label = "glassIconHighlight",
    )
    Box(
        modifier = modifier
            .springPress(interactionSource, pressedScale = 0.88f)
            .size(size)
            .then(if (blur) Modifier.glass(CircleShape, GlassWeight.THIN) else Modifier.frosted(CircleShape))
            .background(highlight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !isBusy,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(haptic)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(iconSize),
                strokeWidth = 2.2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.38f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/** Selectable pill used for every filter and option in the app. */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val fill by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.92f) else Color.Transparent,
        label = "glassChipFill",
    )
    val content by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
        },
        label = "glassChipContent",
    )
    Row(
        modifier = modifier
            .springPress(interactionSource)
            .frosted(shape)
            .background(fill)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/** Icon tile heading an empty state. */
@Composable
fun FrostedIcon(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Box(
        modifier = modifier
            .size(74.dp)
            .frosted(RoundedCornerShape(26.dp), tint = tint, strength = 1.4f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(33.dp))
    }
}

/** Rounded container with static content, for cards inside scrolling lists. */
@Composable
fun FrostedPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.frosted(shape)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** Bottom sheet whose panel blurs the screen behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shape,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.34f),
        tonalElevation = 0.dp,
        dragHandle = null,
        // The glass runs to the very bottom; content pads itself around the system bars.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        ProvideHaptics {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(shape, GlassWeight.THICK),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 12.dp)
                        .size(width = 38.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.32f)),
                )
                content()
            }
        }
    }
}

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(30.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.glass(shape, GlassWeight.THICK),
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        title = { Text(title) },
        text = { ProvideHaptics(text) },
        confirmButton = { ProvideHaptics(confirmButton) },
        dismissButton = dismissButton?.let { button -> { ProvideHaptics(button) } },
    )
}

@Composable
fun GlassSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    backdrop: HazeState? = LocalGlassBackdrop.current,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .glass(RoundedCornerShape(22.dp), backdrop = backdrop),
        ) {
            Snackbar(
                snackbarData = data,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Border matching the glass rim, for Material components that only accept a stroke. */
val GlassStroke = BorderStroke(0.75.dp, GlassRim)
