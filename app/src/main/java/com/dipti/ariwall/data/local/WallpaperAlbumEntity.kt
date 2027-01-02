package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.dipti.ariwall.domain.model.WallpaperAlbum

@Entity(tableName = "wallpaper_albums")
data class WallpaperAlbumEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "last_synced_at_ms")
    val lastSyncedAtMs: Long?,
    @ColumnInfo(name = "item_count")
    val itemCount: Int,
    @ColumnInfo(name = "last_error")
    val lastError: String?,
    /** Last time every page of the album was read, as opposed to a quick check of its newest photos. */
    @ColumnInfo(name = "last_full_sync_at_ms")
    val lastFullSyncAtMs: Long? = null,
)

fun WallpaperAlbumEntity.toDomain(): WallpaperAlbum = WallpaperAlbum(
    id = id,
    name = name,
    url = url,
    isEnabled = isEnabled,
    isDefault = isDefault,
    sortOrder = sortOrder,
    lastSyncedAtMs = lastSyncedAtMs,
    itemCount = itemCount,
    lastError = lastError,
)

fun WallpaperAlbum.toEntity(): WallpaperAlbumEntity = WallpaperAlbumEntity(
    id = id,
    name = name,
    url = url,
    isEnabled = isEnabled,
    isDefault = isDefault,
    sortOrder = sortOrder,
    lastSyncedAtMs = lastSyncedAtMs,
    itemCount = itemCount,
    lastError = lastError,
)
