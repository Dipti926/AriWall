package com.dipti.ariwall

import com.dipti.ariwall.domain.model.ResolutionFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCategorizerTest {

    @Test
    fun classifiesDarknessScoreAndKeywordCategories() {
        val amoled = WallpaperCategorizer.classify(
            title = "Random Pick",
            albumName = "Visual Vibes",
            width = 1440,
            height = 3200,
            resolutionLabel = "2K / QHD",
            darknessScore = 0.78f,
        )
        assertTrue(WallpaperCategory.AMOLED_DARK in amoled)
        assertTrue(WallpaperCategory.PORTRAIT in amoled)
        assertFalse(WallpaperCategory.GENERAL in amoled)

        val space4k = WallpaperCategorizer.classify(
            title = "Nebula Orbit Night",
            albumName = "Wallpaper Zone",
            width = 3840,
            height = 2160,
            resolutionLabel = "4K",
            darknessScore = 0.2f,
        )
        assertTrue(WallpaperCategory.AMOLED_DARK in space4k)
        assertTrue(WallpaperCategory.SPACE_SCIFI in space4k)
        assertTrue(WallpaperCategory.UHD_4K in space4k)
        assertTrue(WallpaperCategory.WIDESCREEN in space4k)

        val minimal = WallpaperCategorizer.classify(
            title = "Pastel Geometric Wave",
            albumName = "D O M Â",
            width = 1080,
            height = 2340,
            resolutionLabel = "FHD",
            darknessScore = 0.1f,
        )
        assertTrue(WallpaperCategory.MINIMAL_ABSTRACT in minimal)
        assertTrue(WallpaperCategory.PORTRAIT in minimal)

        val nature = WallpaperCategorizer.classify(
            title = "Alpine Sunset Mountain",
            albumName = "Visual Vibes",
            width = 1080,
            height = 2400,
            resolutionLabel = "FHD",
            darknessScore = 0.1f,
        )
        assertTrue(WallpaperCategory.NATURE_LANDSCAPES in nature)

        val urban = WallpaperCategorizer.classify(
            title = "Tokyo Neon Skyline Bridge",
            albumName = "Wallpaper Zone",
            width = 2560,
            height = 1440,
            resolutionLabel = "2K / QHD",
            darknessScore = 0.1f,
        )
        assertTrue(WallpaperCategory.ARCHITECTURE_URBAN in urban)
        assertTrue(WallpaperCategory.WIDESCREEN in urban)
    }

    @Test
    fun fallsBackToGeneralWhenNoPrimaryCategoryMatches() {
        val fallback = WallpaperCategorizer.classify(
            title = "",
            albumName = "My Album",
            width = 1080,
            height = 2400,
            resolutionLabel = "FHD",
            darknessScore = 0.1f,
        )
        assertTrue(WallpaperCategory.GENERAL in fallback)
        assertTrue(WallpaperCategory.PORTRAIT in fallback)
    }

    @Test
    fun encodesAndDecodesTagsAndCombinesWithSearchAndSourceFilters() {
        val tags = WallpaperCategorizer.encodeTags(
            listOf(WallpaperCategory.AMOLED_DARK, WallpaperCategory.UHD_4K, WallpaperCategory.WIDESCREEN)
        )
        assertEquals(
            setOf(WallpaperCategory.AMOLED_DARK, WallpaperCategory.UHD_4K, WallpaperCategory.WIDESCREEN),
            WallpaperCategorizer.decodeTags(tags),
        )

        val w1 = Wallpaper(
            id = "w1",
            baseUrl = "https://example.com/1",
            thumbnailUrl = "https://example.com/1=w600",
            originalUrl = "https://example.com/1=s0",
            width = 3840,
            height = 2160,
            createdAtMs = 1L,
            addedAtMs = 1L,
            sortOrder = 0,
            isFavorite = false,
            albumId = "album_3",
            albumName = "Wallpaper Zone",
            title = "Obsidian Horizon",
            resolutionLabel = "4K",
            categoryTags = tags,
            darknessScore = 0.85f,
        )
        val w2 = w1.copy(
            id = "w2",
            baseUrl = "https://example.com/2",
            thumbnailUrl = "https://example.com/2=w600",
            originalUrl = "https://example.com/2=s0",
            albumId = "album_1",
            albumName = "Visual Vibes",
            title = "Bright Pastel Sky",
            categoryTags = WallpaperCategorizer.encodeTags(listOf(WallpaperCategory.MINIMAL_ABSTRACT)),
            darknessScore = 0.05f,
        )

        val result = GetWallpapersUseCase.filterAndSearch(
            listOf(w1, w2),
            WallpaperQuery(
                searchQuery = "amoled",
                albumId = "album_3",
                category = WallpaperCategory.UHD_4K,
                resolutionFilter = ResolutionFilter.UHD_4K,
            ),
        )
        assertEquals(listOf("w1"), result.map { it.id })
    }
}
