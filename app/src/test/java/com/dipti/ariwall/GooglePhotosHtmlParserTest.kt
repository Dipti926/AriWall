package com.dipti.ariwall

import com.dipti.ariwall.data.remote.GooglePhotosHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GooglePhotosHtmlParserTest {

    @Test
    fun parsesStructuredInitDataCallbackWithDimensionsTimestampsAndTitle() {
        val url1 = "https://lh3.googleusercontent.com/pw/AP1GczTestWallpaperOne1234567890"
        val url2 = "https://lh3.googleusercontent.com/pw/AP1GczTestWallpaperTwo0987654321=w400-h800"
        val avatar = "https://lh3.googleusercontent.com/a/ACg8ocAvatarSample1234567890=s96-c"

        val html = """
            <html><head><title>Ignored</title></head><body>
            <script>AF_initDataCallback({key: 'ds:0', hash: '1', data:[], sideChannel: {}});</script>
            <script>AF_initDataCallback({key: 'ds:1', hash: '2', data:[null,[
              ["media-id-1", ["$url1", 1552, 3104], 1798168680000, "x", 0, 1798170412927],
              ["media-id-2", ["$url2", 1891, 4095], 1798170196000, "y", 0, 1798170331063],
              ["media-id-dup", ["$url1=s0", 1552, 3104], 1798168680000, "z", 0, 1798170412927],
              ["avatar-id", ["$avatar", 96, 96], 1000, "a", 0, 1000]
            ],"token",["album-id","Visual Vibes"]], sideChannel: {}});</script>
            </body></html>
        """.trimIndent()

        val result = GooglePhotosHtmlParser.parse(html)

        assertEquals("Visual Vibes", result.title)
        assertEquals(2, result.items.size)

        val first = result.items[0]
        assertEquals("media-id-1", first.id)
        assertEquals(url1, first.baseUrl)
        assertEquals("$url1=w600", first.thumbnailUrl)
        assertEquals("$url1=s0", first.originalUrl)
        assertEquals(1552, first.width)
        assertEquals(3104, first.height)
        assertEquals(1798168680000L, first.createdAtMs)
        assertEquals(1798170412927L, first.addedAtMs)

        val second = result.items[1]
        assertEquals("media-id-2", second.id)
        assertEquals(
            "https://lh3.googleusercontent.com/pw/AP1GczTestWallpaperTwo0987654321",
            second.baseUrl
        )
        assertEquals(
            "https://lh3.googleusercontent.com/pw/AP1GczTestWallpaperTwo0987654321=w600",
            second.thumbnailUrl
        )
        assertEquals(
            "https://lh3.googleusercontent.com/pw/AP1GczTestWallpaperTwo0987654321=s0",
            second.originalUrl
        )
    }

    @Test
    fun fallsBackToScriptRegexAndFiltersAvatarsAndDuplicates() {
        val pwUrl = "https://lh3.googleusercontent.com/pw/AP1GczFallbackPhotoTokenABCDEF123456=w1200-h2400"
        val avatar = "https://lh3.googleusercontent.com/a/ACg8ocSomeUserAvatarToken1234567890=s32-c"

        val html = """
            <html>
            <head><meta property="og:title" content="Fallback Album - Google Photos" /></head>
            <body>
              <script>
                var items = ["$pwUrl", "$pwUrl", "$avatar"];
              </script>
            </body>
            </html>
        """.trimIndent()

        val result = GooglePhotosHtmlParser.parse(html)

        assertEquals("Fallback Album", result.title)
        assertEquals(1, result.items.size)
        val item = result.items.first()
        val expectedBase = "https://lh3.googleusercontent.com/pw/AP1GczFallbackPhotoTokenABCDEF123456"
        assertEquals(expectedBase, item.baseUrl)
        assertEquals("$expectedBase=w600", item.thumbnailUrl)
        assertEquals("$expectedBase=s0", item.originalUrl)
        assertNotNull(item.id)
        assertTrue(item.id.isNotBlank())
    }

    @Test
    fun stripsTrailingSizeParametersCleanly() {
        val raw = "https://lh3.googleusercontent.com/pw/AP1GczCleanToken1234567890=w800-h1600-no"
        assertEquals(
            "https://lh3.googleusercontent.com/pw/AP1GczCleanToken1234567890",
            GooglePhotosHtmlParser.stripSizeParameter(raw)
        )
    }
}
