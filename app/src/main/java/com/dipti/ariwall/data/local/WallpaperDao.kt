package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import kotlinx.coroutines.flow.Flow

data class CachedDarknessScore(
    @ColumnInfo(name = "base_url")
    val baseUrl: String,
    @ColumnInfo(name = "darkness_score")
    val darknessScore: Float,
)

@Dao
interface WallpaperDao {

    @Query("SELECT * FROM wallpapers ORDER BY sort_order ASC")
    fun observeAll(): Flow<List<WallpaperEntity>>

    @Query(
        """
        SELECT w.* FROM wallpapers w
        INNER JOIN wallpaper_albums a ON w.album_id = a.id
        WHERE a.is_enabled = 1
        ORDER BY a.sort_order ASC, w.sort_order ASC
        """
    )
    fun observeEnabled(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE source = :sourceId ORDER BY sort_order ASC")
    fun observeBySource(sourceId: String): Flow<List<WallpaperEntity>>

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

    @Query("SELECT base_url, darkness_score FROM wallpapers WHERE darkness_score >= 0")
    suspend fun getAnalyzedDarknessScores(): List<CachedDarknessScore>

    @Query("SELECT base_url FROM wallpapers WHERE source = 'google_photos' AND album_id != :albumId")
    suspend fun getBaseUrlsExcludingAlbum(albumId: String): List<String>

    @Query("UPDATE wallpapers SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE wallpapers SET album_name = :newName WHERE album_id = :albumId")
    suspend fun updateAlbumNameForAlbum(albumId: String, newName: String)

    @Query(
        """
        UPDATE wallpapers
        SET width = :width,
            height = :height,
            resolution_label = :resolutionLabel,
            title = :title,
            category_tags = :categoryTags
        WHERE id = :id
        """
    )
    suspend fun updateDimensionsAndTitle(
        id: String,
        width: Int,
        height: Int,
        resolutionLabel: String,
        title: String,
        categoryTags: String,
    )

    @Query(
        """
        UPDATE wallpapers
        SET darkness_score = :darknessScore,
            category_tags = :categoryTags
        WHERE id = :id
        """
    )
    suspend fun updateCategoryAnalysis(
        id: String,
        darknessScore: Float,
        categoryTags: String,
    )

    @Query("DELETE FROM wallpapers WHERE source = 'google_photos' AND album_id = :albumId")
    suspend fun deleteByAlbumId(albumId: String)

    @Query("DELETE FROM wallpapers WHERE source = 'google_photos'")
    suspend fun clearAll()

    @Upsert
    suspend fun upsertAll(items: List<WallpaperEntity>)

    @Transaction
    suspend fun upsertRemotePreservingFavorites(items: List<WallpaperEntity>) {
        if (items.isEmpty()) return
        val favoriteIds = getFavoriteIds().toSet()
        val favoriteBaseUrls = getFavoriteBaseUrls().toSet()
        val merged = items.map { item ->
            val wasFavorite = item.id in favoriteIds || item.baseUrl in favoriteBaseUrls
            if (wasFavorite) item.copy(isFavorite = true) else item
        }
        upsertAll(merged)
    }

    @Transaction
    suspend fun replaceAlbumPreservingFavorites(freshItems: List<WallpaperEntity>) {
        val favoriteIds = getFavoriteIds().toSet()
        val favoriteBaseUrls = getFavoriteBaseUrls().toSet()
        val merged = freshItems.distinctBy { it.baseUrl }.map { item ->
            val wasFavorite = item.id in favoriteIds || item.baseUrl in favoriteBaseUrls
            if (wasFavorite) item.copy(isFavorite = true) else item
        }
        clearAll()
        upsertAll(merged)
    }

    @Transaction
    suspend fun replaceAlbumItemsPreservingFavorites(
        albumId: String,
        freshItems: List<WallpaperEntity>,
    ): Int {
        val favoriteIds = getFavoriteIds().toSet()
        val favoriteBaseUrls = getFavoriteBaseUrls().toSet()
        val darknessByBaseUrl = getAnalyzedDarknessScores().associate { it.baseUrl to it.darknessScore }
        val existingOtherBaseUrls = getBaseUrlsExcludingAlbum(albumId).toSet()

        deleteByAlbumId(albumId)

        val merged = freshItems
            .distinctBy { it.baseUrl }
            .filter { it.baseUrl !in existingOtherBaseUrls }
            .map { item ->
                val wasFavorite = item.id in favoriteIds || item.baseUrl in favoriteBaseUrls
                val preservedDarkness = darknessByBaseUrl[item.baseUrl] ?: item.darknessScore
                val computedTags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = item.title,
                        albumName = item.albumName,
                        width = item.width,
                        height = item.height,
                        resolutionLabel = item.resolutionLabel,
                        darknessScore = preservedDarkness,
                    )
                )
                item.copy(
                    isFavorite = wasFavorite,
                    darknessScore = preservedDarkness,
                    categoryTags = computedTags,
                )
            }

        upsertAll(merged)
        return merged.size
    }
}
