package com.dipti.ariwall.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.ui.glass.GlassChip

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
    fun toggleOrientation(mode: OrientationMode) =
        onSelectOrientation(if (orientationMode == mode) OrientationMode.ALL else mode)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassChip(
                label = "All",
                selected = selectedSource == null,
                onClick = { onSelectSource(null) },
            )
            WallpaperSource.entries.forEach { source ->
                val isSelected = selectedSource == source
                GlassChip(
                    label = source.shortLabel,
                    selected = isSelected,
                    enabled = isSelected || source.id in enabledSourceIds,
                    onClick = { onSelectSource(if (isSelected) null else source) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassChip(
                label = "4K Only",
                icon = Icons.Rounded.AutoAwesome,
                selected = fourKOnly,
                onClick = onToggleFourK,
            )
            GlassChip(
                label = "Portrait",
                icon = Icons.Rounded.Smartphone,
                selected = orientationMode == OrientationMode.PORTRAIT,
                onClick = { toggleOrientation(OrientationMode.PORTRAIT) },
            )
            GlassChip(
                label = "Landscape",
                icon = Icons.Rounded.DesktopWindows,
                selected = orientationMode == OrientationMode.LANDSCAPE,
                onClick = { toggleOrientation(OrientationMode.LANDSCAPE) },
            )
        }
    }
}
