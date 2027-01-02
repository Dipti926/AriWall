package com.dipti.ariwall.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperAlbumDao {

    @Query("SELECT * FROM wallpaper_albums ORDER BY sort_order ASC, name ASC")
    fun observeAll(): Flow<List<WallpaperAlbumEntity>>

    @Query("SELECT * FROM wallpaper_albums ORDER BY sort_order ASC, name ASC")
    suspend fun getAll(): List<WallpaperAlbumEntity>

    @Query("SELECT * FROM wallpaper_albums WHERE is_enabled = 1 ORDER BY sort_order ASC, name ASC")
    suspend fun getEnabled(): List<WallpaperAlbumEntity>

    @Query("SELECT * FROM wallpaper_albums WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WallpaperAlbumEntity?

    @Query("SELECT COUNT(*) FROM wallpaper_albums")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(album: WallpaperAlbumEntity)

    @Upsert
    suspend fun upsertAll(albums: List<WallpaperAlbumEntity>)

    @Query("UPDATE wallpaper_albums SET name = :name WHERE id = :id")
    suspend fun updateName(id: String, name: String)

    @Query("UPDATE wallpaper_albums SET url = :url, last_error = NULL WHERE id = :id")
    suspend fun updateUrl(id: String, url: String)

    @Query("UPDATE wallpaper_albums SET is_enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE wallpaper_albums SET last_synced_at_ms = :syncedAtMs, item_count = :itemCount, last_error = NULL WHERE id = :id")
    suspend fun updateSyncSuccess(id: String, syncedAtMs: Long, itemCount: Int)

    @Query("UPDATE wallpaper_albums SET last_full_sync_at_ms = :syncedAtMs WHERE id = :id")
    suspend fun updateFullSync(id: String, syncedAtMs: Long)

    @Query("UPDATE wallpaper_albums SET last_error = :error WHERE id = :id")
    suspend fun updateSyncError(id: String, error: String?)

    @Query("DELETE FROM wallpaper_albums WHERE id = :id")
    suspend fun deleteById(id: String)
}
