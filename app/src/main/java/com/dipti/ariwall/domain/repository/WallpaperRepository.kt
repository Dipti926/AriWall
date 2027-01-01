package com.dipti.ariwall.domain.repository

import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.model.AutoSyncOutcome
import com.dipti.ariwall.domain.model.MultiAlbumSyncResult
import com.dipti.ariwall.domain.model.VisualAnalysis
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface WallpaperRepository {
    fun observeWallpapers(): Flow<List<Wallpaper>>
    fun observeEnabledWallpapers(): Flow<List<Wallpaper>>
    fun observeAlbums(): Flow<List<WallpaperAlbum>>
    fun observeFavorites(): Flow<List<Wallpaper>>
    fun observeWallpaper(id: String): Flow<Wallpaper?>

    fun observeTotalCount(): Flow<Int> =
        observeWallpapers().map { list -> list.distinctBy { it.baseUrl }.size }

    fun observeEnabledCount(): Flow<Int> =
        observeEnabledWallpapers().map { list -> list.distinctBy { it.baseUrl }.size }

    suspend fun getWallpaperById(id: String): Wallpaper?

    suspend fun ensureDefaultAlbumsSeeded()
    suspend fun syncAlbum(urlOverride: String? = null): Result<AlbumSyncResult>
    suspend fun syncAllEnabledAlbums(): MultiAlbumSyncResult
    suspend fun syncSingleAlbum(albumId: String): Result<AlbumSyncResult>
    suspend fun getOldestEnabledAlbumSyncTimeMs(): Long?
    suspend fun syncIfDue(maxAgeMs: Long): AutoSyncOutcome
    suspend fun syncIfStale(maxAgeMs: Long = DEFAULT_STALE_INTERVAL_MS): Boolean

    suspend fun addAlbum(name: String, url: String): Result<WallpaperAlbum>
    suspend fun renameAlbum(albumId: String, newName: String)
    suspend fun updateAlbumUrl(albumId: String, newUrl: String)
    suspend fun setAlbumEnabled(albumId: String, enabled: Boolean)
    suspend fun removeAlbum(albumId: String)

    suspend fun updateMetadataFromOriginal(
        wallpaperId: String,
        width: Int,
        height: Int,
        title: String?,
    )

    suspend fun updateDarknessScore(wallpaperId: String, darknessScore: Float)

    suspend fun updateVisualAnalyses(analyses: List<VisualAnalysis>) {
        analyses.forEach { updateDarknessScore(it.wallpaperId, it.darknessScore) }
    }

    suspend fun refreshIfLinkExpired(httpCode: Int): Boolean
    suspend fun toggleFavorite(id: String)

    companion object {
        const val DEFAULT_STALE_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
