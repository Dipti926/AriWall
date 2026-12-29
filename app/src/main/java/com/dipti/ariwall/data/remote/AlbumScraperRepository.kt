package com.dipti.ariwall.data.remote

import com.dipti.ariwall.data.local.SyncSettingsStore
import com.dipti.ariwall.data.local.WallpaperAlbumDao
import com.dipti.ariwall.data.local.WallpaperAlbumEntity
import com.dipti.ariwall.data.local.WallpaperDao
import com.dipti.ariwall.data.local.WallpaperEntity
import com.dipti.ariwall.data.local.toDomain
import com.dipti.ariwall.data.local.toEntity
import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.model.AutoSyncOutcome
import com.dipti.ariwall.domain.model.MultiAlbumSyncResult
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.computeResolutionLabel
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.UUID

class AlbumScraperRepository(
    private val okHttpClient: OkHttpClient,
    private val wallpaperDao: WallpaperDao,
    private val wallpaperAlbumDao: WallpaperAlbumDao,
    private val preferencesRepository: SyncSettingsStore,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : WallpaperRepository {

    private val seedMutex = Mutex()
    private val syncMutex = Mutex()
    private val expiredRefreshMutex = Mutex()

    @Volatile
    private var lastExpiredRefreshAttemptMs: Long = 0L

    override fun observeWallpapers(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeEnabledWallpapers(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeEnabled().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeAlbums(): Flow<List<WallpaperAlbum>> {
        return wallpaperAlbumDao.observeAll().map { entities ->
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

    override suspend fun ensureDefaultAlbumsSeeded() {
        withContext(Dispatchers.IO) {
            seedMutex.withLock {
                if (wallpaperAlbumDao.count() == 0) {
                    val defaults = WallpaperAlbum.defaults().map { it.toEntity() }
                    wallpaperAlbumDao.upsertAll(defaults)
                }
            }
        }
    }

    override suspend fun getOldestEnabledAlbumSyncTimeMs(): Long? {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            val enabledAlbums = wallpaperAlbumDao.getEnabled()
            if (enabledAlbums.isEmpty()) return@withContext null
            if (enabledAlbums.any { it.lastSyncedAtMs == null || it.itemCount == 0 }) {
                return@withContext null
            }
            enabledAlbums.mapNotNull { it.lastSyncedAtMs }.minOrNull()
        }
    }

    override suspend fun syncIfDue(maxAgeMs: Long): AutoSyncOutcome {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            val enabledAlbums = wallpaperAlbumDao.getEnabled()
            if (enabledAlbums.isEmpty()) {
                return@withContext AutoSyncOutcome(
                    didSync = false,
                    newWallpapersCount = 0,
                    totalWallpapers = 0,
                    syncedAtMs = null,
                )
            }

            val now = clockMs()
            val needsSync = enabledAlbums.any { album ->
                val lastSynced = album.lastSyncedAtMs
                lastSynced == null || album.itemCount == 0 || (now - lastSynced) >= maxAgeMs
            }

            if (!needsSync) {
                val cachedCount = wallpaperDao.observeEnabled().first().distinctBy { it.baseUrl }.size
                return@withContext AutoSyncOutcome(
                    didSync = false,
                    newWallpapersCount = 0,
                    totalWallpapers = cachedCount,
                    syncedAtMs = enabledAlbums.mapNotNull { it.lastSyncedAtMs }.maxOrNull(),
                )
            }

            val beforeBaseUrls = wallpaperDao.observeEnabled().first().map { it.baseUrl }.toSet()
            val result = syncAllEnabledAlbums()
            val afterBaseUrls = wallpaperDao.observeEnabled().first().map { it.baseUrl }.toSet()
            val addedCount = (afterBaseUrls - beforeBaseUrls).size

            AutoSyncOutcome(
                didSync = result.succeededAlbums > 0,
                newWallpapersCount = addedCount,
                totalWallpapers = afterBaseUrls.size,
                syncedAtMs = result.syncedAtMs,
            )
        }
    }

    override suspend fun syncIfStale(maxAgeMs: Long): Boolean {
        return syncIfDue(maxAgeMs).didSync
    }

    override suspend fun syncAlbum(urlOverride: String?): Result<AlbumSyncResult> {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            if (!urlOverride.isNullOrBlank()) {
                val trimmed = urlOverride.trim()
                val existing = wallpaperAlbumDao.getAll().firstOrNull {
                    it.url.equals(trimmed, ignoreCase = true)
                }
                if (existing != null) {
                    return@withContext syncSingleAlbum(existing.id)
                }
                val tempAlbum = WallpaperAlbumEntity(
                    id = WallpaperAlbum.DEFAULT_ALBUM_1_ID,
                    name = WallpaperAlbum.DEFAULT_ALBUM_1_NAME,
                    url = trimmed,
                    isEnabled = true,
                    isDefault = true,
                    sortOrder = 0,
                    lastSyncedAtMs = null,
                    itemCount = 0,
                    lastError = null,
                )
                return@withContext syncMutex.withLock {
                    fetchAndPersistSingleAlbum(tempAlbum, updateAlbumTable = false)
                }
            }

            val firstEnabled = wallpaperAlbumDao.getEnabled().firstOrNull()
                ?: return@withContext Result.failure(IllegalStateException("No enabled albums configured."))
            syncSingleAlbum(firstEnabled.id)
        }
    }

    override suspend fun syncSingleAlbum(albumId: String): Result<AlbumSyncResult> {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            syncMutex.withLock {
                val album = wallpaperAlbumDao.getById(albumId)
                    ?: return@withLock Result.failure(IllegalArgumentException("Album not found."))
                fetchAndPersistSingleAlbum(album, updateAlbumTable = true)
            }
        }
    }

    override suspend fun syncAllEnabledAlbums(): MultiAlbumSyncResult {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            syncMutex.withLock {
                val enabledAlbums = wallpaperAlbumDao.getEnabled().sortedBy { it.sortOrder }
                if (enabledAlbums.isEmpty()) {
                    return@withLock MultiAlbumSyncResult(
                        totalAlbumsAttempted = 0,
                        succeededAlbums = 0,
                        failedAlbums = emptyList(),
                        totalWallpapers = 0,
                        syncedAtMs = clockMs(),
                    )
                }

                // Fetch & parse all enabled albums concurrently
                val fetchResults = coroutineScope {
                    enabledAlbums.map { album ->
                        async {
                            album to runCatching { fetchAndParse(album.url) }
                        }
                    }.awaitAll()
                }

                val syncedAtMs = clockMs()
                var succeeded = 0
                var totalStored = 0
                val failedAlbums = mutableListOf<Pair<String, String>>()

                for ((album, result) in fetchResults) {
                    result
                        .onSuccess { (_, parsedAlbum) ->
                            val entities = parsedAlbum.items.map { item ->
                                item.toEntity(album.id, album.name)
                            }
                            val storedCount = wallpaperDao.replaceAlbumItemsPreservingFavorites(
                                albumId = album.id,
                                freshItems = entities,
                            )
                            wallpaperAlbumDao.updateSyncSuccess(
                                id = album.id,
                                syncedAtMs = syncedAtMs,
                                itemCount = storedCount,
                            )
                            succeeded++
                            totalStored += storedCount
                        }
                        .onFailure { error ->
                            val msg = error.message ?: "Failed to sync album"
                            wallpaperAlbumDao.updateSyncError(album.id, msg)
                            failedAlbums.add(album.name to msg)
                            totalStored += album.itemCount
                        }
                }

                if (succeeded > 0) {
                    preferencesRepository.updateSyncMetadata(
                        syncedAtMs = syncedAtMs,
                        albumTitle = enabledAlbums.first().name,
                        albumUrl = enabledAlbums.first().url,
                    )
                }

                MultiAlbumSyncResult(
                    totalAlbumsAttempted = enabledAlbums.size,
                    succeededAlbums = succeeded,
                    failedAlbums = failedAlbums,
                    totalWallpapers = totalStored,
                    syncedAtMs = syncedAtMs,
                )
            }
        }
    }

    override suspend fun addAlbum(name: String, url: String): Result<WallpaperAlbum> {
        return withContext(Dispatchers.IO) {
            ensureDefaultAlbumsSeeded()
            runCatching {
                val trimmedUrl = url.trim()
                val validated = trimmedUrl.toHttpUrlOrNull()
                if (validated == null || (validated.scheme != "https" && validated.scheme != "http")) {
                    throw IllegalArgumentException("Please enter a valid http/https Google Photos album link.")
                }

                val existingAlbums = wallpaperAlbumDao.getAll()
                if (existingAlbums.any { it.url.equals(trimmedUrl, ignoreCase = true) }) {
                    throw IllegalArgumentException("This album URL has already been added.")
                }

                val (_, parsedAlbum) = fetchAndParse(trimmedUrl)
                val resolvedName = name.trim()
                    .ifBlank { parsedAlbum.title?.trim().orEmpty() }
                    .ifBlank { "Album ${existingAlbums.size + 1}" }

                val nextSortOrder = (existingAlbums.maxOfOrNull { it.sortOrder } ?: -1) + 1
                val newEntity = WallpaperAlbumEntity(
                    id = "album_${UUID.randomUUID().toString().take(8)}",
                    name = resolvedName,
                    url = trimmedUrl,
                    isEnabled = true,
                    isDefault = false,
                    sortOrder = nextSortOrder,
                    lastSyncedAtMs = null,
                    itemCount = 0,
                    lastError = null,
                )

                val syncedAtMs = clockMs()
                wallpaperAlbumDao.upsert(newEntity)

                val entities = parsedAlbum.items.map { item ->
                    item.toEntity(newEntity.id, newEntity.name)
                }

                val storedCount = wallpaperDao.replaceAlbumItemsPreservingFavorites(
                    albumId = newEntity.id,
                    freshItems = entities,
                )
                wallpaperAlbumDao.updateSyncSuccess(newEntity.id, syncedAtMs, storedCount)

                newEntity.copy(
                    lastSyncedAtMs = syncedAtMs,
                    itemCount = storedCount,
                ).toDomain()
            }
        }
    }

    override suspend fun renameAlbum(albumId: String, newName: String) {
        withContext(Dispatchers.IO) {
            val cleaned = newName.trim()
            if (cleaned.isEmpty()) return@withContext
            wallpaperAlbumDao.updateName(albumId, cleaned)
            wallpaperDao.updateAlbumNameForAlbum(albumId, cleaned)
        }
    }

    override suspend fun updateAlbumUrl(albumId: String, newUrl: String) {
        withContext(Dispatchers.IO) {
            val trimmed = newUrl.trim()
            val parsed = trimmed.toHttpUrlOrNull() ?: return@withContext
            if (parsed.scheme != "https" && parsed.scheme != "http") return@withContext
            wallpaperAlbumDao.updateUrl(albumId, trimmed)
        }
    }

    override suspend fun setAlbumEnabled(albumId: String, enabled: Boolean) {
        withContext(Dispatchers.IO) {
            wallpaperAlbumDao.setEnabled(albumId, enabled)
        }
    }

    override suspend fun removeAlbum(albumId: String) {
        withContext(Dispatchers.IO) {
            val album = wallpaperAlbumDao.getById(albumId) ?: return@withContext
            if (album.isDefault) return@withContext
            wallpaperDao.deleteByAlbumId(albumId)
            wallpaperAlbumDao.deleteById(albumId)
        }
    }

    override suspend fun updateMetadataFromOriginal(
        wallpaperId: String,
        width: Int,
        height: Int,
        title: String?,
    ) {
        withContext(Dispatchers.IO) {
            val existing = wallpaperDao.getById(wallpaperId) ?: return@withContext
            val nextWidth = if (existing.width > 0) existing.width else width.coerceAtLeast(0)
            val nextHeight = if (existing.height > 0) existing.height else height.coerceAtLeast(0)
            val nextTitle = existing.title.ifBlank { title.orEmpty().trim() }
            val nextLabel = existing.resolutionLabel.ifBlank {
                computeResolutionLabel(nextWidth, nextHeight)
            }
            val nextTags = WallpaperCategorizer.encodeTags(
                WallpaperCategorizer.classify(
                    title = nextTitle,
                    albumName = existing.albumName,
                    width = nextWidth,
                    height = nextHeight,
                    resolutionLabel = nextLabel,
                    darknessScore = existing.darknessScore,
                )
            )
            if (
                nextWidth != existing.width ||
                nextHeight != existing.height ||
                nextTitle != existing.title ||
                nextLabel != existing.resolutionLabel ||
                nextTags != existing.categoryTags
            ) {
                wallpaperDao.updateDimensionsAndTitle(
                    id = wallpaperId,
                    width = nextWidth,
                    height = nextHeight,
                    resolutionLabel = nextLabel,
                    title = nextTitle,
                    categoryTags = nextTags,
                )
            }
        }
    }

    override suspend fun updateDarknessScore(wallpaperId: String, darknessScore: Float) {
        withContext(Dispatchers.IO) {
            val existing = wallpaperDao.getById(wallpaperId) ?: return@withContext
            val clamped = darknessScore.coerceIn(0f, 1f)
            val tags = WallpaperCategorizer.encodeTags(
                WallpaperCategorizer.classify(
                    title = existing.title,
                    albumName = existing.albumName,
                    width = existing.width,
                    height = existing.height,
                    resolutionLabel = existing.resolutionLabel,
                    darknessScore = clamped,
                )
            )
            wallpaperDao.updateCategoryAnalysis(
                id = wallpaperId,
                darknessScore = clamped,
                categoryTags = tags,
            )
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

        return syncAllEnabledAlbums().succeededAlbums > 0
    }

    override suspend fun toggleFavorite(id: String) {
        withContext(Dispatchers.IO) {
            val current = wallpaperDao.getById(id) ?: return@withContext
            wallpaperDao.setFavorite(id, !current.isFavorite)
        }
    }

    private suspend fun fetchAndPersistSingleAlbum(
        album: WallpaperAlbumEntity,
        updateAlbumTable: Boolean,
    ): Result<AlbumSyncResult> {
        return runCatching {
            val (resolvedUrl, parsedAlbum) = fetchAndParse(album.url)
            val entities = parsedAlbum.items.map { item ->
                item.toEntity(album.id, album.name)
            }

            val storedCount = wallpaperDao.replaceAlbumItemsPreservingFavorites(
                albumId = album.id,
                freshItems = entities,
            )
            val syncedAtMs = clockMs()
            if (updateAlbumTable) {
                wallpaperAlbumDao.updateSyncSuccess(album.id, syncedAtMs, storedCount)
            }
            preferencesRepository.updateSyncMetadata(
                syncedAtMs = syncedAtMs,
                albumTitle = parsedAlbum.title ?: album.name,
                albumUrl = album.url,
            )

            AlbumSyncResult(
                totalCount = storedCount,
                albumTitle = parsedAlbum.title ?: album.name,
                syncedAtMs = syncedAtMs,
                resolvedUrl = resolvedUrl,
            )
        }.onFailure { error ->
            if (updateAlbumTable) {
                wallpaperAlbumDao.updateSyncError(album.id, error.message ?: "Failed to sync album")
            }
        }
    }

    private fun ParsedAlbumItem.toEntity(albumId: String, albumName: String): WallpaperEntity {
        val tags = WallpaperCategorizer.encodeTags(
            WallpaperCategorizer.classify(
                title = title,
                albumName = albumName,
                width = width,
                height = height,
                resolutionLabel = resolutionLabel,
                darknessScore = -1f,
            )
        )
        return WallpaperEntity(
            id = id,
            baseUrl = baseUrl,
            thumbnailUrl = thumbnailUrl,
            originalUrl = originalUrl,
            width = width,
            height = height,
            createdAtMs = createdAtMs,
            addedAtMs = addedAtMs,
            sortOrder = sortOrder,
            isFavorite = false,
            albumId = albumId,
            albumName = albumName,
            title = title,
            resolutionLabel = resolutionLabel,
            categoryTags = tags,
            darknessScore = -1f,
        )
    }

    private fun fetchAndParse(rawUrl: String): Pair<String, ParsedAlbum> {
        val (resolvedUrl, html) = fetchAlbumHtmlFollowingAllRedirects(rawUrl)
        val parsedAlbum = GooglePhotosHtmlParser.parse(html)
        if (parsedAlbum.items.isEmpty()) {
            throw IOException("No wallpapers found at this link. Make sure it is a public shared Google Photos album.")
        }
        return resolvedUrl to parsedAlbum
    }

    private fun fetchAlbumHtmlFollowingAllRedirects(rawUrl: String): Pair<String, String> {
        var currentUrl = rawUrl.trim()
        repeat(MAX_META_REFRESH_HOPS + 1) { hop ->
            val parsedUrl = currentUrl.toHttpUrlOrNull()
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

            val metaRedirect = if (hop < MAX_META_REFRESH_HOPS && !html.contains("AF_initDataCallback")) {
                GooglePhotosHtmlParser.extractMetaRefreshUrl(html)
            } else {
                null
            }

            if (metaRedirect != null && metaRedirect != resolvedUrl) {
                currentUrl = metaRedirect
            } else {
                return resolvedUrl to html
            }
        }
        throw IOException("Too many redirects while loading Google Photos album.")
    }

    companion object {
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val EXPIRED_REFRESH_COOLDOWN_MS = 30_000L
        private const val MAX_META_REFRESH_HOPS = 3
    }
}
