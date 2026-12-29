package com.dipti.ariwall.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.WallpaperAlbum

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
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (selectedAlbum != null) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (selectedAlbum != null) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (selectedAlbum != null) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
            ),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Switch source album",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectAlbum(album.id)
                    },
                )
            }
        }
    }
}
