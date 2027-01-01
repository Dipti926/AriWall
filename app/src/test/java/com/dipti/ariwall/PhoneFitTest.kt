package com.dipti.ariwall

import com.dipti.ariwall.data.remote.providers.GooglePhotosWallpaperProvider
import com.dipti.ariwall.data.remote.providers.PortraitFirstSchedule
import com.dipti.ariwall.data.remote.providers.ProviderConfig
import com.dipti.ariwall.domain.model.ColorBucket
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.usecase.GetWallpapersUseCase
import com.dipti.ariwall.domain.usecase.WallpaperQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

internal fun wallpaper(
    id: String,
    width: Int = 1080,
    height: Int = 2400,
    albumId: String = "a1",
    darkness: Float = -1f,
    color: String? = null,
    title: String = "",
) = Wallpaper(
    id = id,
    baseUrl = "https://example.com/$id",
    thumbnailUrl = "https://example.com/$id=w600",
    originalUrl = "https://example.com/$id=s0",
    width = width,
    height = height,
    createdAtMs = 0L,
    addedAtMs = 0L,
    sortOrder = 0,
    isFavorite = false,
    albumId = albumId,
    albumName = albumId,
    title = title,
    darknessScore = darkness,
    dominantColorHex = color,
)

class PhoneFitTest {

    @Test
    fun portraitComesFirstAndNothingIsDropped() {
        val ranked = PhoneFit.rank(
            listOf(
                wallpaper("wide", 3840, 2160),
                wallpaper("square", 2000, 2000),
                wallpaper("unknown", 0, 0),
                wallpaper("classic", 2000, 2600),
                wallpaper("tall", 1440, 3200),
            )
        )
        assertEquals(listOf("tall", "classic", "unknown", "square", "wide"), ranked.map { it.id })
    }

    @Test
    fun darkWallpapersMoveForwardOnlyWithinTheirTier() {
        val list = (0 until 30).map { wallpaper("p$it") } +
            wallpaper("dark", darkness = 0.9f) +
            wallpaper("darkWide", 3840, 2160, darkness = 0.9f)
        val ids = PhoneFit.rank(list).map { it.id }
        assertTrue(ids.indexOf("dark") in 15..20)
        assertEquals("darkWide", ids.last())
        assertEquals(list.map { it.id }, PhoneFit.rank(list, liftDark = false).map { it.id })
    }

    @Test
    fun searchListsPortraitMatchesFirst() {
        val list = listOf(
            wallpaper("wide", 3840, 2160, title = "Forest"),
            wallpaper("tall", title = "Forest"),
            wallpaper("other", title = "City"),
        )
        val result = GetWallpapersUseCase.filterAndSearch(
            list, WallpaperQuery(searchQuery = "forest", portraitFirst = true),
        )
        assertEquals(listOf("tall", "wide"), result.map { it.id })
    }

    @Test
    fun scheduleCoversEveryPageOfBothOrientationsExactlyOnce() {
        val resolved = (1..40).map(PortraitFirstSchedule::resolve)
        assertEquals(
            (1..30).toList(),
            resolved.filter { it.first == OrientationMode.PORTRAIT }.map { it.second },
        )
        assertEquals(
            (1..10).toList(),
            resolved.filter { it.first == OrientationMode.LANDSCAPE }.map { it.second },
        )
    }

    @Test
    fun colourFamiliesAndAccents() {
        assertEquals(ColorBucket.BLACK, ColorBucket.fromHex("#050505"))
        assertEquals(ColorBucket.BLUE, ColorBucket.fromHex("#2040d0"))
        assertEquals(ColorBucket.RED, ColorBucket.fromHex("d02020"))
        assertEquals(ColorBucket.GREEN, ColorBucket.fromHex("#20a040"))
        assertEquals(null, ColorBucket.fromHex("nonsense"))
        // A mostly black image with a clear blue accent is remembered as blue.
        val pixels = IntArray(100) { if (it < 20) 0xFF2040D0.toInt() else 0xFF000000.toInt() }
        assertEquals("#2040d0", ColorBucket.dominantHex(pixels))
    }

    @Test
    fun feedNeverRepeatsOrSkipsWhenPhotosArriveWhileScrolling() = runTest {
        val stored = MutableStateFlow((0 until 40).map { wallpaper("first$it") } + wallpaper("wide", 3840, 2160))
        val provider = GooglePhotosWallpaperProvider(repositoryOf(stored))

        suspend fun page(number: Int) =
            provider.fetchPage(number, 10, SourceQueryFilter(), ProviderConfig()).getOrThrow().map { it.id }

        val seen = page(1).toMutableList()
        // Background paging finds more portraits, and analysis changes how existing ones rank.
        stored.value = stored.value.map { it.copy(darknessScore = if (it.id.endsWith("9")) 0.9f else 0.1f) } +
            (0 until 25).map { wallpaper("later$it") }
        for (number in 2..8) seen += page(number)

        assertEquals(66, seen.size)
        assertEquals(seen.toSet().size, seen.size)
        assertEquals("wide", seen.last())
    }

    private fun repositoryOf(items: Flow<List<Wallpaper>>): WallpaperRepository {
        val delegate = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(WallpaperRepository::class.java),
        ) { _, method, _ -> error("Unexpected call: ${method.name}") } as WallpaperRepository
        return object : WallpaperRepository by delegate {
            override fun observeEnabledWallpapers() = items
            override fun observeEnabledCount() = super<WallpaperRepository>.observeEnabledCount()
        }
    }
}
