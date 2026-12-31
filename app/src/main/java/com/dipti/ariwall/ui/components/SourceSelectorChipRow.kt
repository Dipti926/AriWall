package com.dipti.ariwall.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.WallpaperSource

@Composable
fun SourceSelectorChipRow(
    selectedSource: WallpaperSource?,
    enabledSourceIds: Set<String>,
    fourKOnly: Boolean,
    orientationMode: OrientationMode,
    onSelectSource: (WallpaperSource?) -> Unit,
    onToggleFourK: () -> Unit,
    onSelectOrientation: (OrientationMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val chipShape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Row 1: All + 8 Wallpaper Sources
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedSource == null,
                onClick = {
                    if (selectedSource != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSource(null)
                    }
                },
                label = { Text("All", maxLines = 1) },
                leadingIcon = if (selectedSource == null) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    }
                } else null,
                shape = chipShape,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedSource == null,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                ),
            )

            WallpaperSource.entries.forEach { source ->
                val isEnabled = source.id in enabledSourceIds
                val isSelected = selectedSource == source
                FilterChip(
                    selected = isSelected,
                    enabled = isEnabled || isSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSource(if (isSelected) null else source)
                    },
                    label = { Text(source.shortLabel, maxLines = 1) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else null,
                    shape = chipShape,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = isEnabled || isSelected,
                        selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                    ),
                )
            }
        }

        // Row 2: Quick Quality & Orientation Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = fourKOnly,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFourK()
                },
                label = { Text("4K Only", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = chipShape,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = fourKOnly,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                ),
            )

            FilterChip(
                selected = orientationMode == OrientationMode.PORTRAIT,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectOrientation(
                        if (orientationMode == OrientationMode.PORTRAIT) OrientationMode.ALL else OrientationMode.PORTRAIT
                    )
                },
                label = { Text("Portrait", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Smartphone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = chipShape,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = orientationMode == OrientationMode.PORTRAIT,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                ),
            )

            FilterChip(
                selected = orientationMode == OrientationMode.LANDSCAPE,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectOrientation(
                        if (orientationMode == OrientationMode.LANDSCAPE) OrientationMode.ALL else OrientationMode.LANDSCAPE
                    )
                },
                label = { Text("Landscape", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DesktopWindows,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = chipShape,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = orientationMode == OrientationMode.LANDSCAPE,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                ),
            )
        }
    }
}
