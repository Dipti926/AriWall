package com.dipti.ariwall

import com.dipti.ariwall.data.remote.UnifiedWallpaperRepository
import com.dipti.ariwall.data.remote.providers.BackieeProvider
import com.dipti.ariwall.data.remote.providers.GitHubRepoProvider
import com.dipti.ariwall.data.remote.providers.PexelsProvider
import com.dipti.ariwall.data.remote.providers.UnsplashProvider
import com.dipti.ariwall.data.remote.providers.WallhavenProvider
import com.dipti.ariwall.domain.model.WallpaperSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiSourceProvidersTest {

    @Test
    fun `wallhaven parser maps resolution, colors, and prefixed id`() {
        val sample = """
            {
              "data": [
                {
                  "id": "abc123",
                  "dimension_x": 3840,
                  "dimension_y": 2160,
                  "path": "https://w.wallhaven.cc/full/ab/wallhaven-abc123.jpg",
                  "category": "general",
                  "colors": ["#112233", "#445566"],
                  "thumbs": {
                    "large": "https://th.wallhaven.cc/lg/ab/abc123.jpg"
                  }
                }
              ]
            }
        """.trimIndent()

        val items = WallhavenProvider.parseResponse(sample, page = 1, pageSize = 20)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("wallhaven:abc123", item.id)
        assertEquals(WallpaperSource.WALLHAVEN, item.source)
        assertEquals("https://th.wallhaven.cc/lg/ab/abc123.jpg", item.thumbnailUrl)
        assertEquals("https://w.wallhaven.cc/full/ab/wallhaven-abc123.jpg", item.fullImageUrl)
        assertEquals("#112233", item.dominantColorHex)
        assertEquals("4K", item.resolutionLabel)
    }

    @Test
    fun `unsplash parser maps author attribution and download trigger url`() {
        val sample = """
            [
              {
                "id": "u1",
                "width": 4000,
                "height": 6000,
                "color": "#0e1014",
                "alt_description": "moody mountain ridge",
                "urls": {
                  "regular": "https://images.unsplash.com/photo-1?w=1080",
                  "full": "https://images.unsplash.com/photo-1"
                },
                "user": {
                  "name": "Jane Doe",
                  "links": { "html": "https://unsplash.com/@janedoe" }
                },
                "links": {
                  "download_location": "https://api.unsplash.com/photos/u1/download"
                }
              }
            ]
        """.trimIndent()

        val items = UnsplashProvider.parseResponse(sample, isSearch = false, page = 1, pageSize = 20)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("unsplash:u1", item.id)
        assertEquals("Jane Doe", item.authorName)
        assertEquals("https://unsplash.com/@janedoe", item.authorUrl)
        assertEquals("https://api.unsplash.com/photos/u1/download", item.downloadTriggerUrl)
    }

    @Test
    fun `pexels parser maps photographer and avg_color`() {
        val sample = """
            {
              "photos": [
                {
                  "id": 9991,
                  "width": 3000,
                  "height": 4500,
                  "photographer": "Alex Smith",
                  "photographer_url": "https://www.pexels.com/@alex",
                  "avg_color": "#223344",
                  "alt": "neon street",
                  "src": {
                    "large": "https://images.pexels.com/photos/9991/large.jpg",
                    "original": "https://images.pexels.com/photos/9991/orig.jpg"
                  }
                }
              ]
            }
        """.trimIndent()

        val items = PexelsProvider.parseResponse(sample, page = 1, pageSize = 20)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("pexels:9991", item.id)
        assertEquals("Alex Smith", item.authorName)
        assertEquals("#223344", item.dominantColorHex)
    }

    @Test
    fun `github tree parser extracts folder category and ignores non-wallpaper assets`() {
        val sample = """
            {
              "tree": [
                { "path": "README.md", "type": "blob", "sha": "111" },
                { "path": "nord/aurora-night.png", "type": "blob", "sha": "aaa111" },
                { "path": "gruvbox/preview.jpg", "type": "blob", "sha": "bbb222" },
                { "path": "catppuccin/space ship.webp", "type": "blob", "sha": "ccc333" }
              ]
            }
        """.trimIndent()

        val entries = GitHubRepoProvider.parseTreeJson("dharmx", "walls", "main", sample)
        assertEquals(2, entries.size)
        assertEquals("Nord", entries[0].folderCategory)
        assertEquals("https://raw.githubusercontent.com/dharmx/walls/main/nord/aurora-night.png", entries[0].rawUrl)
        assertEquals("Catppuccin", entries[1].folderCategory)
        assertTrue(entries[1].rawUrl.contains("space%20ship.webp"))
    }

    @Test
    fun `backiee parser extracts image urls and titles`() {
        val html = """
            <a href="/wallpaper/dark-cosmic-nebula/456789">
              <img src="https://backiee.com/static/wpdb/wallpapers/1000x563/456789.jpg" />
            </a>
        """.trimIndent()

        val items = BackieeProvider.parseHtml(html, page = 1, pageSize = 10)
        assertEquals(1, items.size)
        assertEquals("backiee:456789", items[0].id)
        assertEquals("Dark cosmic nebula", items[0].title)
    }

    @Test
    fun `roundRobinInterleave interleaves sources fairly`() {
        val interleaved = UnifiedWallpaperRepository.roundRobinInterleave(
            listOf(
                listOf("A1", "A2", "A3"),
                listOf("B1", "B2"),
                listOf("C1"),
            )
        )
        assertEquals(listOf("A1", "B1", "C1", "A2", "B2", "A3"), interleaved)
    }
}
