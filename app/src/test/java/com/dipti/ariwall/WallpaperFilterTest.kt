package com.dipti.ariwall

import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFilterTest {

    private val w4kPortrait = Wallpaper(
        id = "4k-p",
        baseUrl = "https://example.com/1",
        thumbnailUrl = "https://example.com/1=w600",
        originalUrl = "https://example.com/1=s0",
        width = 2160,
        height = 4096,
        createdAtMs = 100L,
        addedAtMs = 150L,
        sortOrder = 0,
        isFavorite = false,
        albumId = "a1",
        albumName = "Visual Vibes",
        title = "Alpine Peak",
        resolutionLabel = "4K",
    )

    private val w4kLandscape = Wallpaper(
        id = "4k-l",
        baseUrl = "https://example.com/2",
        thumbnailUrl = "https://example.com/2=w600",
        originalUrl = "https://example.com/2=s0",
        width = 3840,
        height = 2160,
        createdAtMs = 500L,
        addedAtMs = 600L,
        sortOrder = 1,
        isFavorite = false,
        albumId = "a2",
        albumName = "D O M Â",
        title = "Neon Desert",
        resolutionLabel = "4K",
    )

    private val w2kPortrait = Wallpaper(
        id = "2k-p",
        baseUrl = "https://example.com/3",
        thumbnailUrl = "https://example.com/3=w600",
        originalUrl = "https://example.com/3=s0",
        width = 1440,
        height = 3200,
        createdAtMs = 250L,
        addedAtMs = 300L,
        sortOrder = 2,
        isFavorite = true,
        albumId = "a1",
        albumName = "Visual Vibes",
        title = "Pastel Waves",
        resolutionLabel = "2K / QHD",
    )

    private val wFhdPortrait = Wallpaper(
        id = "fhd-p",
        baseUrl = "https://example.com/4",
        thumbnailUrl = "https://example.com/4=w600",
        originalUrl = "https://example.com/4=s0",
        width = 1080,
        height = 2340,
        createdAtMs = 400L,
        addedAtMs = 420L,
        sortOrder = 3,
        isFavorite = false,
        albumId = "a2",
        albumName = "D O M Â",
        title = "",
        resolutionLabel = "FHD",
    )

    private val sample = listOf(w4kPortrait, w4kLandscape, w2kPortrait, wFhdPortrait)

    @Test
    fun keywordSearchMatchesTitleAlbumResolutionAndOrientationTags() {
        assertEquals(
            listOf("4k-p"),
            GetWallpapersUseCase.filterAndSearch(sample, WallpaperQuery(searchQuery = "alpine")).map { it.id }
        )
        assertEquals(
            listOf("4k-l"),
            GetWallpapersUseCase.filterAndSearch(sample, WallpaperQuery(searchQuery = "wide uhd")).map { it.id }
        )
        assertEquals(
            listOf("2k-p"),
            GetWallpapersUseCase.filterAndSearch(sample, WallpaperQuery(searchQuery = "qhd vertical")).map { it.id }
        )
        assertEquals(
            listOf("fhd-p"),
            GetWallpapersUseCase.filterAndSearch(sample, WallpaperQuery(searchQuery = "1080p")).map { it.id }
        )
        assertEquals(
            listOf("4k-p", "2k-p"),
            GetWallpapersUseCase.filterAndSearch(sample, WallpaperQuery(searchQuery = "visual vibes")).map { it.id }
        )
    }

    @Test
    fun resolutionFilterChipsAndAlbumFilterCombineWithAndLogic() {
        assertEquals(
            listOf("4k-p", "4k-l"),
            GetWallpapersUseCase.filterAndSearch(
                sample,
                WallpaperQuery(resolutionFilter = ResolutionFilter.UHD_4K)
            ).map { it.id }
        )
        assertEquals(
            listOf("2k-p"),
            GetWallpapersUseCase.filterAndSearch(
                sample,
                WallpaperQuery(resolutionFilter = ResolutionFilter.QHD_2K)
            ).map { it.id }
        )
        assertEquals(
            listOf("fhd-p"),
            GetWallpapersUseCase.filterAndSearch(
                sample,
                WallpaperQuery(resolutionFilter = ResolutionFilter.FULL_HD)
            ).map { it.id }
        )
        assertEquals(
            listOf("4k-p", "2k-p", "fhd-p"),
            GetWallpapersUseCase.filterAndSearch(
                sample,
                WallpaperQuery(resolutionFilter = ResolutionFilter.PORTRAIT_ONLY)
            ).map { it.id }
        )
        assertEquals(
            listOf("4k-l"),
            GetWallpapersUseCase.filterAndSearch(
                sample,
                WallpaperQuery(
                    searchQuery = "landscape",
                    albumId = "a2",
                    resolutionFilter = ResolutionFilter.UHD_4K,
                )
            ).map { it.id }
        )
    }

    @Test
    fun sortRecentFirstOrdersByLatestTimestampDescending() {
        val result = GetWallpapersUseCase.filterAndSearch(
            sample,
            WallpaperQuery(sortRecentFirst = true)
        )
        assertEquals(listOf("4k-l", "fhd-p", "2k-p", "4k-p"), result.map { it.id })
    }

    @Test
    fun legacyFilterOverloadRemainsAccurate() {
        assertEquals(
            listOf("4k-p", "2k-p", "fhd-p"),
            GetWallpapersUseCase.applyFilter(sample, WallpaperFilter.PORTRAIT).map { it.id }
        )
    }
}
