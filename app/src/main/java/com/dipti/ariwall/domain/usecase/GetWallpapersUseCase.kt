package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class WallpaperQuery(
    val searchQuery: String = "",
    val albumId: String? = null,
    val resolutionFilter: ResolutionFilter = ResolutionFilter.ALL,
    val sortRecentFirst: Boolean = false,
)

class GetWallpapersUseCase(
    private val repository: WallpaperRepository,
) {
    operator fun invoke(query: WallpaperQuery): Flow<List<Wallpaper>> {
        return repository.observeEnabledWallpapers().map { wallpapers ->
            filterAndSearch(wallpapers, query)
        }
    }

    operator fun invoke(filter: WallpaperFilter): Flow<List<Wallpaper>> {
        return repository.observeEnabledWallpapers().map { wallpapers ->
            applyFilter(wallpapers, filter)
        }
    }

    companion object {
        fun filterAndSearch(
            wallpapers: List<Wallpaper>,
            query: WallpaperQuery,
        ): List<Wallpaper> {
            val deduplicated = wallpapers.distinctBy { it.baseUrl }

            val byAlbum = if (!query.albumId.isNullOrBlank()) {
                deduplicated.filter { it.albumId == query.albumId }
            } else {
                deduplicated
            }

            val byResolution = when (query.resolutionFilter) {
                ResolutionFilter.ALL -> byAlbum
                ResolutionFilter.UHD_4K -> byAlbum.filter { it.effectiveResolutionLabel == "4K" }
                ResolutionFilter.QHD_2K -> byAlbum.filter { it.effectiveResolutionLabel == "2K / QHD" }
                ResolutionFilter.FULL_HD -> byAlbum.filter { it.effectiveResolutionLabel == "FHD" }
                ResolutionFilter.PORTRAIT_ONLY -> byAlbum.filter {
                    it.isPortrait || (it.width == 0 && it.height == 0)
                }
            }

            val tokens = query.searchQuery
                .trim()
                .lowercase()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }

            val searched = if (tokens.isEmpty()) {
                byResolution
            } else {
                byResolution.filter { wallpaper ->
                    val haystack = buildSearchHaystack(wallpaper)
                    tokens.all { token -> haystack.contains(token) }
                }
            }

            return if (query.sortRecentFirst) {
                searched.sortedWith(
                    compareByDescending<Wallpaper> { it.latestTimestampMs }
                        .thenBy { it.sortOrder }
                )
            } else {
                searched
            }
        }

        private fun buildSearchHaystack(wallpaper: Wallpaper): String {
            val parts = mutableListOf<String>()
            if (wallpaper.albumName.isNotBlank()) parts.add(wallpaper.albumName.lowercase())
            if (wallpaper.title.isNotBlank()) parts.add(wallpaper.title.lowercase())

            if (wallpaper.width > 0 && wallpaper.height > 0) {
                parts.add("${wallpaper.width}x${wallpaper.height}")
                parts.add("${wallpaper.width}×${wallpaper.height}")
            }

            when {
                wallpaper.isPortrait -> parts.add("portrait vertical phone tall")
                wallpaper.isLandscape -> parts.add("landscape horizontal wide desktop")
                wallpaper.isSquare -> parts.add("square")
            }

            when (wallpaper.effectiveResolutionLabel) {
                "4K" -> parts.add("4k 4k+ uhd 2160p ultra hd")
                "2K / QHD" -> parts.add("2k qhd 1440p quad hd")
                "FHD" -> parts.add("fhd full hd fullhd 1080p")
                "HD" -> parts.add("hd 720p")
            }

            return parts.joinToString(" ")
        }

        fun applyFilter(wallpapers: List<Wallpaper>, filter: WallpaperFilter): List<Wallpaper> {
            return when (filter) {
                WallpaperFilter.ALL -> wallpapers.sortedBy { it.sortOrder }
                WallpaperFilter.PORTRAIT -> wallpapers
                    .filter { it.isPortrait || (it.width == 0 && it.height == 0) }
                    .sortedBy { it.sortOrder }
                WallpaperFilter.RECENT -> wallpapers
                    .sortedWith(
                        compareByDescending<Wallpaper> { it.latestTimestampMs }
                            .thenBy { it.sortOrder }
                    )
            }
        }
    }
}
