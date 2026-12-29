package com.dipti.ariwall

import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFilterTest {

    private val portraitOlder = Wallpaper(
        id = "p-old",
        baseUrl = "https://example.com/1",
        thumbnailUrl = "https://example.com/1=w600",
        originalUrl = "https://example.com/1=s0",
        width = 1080,
        height = 2400,
        createdAtMs = 100L,
        addedAtMs = 150L,
        sortOrder = 0,
        isFavorite = false,
    )

    private val landscapeNewest = Wallpaper(
        id = "l-new",
        baseUrl = "https://example.com/2",
        thumbnailUrl = "https://example.com/2=w600",
        originalUrl = "https://example.com/2=s0",
        width = 3840,
        height = 2160,
        createdAtMs = 500L,
        addedAtMs = 600L,
        sortOrder = 1,
        isFavorite = false,
    )

    private val portraitMiddle = Wallpaper(
        id = "p-mid",
        baseUrl = "https://example.com/3",
        thumbnailUrl = "https://example.com/3=w600",
        originalUrl = "https://example.com/3=s0",
        width = 1440,
        height = 3200,
        createdAtMs = 250L,
        addedAtMs = 300L,
        sortOrder = 2,
        isFavorite = true,
    )

    private val sample = listOf(portraitMiddle, landscapeNewest, portraitOlder)

    @Test
    fun allReturnsSortOrder() {
        val result = GetWallpapersUseCase.applyFilter(sample, WallpaperFilter.ALL)
        assertEquals(listOf("p-old", "l-new", "p-mid"), result.map { it.id })
    }

    @Test
    fun portraitFiltersOutLandscapes() {
        val result = GetWallpapersUseCase.applyFilter(sample, WallpaperFilter.PORTRAIT)
        assertEquals(listOf("p-old", "p-mid"), result.map { it.id })
    }

    @Test
    fun recentSortsByLatestTimestampDescending() {
        val result = GetWallpapersUseCase.applyFilter(sample, WallpaperFilter.RECENT)
        assertEquals(listOf("l-new", "p-mid", "p-old"), result.map { it.id })
    }
}
