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
    val categoryTags: String = "",
    val darknessScore: Float = -1f,
    val source: WallpaperSource = WallpaperSource.GOOGLE_PHOTOS,
    val authorName: String? = null,
    val authorUrl: String? = null,
    val downloadTriggerUrl: String? = null,
    val dominantColorHex: String? = null,
    val folderCategory: String? = null,
) {
    val fullImageUrl: String
        get() = originalUrl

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

    val categories: Set<WallpaperCategory>
        get() {
            val decoded = WallpaperCategorizer.decodeTags(categoryTags)
            return if (decoded.isNotEmpty()) {
                decoded
            } else {
                WallpaperCategorizer.classify(
                    title = listOfNotNull(title.ifBlank { null }, folderCategory).joinToString(" "),
                    albumName = albumName,
                    width = width,
                    height = height,
                    resolutionLabel = effectiveResolutionLabel,
                    darknessScore = darknessScore,
                ).toSet()
            }
        }
}

typealias WallpaperItem = Wallpaper
