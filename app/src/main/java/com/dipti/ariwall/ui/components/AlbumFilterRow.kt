package com.dipti.ariwall.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.ui.glass.GlassChip

@Composable
fun AlbumFilterRow(
    albums: List<WallpaperAlbum>,
    selectedAlbumId: String?,
    onSelectAlbum: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassChip(
            label = "All Albums",
            selected = selectedAlbumId == null,
            onClick = { onSelectAlbum(null) },
        )
        albums.forEach { album ->
            GlassChip(
                label = if (album.itemCount > 0) "${album.name} (${album.itemCount})" else album.name,
                selected = selectedAlbumId == album.id,
                onClick = { onSelectAlbum(album.id) },
            )
        }
    }
}
