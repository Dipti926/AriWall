package com.dipti.ariwall.domain.model

data class Wallpaper(
    val id: String,
    val baseUrl: String,
    val thumbnailUrl: String,
    val originalUrl: String,
    val width: Int,
    val height: Int,
    val createdAtMs: Long,
    val addedAtMs: Long,
    val sortOrder: Int,
    val isFavorite: Boolean,
    val albumId: String = WallpaperAlbum.DEFAULT_ALBUM_1_ID,
    val albumName: String = WallpaperAlbum.DEFAULT_ALBUM_1_NAME,
    val title: String = "",
    val resolutionLabel: String = "",
) {
    val isPortrait: Boolean
        get() = height > width

    val isLandscape: Boolean
        get() = width > height

    val isSquare: Boolean
        get() = width > 0 && width == height

    val aspectRatio: Float
        get() = if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.48f, 1.35f)
        } else {
            0.62f
        }

    val latestTimestampMs: Long
        get() = maxOf(addedAtMs, createdAtMs)

    val effectiveResolutionLabel: String
        get() = resolutionLabel.ifBlank { computeResolutionLabel(width, height) }
}
