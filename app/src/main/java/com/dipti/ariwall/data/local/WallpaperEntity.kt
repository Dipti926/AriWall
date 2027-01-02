package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.dipti.ariwall.domain.model.VisualAnalysis
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.model.computeResolutionLabel

@Entity(tableName = "wallpapers")
data class WallpaperEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "base_url")
    val baseUrl: String,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String,
    @ColumnInfo(name = "original_url")
    val originalUrl: String,
    val width: Int,
    val height: Int,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "added_at_ms")
    val addedAtMs: Long,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean,
    @ColumnInfo(name = "album_id")
    val albumId: String = WallpaperAlbum.DEFAULT_ALBUM_1_ID,
    @ColumnInfo(name = "album_name")
    val albumName: String = WallpaperAlbum.DEFAULT_ALBUM_1_NAME,
    val title: String = "",
    @ColumnInfo(name = "resolution_label")
    val resolutionLabel: String = "",
    @ColumnInfo(name = "category_tags")
    val categoryTags: String = "",
    @ColumnInfo(name = "darkness_score")
    val darknessScore: Float = -1f,
    val source: String = WallpaperSource.GOOGLE_PHOTOS.id,
    @ColumnInfo(name = "author_name")
    val authorName: String? = null,
    @ColumnInfo(name = "author_url")
    val authorUrl: String? = null,
    @ColumnInfo(name = "download_trigger_url")
    val downloadTriggerUrl: String? = null,
    @ColumnInfo(name = "dominant_color_hex")
    val dominantColorHex: String? = null,
    @ColumnInfo(name = "folder_category")
    val folderCategory: String? = null,
)

fun WallpaperEntity.toDomain(): Wallpaper = Wallpaper(
    id = id,
    baseUrl = baseUrl,
    thumbnailUrl = thumbnailUrl,
    originalUrl = originalUrl,
    width = width,
    height = height,
    createdAtMs = createdAtMs,
    addedAtMs = addedAtMs,
    sortOrder = sortOrder,
    isFavorite = isFavorite,
    albumId = albumId,
    albumName = albumName,
    title = title,
    resolutionLabel = resolutionLabel,
    categoryTags = categoryTags,
    darknessScore = darknessScore,
    source = WallpaperSource.fromId(source),
    authorName = authorName,
    authorUrl = authorUrl,
    downloadTriggerUrl = downloadTriggerUrl,
    dominantColorHex = dominantColorHex,
    folderCategory = folderCategory,
)

fun Wallpaper.toEntity(): WallpaperEntity = WallpaperEntity(
    id = id,
    baseUrl = baseUrl,
    thumbnailUrl = thumbnailUrl,
    originalUrl = originalUrl,
    width = width,
    height = height,
    createdAtMs = createdAtMs,
    addedAtMs = addedAtMs,
    sortOrder = sortOrder,
    isFavorite = isFavorite,
    albumId = albumId,
    albumName = albumName,
    title = title,
    resolutionLabel = resolutionLabel,
    categoryTags = categoryTags,
    darknessScore = darknessScore,
    source = source.id,
    authorName = authorName,
    authorUrl = authorUrl,
    downloadTriggerUrl = downloadTriggerUrl,
    dominantColorHex = dominantColorHex,
    folderCategory = folderCategory,
)

/** Fills the gaps in a freshly fetched row with what an [existing] row already knows. */
internal fun WallpaperEntity.withMeasurementsFrom(existing: WallpaperEntity): WallpaperEntity = copy(
    width = if (width > 0) width else existing.width,
    height = if (height > 0) height else existing.height,
    darknessScore = if (darknessScore >= 0f) darknessScore else existing.darknessScore,
    dominantColorHex = dominantColorHex ?: existing.dominantColorHex,
).retagged()

internal fun WallpaperEntity.withAnalysis(analysis: VisualAnalysis): WallpaperEntity = copy(
    width = if (width > 0) width else analysis.width,
    height = if (height > 0) height else analysis.height,
    darknessScore = analysis.darknessScore.coerceIn(0f, 1f),
    dominantColorHex = dominantColorHex ?: analysis.dominantColorHex,
).retagged()

private fun WallpaperEntity.retagged(): WallpaperEntity {
    val label = resolutionLabel.ifBlank { computeResolutionLabel(width, height) }
    return copy(
        resolutionLabel = label,
        categoryTags = WallpaperCategorizer.encodeTags(
            WallpaperCategorizer.classify(
                title = listOfNotNull(title, folderCategory).joinToString(" "),
                albumName = albumName,
                width = width,
                height = height,
                resolutionLabel = label,
                darknessScore = darknessScore,
            )
        ),
    )
}
