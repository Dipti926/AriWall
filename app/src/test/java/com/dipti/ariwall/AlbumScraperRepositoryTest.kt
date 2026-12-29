package com.dipti.ariwall

import com.dipti.ariwall.data.local.SyncSettingsStore
import com.dipti.ariwall.data.local.WallpaperDao
import com.dipti.ariwall.data.local.WallpaperEntity
import com.dipti.ariwall.data.remote.AlbumScraperRepository
import com.dipti.ariwall.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AlbumScraperRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var fakeDao: FakeWallpaperDao
    private lateinit var fakeSettings: FakeSyncSettingsStore
    private lateinit var repository: AlbumScraperRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        fakeDao = FakeWallpaperDao()
        fakeSettings = FakeSyncSettingsStore()
        repository = AlbumScraperRepository(
            okHttpClient = OkHttpClient.Builder().followRedirects(true).build(),
            wallpaperDao = fakeDao,
            preferencesRepository = fakeSettings,
            clockMs = { 123_456_789L },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun followsRedirectsSendsDesktopUserAgentAndPreservesFavorites() = runTest {
        // Pre-seed favorite item that shares the same media ID
        fakeDao.upsertAll(
            listOf(
                WallpaperEntity(
                    id = "wp-1",
                    baseUrl = "https://lh3.googleusercontent.com/pw/AP1GczOldExpiredUrl1234567890",
                    thumbnailUrl = "https://lh3.googleusercontent.com/pw/AP1GczOldExpiredUrl1234567890=w600",
                    originalUrl = "https://lh3.googleusercontent.com/pw/AP1GczOldExpiredUrl1234567890=s0",
                    width = 1080,
                    height = 2400,
                    createdAtMs = 1L,
                    addedAtMs = 1L,
                    sortOrder = 0,
                    isFavorite = true,
                )
            )
        )

        val finalPath = "/share/test-album"
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", server.url(finalPath).toString())
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    <script>AF_initDataCallback({key:'ds:1',data:[null,[
                      ["wp-1", ["https://lh3.googleusercontent.com/pw/AP1GczFreshUrlNumberOne1234567890", 1440, 3200], 100, "x", 0, 200],
                      ["wp-2", ["https://lh3.googleusercontent.com/pw/AP1GczFreshUrlNumberTwo1234567890", 1080, 1920], 300, "y", 0, 400]
                    ],"tok",["id","My Walls"]],sideChannel:{}});</script>
                    """.trimIndent()
                )
        )

        val result = repository.syncAlbum(server.url("/short").toString())

        assertTrue(result.isSuccess)
        val syncResult = result.getOrThrow()
        assertEquals(2, syncResult.totalCount)
        assertEquals("My Walls", syncResult.albumTitle)
        assertEquals(123_456_789L, syncResult.syncedAtMs)

        val firstRequest = server.takeRequest()
        assertEquals("/short", firstRequest.path)
        assertEquals(AlbumScraperRepository.DESKTOP_USER_AGENT, firstRequest.getHeader("User-Agent"))

        val secondRequest = server.takeRequest()
        assertEquals(finalPath, secondRequest.path)

        val stored = fakeDao.items.value
        assertEquals(2, stored.size)
        assertTrue(stored.first { it.id == "wp-1" }.isFavorite)
        assertFalse(stored.first { it.id == "wp-2" }.isFavorite)
    }

    @Test
    fun returnsFailureOnHttpError() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        val result = repository.syncAlbum(server.url("/broken").toString())
        assertTrue(result.isFailure)
    }

    private class FakeSyncSettingsStore : SyncSettingsStore {
        var settings = UserSettings()
        override suspend fun getCurrentSettings(): UserSettings = settings
        override suspend fun updateSyncMetadata(
            syncedAtMs: Long,
            albumTitle: String?,
            albumUrl: String?,
        ) {
            settings = settings.copy(
                lastSyncedAtMs = syncedAtMs,
                albumTitle = albumTitle,
                albumUrl = albumUrl ?: settings.albumUrl,
            )
        }
    }

    private class FakeWallpaperDao : WallpaperDao {
        val items = MutableStateFlow<List<WallpaperEntity>>(emptyList())

        override fun observeAll(): Flow<List<WallpaperEntity>> = items
        override fun observeFavorites(): Flow<List<WallpaperEntity>> =
            items.map { list -> list.filter { it.isFavorite } }

        override fun observeById(id: String): Flow<WallpaperEntity?> =
            items.map { list -> list.firstOrNull { it.id == id } }

        override suspend fun getById(id: String): WallpaperEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun getFavoriteIds(): List<String> =
            items.value.filter { it.isFavorite }.map { it.id }

        override suspend fun getFavoriteBaseUrls(): List<String> =
            items.value.filter { it.isFavorite }.map { it.baseUrl }

        override suspend fun setFavorite(id: String, isFavorite: Boolean) {
            items.value = items.value.map { if (it.id == id) it.copy(isFavorite = isFavorite) else it }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }

        override suspend fun upsertAll(items: List<WallpaperEntity>) {
            val map = this.items.value.associateBy { it.id }.toMutableMap()
            items.forEach { map[it.id] = it }
            this.items.value = map.values.sortedBy { it.sortOrder }
        }
    }
}
