package com.dipti.ariwall.ui.theme

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection

/** Keeps rounded corners on a shared element while it travels above both screens. */
@OptIn(ExperimentalSharedTransitionApi::class)
fun OverlayClip(shape: Shape): SharedTransitionScope.OverlayClip = object : SharedTransitionScope.OverlayClip {
    private val path = Path()

    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path {
        path.reset()
        path.addOutline(shape.createOutline(bounds.size, layoutDirection, density))
        path.translate(bounds.topLeft)
        return path
    }
}

/** Springs shared across the app, so everything that moves feels like the same material. */
object Motion {
    /** Direct response to a finger: quick, with a hint of bounce. */
    fun <T> press(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.62f, stiffness = 700f)

    /** Selection indicators and other small elements travelling between places. */
    fun <T> glide(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = 380f)

    /** Playful accent for the favorite heart. */
    fun <T> pop(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow)

    /** Whole screens sliding in and out. */
    val screen: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.92f,
        stiffness = 340f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

    /** A card growing into its full-screen preview. */
    val sharedBounds: FiniteAnimationSpec<Rect> = spring(
        dampingRatio = 0.84f,
        stiffness = 360f,
        visibilityThreshold = Rect.VisibilityThreshold,
    )
}
