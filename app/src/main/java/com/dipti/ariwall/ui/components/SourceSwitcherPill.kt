package com.dipti.ariwall.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.ui.glass.GlassStroke
import com.dipti.ariwall.ui.glass.frosted
import com.dipti.ariwall.ui.glass.springPress

@Composable
fun SourceSwitcherPill(
    albums: List<WallpaperAlbum>,
    selectedAlbumId: String?,
    onSelectAlbum: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }

    val selectedAlbum = remember(albums, selectedAlbumId) {
        albums.firstOrNull { it.id == selectedAlbumId }
    }
    val activeLabel = selectedAlbum?.name ?: "All Sources"
    val totalCount = remember(albums) { albums.sumOf { it.itemCount } }

    Box(modifier = modifier) {
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .springPress(interactionSource)
                .frosted(
                    shape = RoundedCornerShape(50),
                    tint = if (selectedAlbum != null) MaterialTheme.colorScheme.secondary else Color.White,
                    strength = if (selectedAlbum != null) 2f else 1f,
                )
                .clickable(interactionSource = interactionSource, indication = null) {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    expanded = true
                },
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 168.dp)
                    .padding(start = 11.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Collections,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = activeLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Switch source album",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            border = GlassStroke,
        ) {
            DropdownMenuItem(
                text = {
                    val suffix = if (totalCount > 0) " ($totalCount)" else ""
                    Text(
                        text = "All Sources$suffix",
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                leadingIcon = {
                    if (selectedAlbumId == null) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                onClick = {
                    expanded = false
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelectAlbum(null)
                },
            )
            albums.forEach { album ->
                val isSelected = selectedAlbumId == album.id
                DropdownMenuItem(
                    text = {
                        val suffix = if (album.itemCount > 0) " (${album.itemCount})" else ""
                        Text(
                            text = "${album.name}$suffix",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelectAlbum(album.id)
                    },
                )
            }
        }
    }
}
