package com.dipti.ariwall.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.dipti.ariwall.ui.theme.Motion

/**
 * How screens replace each other: tabs shift slightly in the direction of the tapped icon, detail
 * screens slide over the previous one, and the preview grows out of the tapped card.
 */
internal object ScreenTransitions {
    private const val FADE_IN_MS = 260
    private const val FADE_OUT_MS = 200

    fun enter(from: String?, to: String?): EnterTransition {
        val direction = tabDirection(from, to)
        return when {
            direction != 0 -> fadeIn(tween(FADE_IN_MS)) + slideInHorizontally(Motion.screen) { direction * it / 8 }
            isPushed(to) -> fadeIn(tween(FADE_IN_MS)) + slideInHorizontally(Motion.screen) { it }
            else -> fadeIn(tween(FADE_IN_MS)) + scaleIn(initialScale = 0.94f, animationSpec = Motion.glide())
        }
    }

    fun exit(from: String?, to: String?): ExitTransition {
        val direction = tabDirection(from, to)
        return when {
            direction != 0 -> fadeOut(tween(FADE_OUT_MS)) + slideOutHorizontally(Motion.screen) { -direction * it / 8 }
            isPushed(to) -> fadeOut(tween(FADE_OUT_MS)) + slideOutHorizontally(Motion.screen) { -it / 4 }
            else -> fadeOut(tween(FADE_OUT_MS)) + scaleOut(targetScale = 0.97f, animationSpec = Motion.glide())
        }
    }

    fun popEnter(from: String?, to: String?): EnterTransition {
        val direction = tabDirection(from, to)
        return when {
            direction != 0 -> enter(from, to)
            isPushed(from) -> fadeIn(tween(FADE_IN_MS)) + slideInHorizontally(Motion.screen) { -it / 4 }
            else -> fadeIn(tween(FADE_IN_MS)) + scaleIn(initialScale = 0.97f, animationSpec = Motion.glide())
        }
    }

    fun popExit(from: String?, to: String?): ExitTransition {
        val direction = tabDirection(from, to)
        return when {
            direction != 0 -> exit(from, to)
            isPushed(from) -> fadeOut(tween(FADE_OUT_MS)) + slideOutHorizontally(Motion.screen) { it }
            else -> fadeOut(tween(FADE_OUT_MS)) + scaleOut(targetScale = 0.94f, animationSpec = Motion.glide())
        }
    }

    private fun isPushed(route: String?) = route == ROUTE_CATEGORY_DETAIL || route == ROUTE_EDITOR

    /** 1 when moving to a tab further right, -1 further left, 0 if either screen is not a tab. */
    private fun tabDirection(from: String?, to: String?): Int {
        val fromIndex = AriWallTab.entries.indexOfFirst { it.route == from }
        val toIndex = AriWallTab.entries.indexOfFirst { it.route == to }
        return if (fromIndex < 0 || toIndex < 0) 0 else toIndex.compareTo(fromIndex)
    }
}
