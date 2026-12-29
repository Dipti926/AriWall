package com.dipti.ariwall.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DefaultDarkExpressiveScheme = darkColorScheme(
    primary = ExpressivePrimary,
    onPrimary = ExpressiveOnPrimary,
    primaryContainer = ExpressivePrimaryContainer,
    onPrimaryContainer = ExpressiveOnPrimaryContainer,
    secondary = ExpressiveSecondary,
    onSecondary = ExpressiveOnSecondary,
    secondaryContainer = ExpressiveSecondaryContainer,
    onSecondaryContainer = ExpressiveOnSecondaryContainer,
    tertiary = ExpressiveTertiary,
    onTertiary = ExpressiveOnTertiary,
    tertiaryContainer = ExpressiveTertiaryContainer,
    onTertiaryContainer = ExpressiveOnTertiaryContainer,
    background = ObsidianBackground,
    onBackground = ExpressiveOnBackground,
    surface = ObsidianBackground,
    onSurface = ExpressiveOnSurface,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = ExpressiveOnSurfaceVariant,
    surfaceContainerLowest = SurfaceLowest,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    outline = ExpressiveOutline,
    outlineVariant = ExpressiveOutlineVariant,
    error = ExpressiveError,
    onError = ExpressiveOnError,
    errorContainer = ExpressiveErrorContainer,
    onErrorContainer = ExpressiveOnErrorContainer,
)

@Composable
fun AriWallTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context).copy(
            background = ObsidianBackground,
            surface = ObsidianBackground,
            surfaceContainerLowest = SurfaceLowest,
            surfaceContainerLow = SurfaceLow,
        )
    } else {
        DefaultDarkExpressiveScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AriWallShapes,
        typography = AriWallTypography,
        content = content,
    )
}
