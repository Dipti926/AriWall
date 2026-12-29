package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.dipti.ariwall.domain.model.Wallpaper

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
)
