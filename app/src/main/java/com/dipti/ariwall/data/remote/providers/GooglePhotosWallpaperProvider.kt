package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serves the synced albums as a paged, portrait-first feed.
 *
 * Pages are cut from an ordering fixed when page 1 is requested, because darkness scores and
 * album syncs keep changing the stored rows while the user scrolls. Photos that arrive later are
 * merged only into the part that has not been handed out yet.
 */
class GooglePhotosWallpaperProvider(
    private val wallpaperRepository: WallpaperRepository,
    private val syncScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.GOOGLE_PHOTOS

    private class Snapshot(
        val filter: SourceQueryFilter,
        val ordered: List<Wallpaper>,
        val sourceCount: Int,
    )

    private val snapshotMutex = Mutex()
    private var snapshot: Snapshot? = null

    override fun isReady(config: ProviderConfig): Boolean = config.isSourceEnabled(source)

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = runCatching {
        if (page == 1 && loadAlbumPhotos().isEmpty()) {
            awaitFirstPhotos()
        }
        val fromIndex = ((page - 1) * pageSize).coerceAtLeast(0)
        val ordered = snapshotMutex.withLock { resolveOrder(page, fromIndex, filter.copy(forceRefresh = false)) }
        ordered.drop(fromIndex).take(pageSize)
    }

    private suspend fun resolveOrder(page: Int, servedCount: Int, filter: SourceQueryFilter): List<Wallpaper> {
        val count = wallpaperRepository.observeEnabledCount().first()
        val current = snapshot
        val next = when {
            page == 1 || current == null || current.filter != filter ->
                Snapshot(filter, orderedFor(filter), count)
            current.sourceCount != count -> {
                val served = current.ordered.take(servedCount)
                val servedIds = served.mapTo(HashSet()) { it.id }
                val servedUrls = served.mapTo(HashSet()) { it.baseUrl }
                val rest = orderedFor(filter).filter { it.id !in servedIds && it.baseUrl !in servedUrls }
                Snapshot(filter, served + rest, count)
            }
            else -> current
        }
        snapshot = next
        return next.ordered
    }

    private suspend fun orderedFor(filter: SourceQueryFilter): List<Wallpaper> {
        val searched = GetWallpapersUseCase.filterAndSearch(
            wallpapers = loadAlbumPhotos(),
            query = WallpaperQuery(
                searchQuery = filter.searchQuery,
                albumId = filter.albumId,
                sortRecentFirst = filter.sortRecentFirst,
            ),
        )
        val filtered = searched.filter { wall ->
            val matches4k = !filter.fourKOnly || wall.effectiveResolutionLabel == "4K"
            val matchesOrientation = when (filter.orientation) {
                OrientationMode.ALL -> true
                OrientationMode.PORTRAIT -> wall.isPortrait || (wall.width == 0 && wall.height == 0)
                OrientationMode.LANDSCAPE -> wall.isLandscape
            }
            val matchesCategory = filter.categoryTag.isNullOrBlank() || run {
                val tag = filter.categoryTag.lowercase()
                wall.categoryTags.lowercase().contains(tag) ||
                    wall.title.lowercase().contains(tag) ||
                    wall.albumName.lowercase().contains(tag)
            }
            matches4k && matchesOrientation && matchesCategory
        }
        return if (filter.sortRecentFirst) {
            PhoneFit.rank(filtered, liftDark = false)
        } else {
            PhoneFit.rank(PhoneFit.interleaveAlbums(filtered))
        }
    }

    private suspend fun loadAlbumPhotos(): List<Wallpaper> =
        wallpaperRepository.observeEnabledWallpapers().first()
            .filter { it.source == WallpaperSource.GOOGLE_PHOTOS }

    /**
     * First launch: starts the full album sync but only waits for its first photos, so the feed
     * appears while the remaining pages keep loading in the background.
     */
    private suspend fun awaitFirstPhotos() {
        val sync = syncScope.launch {
            runCatching { wallpaperRepository.syncIfDue(WallpaperRepository.DEFAULT_STALE_INTERVAL_MS) }
        }
        coroutineScope {
            val firstPhotos = async {
                wallpaperRepository.observeEnabledWallpapers().first { it.isNotEmpty() }
            }
            select {
                firstPhotos.onAwait { }
                sync.onJoin { }
            }
            firstPhotos.cancel()
        }
    }
}
