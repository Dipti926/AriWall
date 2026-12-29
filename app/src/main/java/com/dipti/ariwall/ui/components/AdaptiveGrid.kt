package com.dipti.ariwall.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Returns the responsive masonry column count:
 * - 2 columns on phones (<600dp)
 * - 3 columns on large phones / small tablets / compact landscape (600..839dp)
 * - 4 columns on tablets / wide landscape (>=840dp)
 */
@Composable
fun rememberAdaptiveColumnCount(): Int {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= 840 -> 4
        widthDp >= 600 -> 3
        else -> 2
    }
}
