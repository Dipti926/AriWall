package com.dipti.ariwall.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperDao {

    @Query("SELECT * FROM wallpapers ORDER BY sort_order ASC")
    fun observeAll(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE is_favorite = 1 ORDER BY sort_order ASC")
    fun observeFavorites(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<WallpaperEntity?>

    @Query("SELECT * FROM wallpapers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WallpaperEntity?

    @Query("SELECT id FROM wallpapers WHERE is_favorite = 1")
    suspend fun getFavoriteIds(): List<String>

    @Query("SELECT base_url FROM wallpapers WHERE is_favorite = 1")
    suspend fun getFavoriteBaseUrls(): List<String>

    @Query("UPDATE wallpapers SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM wallpapers")
    suspend fun clearAll()

    @Upsert
    suspend fun upsertAll(items: List<WallpaperEntity>)

    @Transaction
    suspend fun replaceAlbumPreservingFavorites(freshItems: List<WallpaperEntity>) {
        val favoriteIds = getFavoriteIds().toSet()
        val favoriteBaseUrls = getFavoriteBaseUrls().toSet()
        val merged = freshItems.map { item ->
            val wasFavorite = item.id in favoriteIds || item.baseUrl in favoriteBaseUrls
            if (wasFavorite) item.copy(isFavorite = true) else item
        }
        clearAll()
        upsertAll(merged)
    }
}
