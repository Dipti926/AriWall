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
import com.dipti.ariwall.domain.model.VisualAnalysis
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.computeResolutionLabel
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl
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
    private val dueCheckMutex = Mutex()
    private val expiredRefreshMutex = Mutex()

    @Volatile
    private var lastExpiredRefreshAttemptMs: Long = 0L

    @Volatile
    private var lastExpiredRefreshSucceeded: Boolean = false

    override fun observeWallpapers(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }.flowOn(Dispatchers.Default)
    }

    override fun observeEnabledWallpapers(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeEnabled().map { entities ->
            entities.map { it.toDomain() }
        }.flowOn(Dispatchers.Default)
    }

    override fun observeAlbums(): Flow<List<WallpaperAlbum>> {
        return wallpaperAlbumDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeFavorites(): Flow<List<Wallpaper>> {
        return wallpaperDao.observeFavorites().map { entities ->
            entities.map { it.toDomain() }
        }.flowOn(Dispatchers.Default)
    }

    override fun observeWallpaper(id: String): Flow<Wallpaper?> {
        return wallpaperDao.observeById(id).map { it?.toDomain() }
    }

    override fun observeTotalCount(): Flow<Int> =
        wallpaperDao.observeTotalCount().distinctUntilChanged()

    override fun observeEnabledCount(): Flow<Int> =
        wallpaperDao.observeEnabledCount().distinctUntilChanged()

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
        // Serialised so that a second caller waits, then sees the albums are fresh, instead of
        // downloading every page again.
        return dueCheckMutex.withLock { syncIfDueLocked(maxAgeMs) }
    }

    private suspend fun syncIfDueLocked(maxAgeMs: Long): AutoSyncOutcome {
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
            val result = syncEnabledAlbums(forceFull = false)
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

    override suspend fun syncAllEnabledAlbums(): MultiAlbumSyncResult = syncEnabledAlbums(forceFull = true)

    private suspend fun syncEnabledAlbums(forceFull: Boolean): MultiAlbumSyncResult {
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
                            album to runCatching { fetchAlbum(album, forceFull) }
                        }
                    }.awaitAll()
                }

                val syncedAtMs = clockMs()
                var succeeded = 0
                var totalStored = 0
                val failedAlbums = mutableListOf<Pair<String, String>>()

                for ((album, result) in fetchResults) {
                    result
                        .onSuccess { fetched ->
                            val storedCount = persistFetchedAlbum(album, fetched, syncedAtMs)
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

                val firstPage = fetchFirstPage(trimmedUrl)
                val parsedAlbum = firstPage.album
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

                val fetched = fetchRemainingPages(newEntity, firstPage)
                val storedCount = persistFetchedAlbum(newEntity, fetched, syncedAtMs)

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

    override suspend fun updateVisualAnalyses(analyses: List<VisualAnalysis>) {
        if (analyses.isEmpty()) return
        withContext(Dispatchers.IO) { wallpaperDao.applyVisualAnalyses(analyses) }
    }

    override suspend fun refreshIfLinkExpired(httpCode: Int): Boolean {
        if (httpCode != 403 && httpCode != 404) return false

        val shouldRefresh = expiredRefreshMutex.withLock {
            val now = clockMs()
            if (lastExpiredRefreshAttemptMs != 0L && now - lastExpiredRefreshAttemptMs < EXPIRED_REFRESH_COOLDOWN_MS) {
                false
            } else {
                lastExpiredRefreshAttemptMs = now
                true
            }
        }
        if (!shouldRefresh) return lastExpiredRefreshSucceeded

        return (syncAllEnabledAlbums().succeededAlbums > 0).also { lastExpiredRefreshSucceeded = it }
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
            val fetched = fetchAlbum(album, forceFull = true)
            val parsedAlbum = fetched.album
            val syncedAtMs = clockMs()
            val storedCount = persistFetchedAlbum(album, fetched, syncedAtMs, updateAlbumTable)
            preferencesRepository.updateSyncMetadata(
                syncedAtMs = syncedAtMs,
                albumTitle = parsedAlbum.title ?: album.name,
                albumUrl = album.url,
            )

            AlbumSyncResult(
                totalCount = storedCount,
                albumTitle = parsedAlbum.title ?: album.name,
                syncedAtMs = syncedAtMs,
                resolvedUrl = fetched.resolvedUrl,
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

    private class FetchedAlbum(
        val resolvedUrl: String,
        val album: ParsedAlbum,
        /** False when paging stopped early, so photos missing from [album] may still exist. */
        val isComplete: Boolean,
        /** True when a quick check found nothing new and the stored rows can stay as they are. */
        val isUnchanged: Boolean = false,
    )

    private suspend fun persistFetchedAlbum(
        album: WallpaperAlbumEntity,
        fetched: FetchedAlbum,
        syncedAtMs: Long,
        updateAlbumTable: Boolean = true,
    ): Int {
        val storedCount = if (fetched.isUnchanged) {
            album.itemCount
        } else {
            storeItems(album, fetched.album.items, keepMissing = !fetched.isComplete)
        }
        if (updateAlbumTable) {
            wallpaperAlbumDao.updateSyncSuccess(album.id, syncedAtMs, storedCount)
            if (fetched.isComplete && !fetched.isUnchanged) {
                wallpaperAlbumDao.updateFullSync(album.id, syncedAtMs)
            }
        }
        return storedCount
    }

    private suspend fun storeItems(
        album: WallpaperAlbumEntity,
        items: List<ParsedAlbumItem>,
        keepMissing: Boolean,
    ): Int = wallpaperDao.replaceAlbumItemsPreservingFavorites(
        albumId = album.id,
        freshItems = items.map { it.toEntity(album.id, album.name) },
        keepMissing = keepMissing,
    )

    private suspend fun fetchAlbum(album: WallpaperAlbumEntity, forceFull: Boolean): FetchedAlbum {
        val firstPage = fetchFirstPage(album.url)
        if (!forceFull && canSkipRemainingPages(album, firstPage)) {
            return FetchedAlbum(firstPage.resolvedUrl, firstPage.album, isComplete = true, isUnchanged = true)
        }
        return fetchRemainingPages(album, firstPage)
    }

    /**
     * Albums list their newest photos first, so when the whole first page is already stored there
     * is nothing new. Every page is still re-read once a day to pick up deletions and back-dated photos.
     */
    private suspend fun canSkipRemainingPages(album: WallpaperAlbumEntity, firstPage: FetchedAlbum): Boolean {
        if (firstPage.isComplete || album.itemCount == 0) return false
        val lastFull = album.lastFullSyncAtMs ?: return false
        if (clockMs() - lastFull >= FULL_SYNC_INTERVAL_MS) return false
        val stored = wallpaperDao.getByAlbumId(album.id).mapTo(HashSet()) { it.baseUrl }
        stored.addAll(wallpaperDao.getBaseUrlsExcludingAlbum(album.id))
        return firstPage.album.items.all { it.baseUrl in stored }
    }

    private fun fetchFirstPage(rawUrl: String): FetchedAlbum {
        val (resolvedUrl, html) = fetchAlbumHtmlFollowingAllRedirects(rawUrl)
        val parsedAlbum = GooglePhotosHtmlParser.parse(html)
        if (parsedAlbum.items.isEmpty()) {
            throw IOException("No wallpapers found at this link. Make sure it is a public shared Google Photos album.")
        }
        val isPageable = parsedAlbum.nextPageToken != null &&
            parsedAlbum.mediaKey != null &&
            resolvedUrl.toHttpUrlOrNull()?.queryParameter("key") != null
        return FetchedAlbum(resolvedUrl, parsedAlbum, isComplete = !isPageable)
    }

    private suspend fun fetchRemainingPages(album: WallpaperAlbumEntity, firstPage: FetchedAlbum): FetchedAlbum {
        if (firstPage.isComplete) return firstPage
        val pageUrl = firstPage.resolvedUrl.toHttpUrlOrNull() ?: return firstPage
        val mediaKey = firstPage.album.mediaKey ?: return firstPage
        val authKey = pageUrl.queryParameter("key")

        // Show the first photos right away when there is little or nothing on screen yet.
        if (wallpaperDao.getByAlbumId(album.id).size < firstPage.album.items.size) {
            storeItems(album, firstPage.album.items, keepMissing = true)
        }

        val items = firstPage.album.items.toMutableList()
        val seenBaseUrls = items.mapTo(HashSet()) { it.baseUrl }
        var token = firstPage.album.nextPageToken
        var pagesRead = 0
        while (token != null && pagesRead < MAX_EXTRA_PAGES) {
            currentCoroutineContext().ensureActive()
            val page = fetchPageWithRetry(pageUrl, mediaKey, token, authKey) ?: break
            page.items.forEach { item ->
                if (seenBaseUrls.add(item.baseUrl)) items.add(item.copy(sortOrder = items.size))
            }
            pagesRead++
            token = page.nextPageToken?.takeIf { it != token }
        }
        return FetchedAlbum(
            resolvedUrl = firstPage.resolvedUrl,
            album = firstPage.album.copy(items = items, nextPageToken = token),
            isComplete = token == null,
        )
    }

    private suspend fun fetchPageWithRetry(
        albumUrl: HttpUrl,
        mediaKey: String,
        pageToken: String,
        authKey: String?,
    ): ParsedAlbum? {
        repeat(PAGE_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(PAGE_RETRY_DELAY_MS * attempt)
            try {
                fetchPage(albumUrl, mediaKey, pageToken, authKey)?.let { return it }
            } catch (_: IOException) {
                // Retried below; if it keeps failing the pages read so far are still kept.
            }
        }
        return null
    }

    private fun fetchPage(
        albumUrl: HttpUrl,
        mediaKey: String,
        pageToken: String,
        authKey: String?,
    ): ParsedAlbum? {
        val endpoint = albumUrl.newBuilder()
            .encodedPath("/_/PhotosUi/data/batchexecute")
            .query(null)
            .addQueryParameter("rpcids", GooglePhotosHtmlParser.PAGE_RPC_ID)
            .addQueryParameter("rt", "c")
            .build()
        val form = FormBody.Builder()
            .add("f.req", GooglePhotosHtmlParser.buildPageRequest(mediaKey, pageToken, authKey))
            .build()
        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .post(form)
            .build()
        return okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Album page request failed with HTTP ${response.code}")
            response.body?.string()?.let(GooglePhotosHtmlParser::parsePageResponse)
        }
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
        private const val EXPIRED_REFRESH_COOLDOWN_MS = 120_000L
        private const val FULL_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L

        /** Google caps shared albums at 20,000 items, which is under 70 pages of 300. */
        private const val MAX_EXTRA_PAGES = 70
        private const val PAGE_ATTEMPTS = 3
        private const val PAGE_RETRY_DELAY_MS = 800L
        private const val MAX_META_REFRESH_HOPS = 3
    }
}
