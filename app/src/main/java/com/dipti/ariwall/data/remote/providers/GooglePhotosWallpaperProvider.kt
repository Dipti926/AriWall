package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.first

class GooglePhotosWallpaperProvider(
    private val wallpaperRepository: WallpaperRepository,
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.GOOGLE_PHOTOS

    override fun isReady(config: ProviderConfig): Boolean = config.isSourceEnabled(source)

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = runCatching {
        if (page == 1 && filter.forceRefresh) {
            wallpaperRepository.syncAllEnabledAlbums()
        }

        val existing = wallpaperRepository.observeEnabledWallpapers().first()
            .filter { it.source == WallpaperSource.GOOGLE_PHOTOS }
            .distinctBy { it.baseUrl }

        val items = if (page == 1 && existing.isEmpty()) {
            wallpaperRepository.ensureDefaultAlbumsSeeded()
            wallpaperRepository.syncAllEnabledAlbums()
            wallpaperRepository.observeEnabledWallpapers().first()
                .filter { it.source == WallpaperSource.GOOGLE_PHOTOS }
                .distinctBy { it.baseUrl }
        } else {
            existing
        }

        val filtered = items.filter { wall ->
            val matchesSearch = filter.searchQuery.isBlank() || run {
                val q = filter.searchQuery.trim().lowercase()
                wall.title.lowercase().contains(q) ||
                    wall.albumName.lowercase().contains(q) ||
                    wall.categoryTags.lowercase().contains(q) ||
                    wall.effectiveResolutionLabel.lowercase().contains(q)
            }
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
            matchesSearch && matches4k && matchesOrientation && matchesCategory
        }

        val fromIndex = ((page - 1) * pageSize).coerceAtLeast(0)
        if (fromIndex >= filtered.size) return@runCatching emptyList()
        val toIndex = (fromIndex + pageSize).coerceAtMost(filtered.size)
        filtered.subList(fromIndex, toIndex)
    }
}
