package com.dipti.ariwall.domain.repository

import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.model.Wallpaper
import kotlinx.coroutines.flow.Flow

interface WallpaperRepository {
    fun observeWallpapers(): Flow<List<Wallpaper>>
    fun observeFavorites(): Flow<List<Wallpaper>>
    fun observeWallpaper(id: String): Flow<Wallpaper?>
    suspend fun getWallpaperById(id: String): Wallpaper?
    suspend fun syncAlbum(urlOverride: String? = null): Result<AlbumSyncResult>
    suspend fun refreshIfLinkExpired(httpCode: Int): Boolean
    suspend fun toggleFavorite(id: String)
}
