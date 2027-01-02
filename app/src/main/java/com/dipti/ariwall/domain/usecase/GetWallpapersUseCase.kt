package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class WallpaperQuery(
    val searchQuery: String = "",
    val albumId: String? = null,
    val category: WallpaperCategory? = null,
    val resolutionFilter: ResolutionFilter = ResolutionFilter.ALL,
    val sortRecentFirst: Boolean = false,
    /** Lists wallpapers that suit a tall phone screen before square and landscape ones. */
    val portraitFirst: Boolean = false,
)

class GetWallpapersUseCase(
    private val repository: WallpaperRepository,
) {
    operator fun invoke(query: WallpaperQuery): Flow<List<Wallpaper>> {
        return repository.observeWallpapers().map { wallpapers ->
            filterAndSearch(wallpapers, query)
        }.flowOn(Dispatchers.Default)
    }

    operator fun invoke(filter: WallpaperFilter): Flow<List<Wallpaper>> {
        return repository.observeWallpapers().map { wallpapers ->
            applyFilter(wallpapers, filter)
        }
    }

    companion object {
        private val WHITESPACE = Regex("\\s+")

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

            val byCategory = if (query.category != null) {
                byAlbum.filter { query.category in it.categories }
            } else {
                byAlbum
            }

            val byResolution = when (query.resolutionFilter) {
                ResolutionFilter.ALL -> byCategory
                ResolutionFilter.UHD_4K -> byCategory.filter { it.effectiveResolutionLabel == "4K" }
                ResolutionFilter.QHD_2K -> byCategory.filter { it.effectiveResolutionLabel == "2K / QHD" }
                ResolutionFilter.FULL_HD -> byCategory.filter { it.effectiveResolutionLabel == "FHD" }
                ResolutionFilter.PORTRAIT_ONLY -> byCategory.filter {
                    it.isPortrait || (it.width == 0 && it.height == 0)
                }
            }

            val tokens = query.searchQuery
                .trim()
                .lowercase()
                .split(WHITESPACE)
                .filter { it.isNotEmpty() }

            val searched = if (tokens.isEmpty()) {
                byResolution
            } else {
                byResolution.filter { wallpaper ->
                    val haystack = buildSearchHaystack(wallpaper)
                    tokens.all { token -> haystack.contains(token) }
                }
            }

            val sorted = if (query.sortRecentFirst) {
                searched.sortedWith(
                    compareByDescending<Wallpaper> { it.latestTimestampMs }
                        .thenBy { it.sortOrder }
                )
            } else {
                searched
            }
            return if (query.portraitFirst) {
                PhoneFit.rank(sorted, liftDark = !query.sortRecentFirst)
            } else {
                sorted
            }
        }

        private fun buildSearchHaystack(wallpaper: Wallpaper): String {
            val parts = mutableListOf<String>()
            parts.add(wallpaper.source.shortLabel.lowercase())
            parts.add(wallpaper.source.displayName.lowercase())
            if (wallpaper.albumName.isNotBlank()) parts.add(wallpaper.albumName.lowercase())
            if (wallpaper.title.isNotBlank()) parts.add(wallpaper.title.lowercase())
            if (!wallpaper.folderCategory.isNullOrBlank()) parts.add(wallpaper.folderCategory.lowercase())
            if (!wallpaper.authorName.isNullOrBlank()) parts.add(wallpaper.authorName.lowercase())

            wallpaper.categories.forEach { category ->
                parts.add(category.title.lowercase())
                parts.add(category.id.replace('_', ' '))
            }

            if (wallpaper.width > 0 && wallpaper.height > 0) {
                parts.add("${wallpaper.width}x${wallpaper.height}")
                parts.add("${wallpaper.width}×${wallpaper.height}")
            }

            when {
                wallpaper.isPortrait -> parts.add("portrait vertical phone tall")
                wallpaper.isLandscape -> parts.add("landscape horizontal wide widescreen desktop")
                wallpaper.isSquare -> parts.add("square")
            }

            when (wallpaper.effectiveResolutionLabel) {
                "4K" -> parts.add("4k 4k+ uhd 2160p ultra hd")
                "2K / QHD" -> parts.add("2k qhd 1440p quad hd")
                "FHD" -> parts.add("fhd full hd fullhd 1080p")
                "HD" -> parts.add("hd 720p")
            }

            if (wallpaper.darknessScore >= 0.72f) {
                parts.add("amoled oled pitch black dark moody night")
            } else if (wallpaper.darknessScore in 0.55f..0.72f) {
                parts.add("dark moody dim evening")
            } else if (wallpaper.darknessScore in 0f..0.32f) {
                parts.add("bright light airy vibrant colorful day")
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
