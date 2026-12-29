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

private val TrueOledDarkExpressiveScheme = DefaultDarkExpressiveScheme.copy(
    background = PureOledBlack,
    surface = PureOledBlack,
    surfaceContainerLowest = PureOledBlack,
    surfaceContainerLow = OledSurfaceLow,
    surfaceContainer = OledSurface,
    surfaceContainerHigh = OledSurfaceHigh,
    surfaceContainerHighest = OledSurfaceHighest,
)

@Composable
fun AriWallTheme(
    dynamicColor: Boolean = false,
    trueOledDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else if (trueOledDark) {
        TrueOledDarkExpressiveScheme
    } else {
        DefaultDarkExpressiveScheme
    }

    val colorScheme = if (trueOledDark) {
        baseScheme.copy(
            background = PureOledBlack,
            surface = PureOledBlack,
            surfaceContainerLowest = PureOledBlack,
            surfaceContainerLow = OledSurfaceLow,
            surfaceContainer = OledSurface,
            surfaceContainerHigh = OledSurfaceHigh,
            surfaceContainerHighest = OledSurfaceHighest,
        )
    } else {
        baseScheme.copy(
            background = ObsidianBackground,
            surface = ObsidianBackground,
            surfaceContainerLowest = SurfaceLowest,
            surfaceContainerLow = SurfaceLow,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AriWallShapes,
        typography = AriWallTypography,
        content = content,
    )
}
