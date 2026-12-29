package com.dipti.ariwall.data.remote

import com.dipti.ariwall.data.local.SyncSettingsStore
import com.dipti.ariwall.data.local.WallpaperDao
import com.dipti.ariwall.data.local.WallpaperEntity
import com.dipti.ariwall.data.local.toDomain
import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class AlbumScraperRepository(
    private val okHttpClient: OkHttpClient,
    private val wallpaperDao: WallpaperDao,
    private val preferencesRepository: SyncSettingsStore,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : WallpaperRepository {

    private val syncMutex = Mutex()
    private val expiredRefreshMutex = Mutex()

    @Volatile
    private var lastExpiredRefreshAttemptMs: Long = 0L

    override fun observeWallpapers(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeFavorites(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeFavorites().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeWallpaper(id: String): Flow<Wallpaper?> {
        return wallpaperDao.observeById(id).map { it?.toDomain() }
    }

    override suspend fun getWallpaperById(id: String): Wallpaper? {
        return wallpaperDao.getById(id)?.toDomain()
    }

    override suspend fun syncAlbum(urlOverride: String?): Result<AlbumSyncResult> {
        return withContext(Dispatchers.IO) {
            syncMutex.withLock {
                runCatching {
                    val targetUrl = (urlOverride ?: preferencesRepository.getCurrentSettings().albumUrl)
                        .trim()
                    val parsedUrl = targetUrl.toHttpUrlOrNull()
                    if (parsedUrl == null || (parsedUrl.scheme != "https" && parsedUrl.scheme != "http")) {
                        throw IllegalArgumentException("Please enter a valid http/https Google Photos album link.")
                    }

                    val request = Request.Builder()
                        .url(parsedUrl)
                        .header("User-Agent", DESKTOP_USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .get()
                        .build()

                    val (resolvedUrl, html) = okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("Album request failed with HTTP ${response.code}")
                        }
                        val body = response.body?.string()
                            ?: throw IOException("Empty response body from album URL")
                        response.request.url.toString() to body
                    }

                    val parsedAlbum = GooglePhotosHtmlParser.parse(html)
                    if (parsedAlbum.items.isEmpty()) {
                        throw IOException("No wallpapers found at this link. Make sure it is a public shared Google Photos album.")
                    }

                    val entities = parsedAlbum.items.map { item ->
                        WallpaperEntity(
                            id = item.id,
                            baseUrl = item.baseUrl,
                            thumbnailUrl = item.thumbnailUrl,
                            originalUrl = item.originalUrl,
                            width = item.width,
                            height = item.height,
                            createdAtMs = item.createdAtMs,
                            addedAtMs = item.addedAtMs,
                            sortOrder = item.sortOrder,
                            isFavorite = false,
                        )
                    }

                    wallpaperDao.replaceAlbumPreservingFavorites(entities)
                    val syncedAtMs = clockMs()
                    preferencesRepository.updateSyncMetadata(
                        syncedAtMs = syncedAtMs,
                        albumTitle = parsedAlbum.title,
                        albumUrl = targetUrl,
                    )

                    AlbumSyncResult(
                        totalCount = entities.size,
                        albumTitle = parsedAlbum.title,
                        syncedAtMs = syncedAtMs,
                        resolvedUrl = resolvedUrl,
                    )
                }
            }
        }
    }

    override suspend fun refreshIfLinkExpired(httpCode: Int): Boolean {
        if (httpCode != 403 && httpCode != 404) return false

        val shouldRefresh = expiredRefreshMutex.withLock {
            val now = clockMs()
            if (now - lastExpiredRefreshAttemptMs < EXPIRED_REFRESH_COOLDOWN_MS) {
                false
            } else {
                lastExpiredRefreshAttemptMs = now
                true
            }
        }
        if (!shouldRefresh) return false

        return syncAlbum().isSuccess
    }

    override suspend fun toggleFavorite(id: String) {
        withContext(Dispatchers.IO) {
            val current = wallpaperDao.getById(id) ?: return@withContext
            wallpaperDao.setFavorite(id, !current.isFavorite)
        }
    }

    companion object {
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val EXPIRED_REFRESH_COOLDOWN_MS = 30_000L
    }
}
