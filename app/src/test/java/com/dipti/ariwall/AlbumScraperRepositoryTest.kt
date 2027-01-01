package com.dipti.ariwall

import com.dipti.ariwall.data.local.CachedDarknessScore
import com.dipti.ariwall.data.local.SyncSettingsStore
import com.dipti.ariwall.data.local.WallpaperAlbumDao
import com.dipti.ariwall.data.local.WallpaperAlbumEntity
import com.dipti.ariwall.data.local.WallpaperDao
import com.dipti.ariwall.data.local.WallpaperEntity
import com.dipti.ariwall.data.remote.AlbumScraperRepository
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AlbumScraperRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var fakeAlbumDao: FakeWallpaperAlbumDao
    private lateinit var fakeDao: FakeWallpaperDao
    private lateinit var fakeSettings: FakeSyncSettingsStore
    private var fakeClockMs = 1_000_000_000L
    private lateinit var repository: AlbumScraperRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        fakeAlbumDao = FakeWallpaperAlbumDao()
        fakeDao = FakeWallpaperDao(fakeAlbumDao)
        fakeSettings = FakeSyncSettingsStore()
        fakeClockMs = 1_000_000_000L
        repository = AlbumScraperRepository(
            okHttpClient = OkHttpClient.Builder().followRedirects(true).build(),
            wallpaperDao = fakeDao,
            wallpaperAlbumDao = fakeAlbumDao,
            preferencesRepository = fakeSettings,
            clockMs = { fakeClockMs },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun syncAllThreeAlbumsDeduplicatesPreservesFavoritesAndDarknessScores() = runTest {
        val sharedBase = "https://lh3.googleusercontent.com/pw/AP1GczSharedPhotoAcrossThree123456"
        val unique1 = "https://lh3.googleusercontent.com/pw/AP1GczUniqueAlbumOnePhoto123456"
        val unique2 = "https://lh3.googleusercontent.com/pw/AP1GczUniqueAlbumTwoPhoto123456"
        val unique3 = "https://lh3.googleusercontent.com/pw/AP1GczUniqueAlbumThreePhoto12345"

        fakeAlbumDao.upsertAll(
            listOf(
                WallpaperAlbumEntity("a1", "Visual Vibes", server.url("/album1").toString(), true, true, 0, null, 0, null),
                WallpaperAlbumEntity("a2", "D O M Â", server.url("/legacy-goo-gl").toString(), true, true, 1, null, 0, null),
                WallpaperAlbumEntity("a3", "Wallpaper Zone", server.url("/album3").toString(), true, true, 2, null, 0, null),
            )
        )

        // Pre-seed favorite item with previously computed AMOLED darkness score
        fakeDao.upsertAll(
            listOf(
                WallpaperEntity(
                    id = "wp-shared",
                    baseUrl = sharedBase,
                    thumbnailUrl = "$sharedBase=w600",
                    originalUrl = "$sharedBase=s0",
                    width = 1080,
                    height = 2400,
                    createdAtMs = 1L,
                    addedAtMs = 1L,
                    sortOrder = 0,
                    isFavorite = true,
                    albumId = "a1",
                    albumName = "Visual Vibes",
                    darknessScore = 0.88f,
                )
            )
        )

        val userAgents = mutableListOf<String?>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                userAgents.add(request.getHeader("User-Agent"))
                return when (request.path) {
                    "/album1" -> MockResponse().setResponseCode(200).setBody(
                        """
                        <script>AF_initDataCallback({key:'ds:1',data:[null,[
                          ["wp-shared", ["$sharedBase", 2160, 3840], 100, "x", 0, 200],
                          ["wp-u1", ["$unique1", 1440, 3200], 300, "y", 0, 400]
                        ],"tok",["id","Visual Vibes"]],sideChannel:{}});</script>
                        """.trimIndent()
                    )
                    "/legacy-goo-gl" -> MockResponse()
                        .setResponseCode(302)
                        .addHeader("Location", server.url("/share/final-album-2").toString())
                    "/share/final-album-2" -> MockResponse().setResponseCode(200).setBody(
                        """
                        <script>AF_initDataCallback({key:'ds:1',data:[null,[
                          ["wp-shared-dup", ["$sharedBase", 2160, 3840], 100, "x", 0, 200],
                          ["wp-u2", ["$unique2", 1080, 1920], 500, "z", 0, 600]
                        ],"tok",["id","D O M Â"]],sideChannel:{}});</script>
                        """.trimIndent()
                    )
                    "/album3" -> MockResponse().setResponseCode(200).setBody(
                        """
                        <script>AF_initDataCallback({key:'ds:1',data:[null,[
                          ["wp-shared-dup3", ["$sharedBase", 2160, 3840], 100, "x", 0, 200],
                          ["wp-u3", ["$unique3", 3840, 2160], 700, "w", 0, 800]
                        ],"tok",["id","Wallpaper Zone"]],sideChannel:{}});</script>
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val summary = repository.syncAllEnabledAlbums()

        assertEquals(3, summary.totalAlbumsAttempted)
        assertEquals(3, summary.succeededAlbums)
        assertTrue(summary.failedAlbums.isEmpty())
        assertEquals(4, summary.totalWallpapers)
        assertTrue(userAgents.all { it == AlbumScraperRepository.DESKTOP_USER_AGENT })

        val stored = fakeDao.items.value
        assertEquals(4, stored.size)
        val shared = stored.first { it.baseUrl == sharedBase }
        assertEquals("a1", shared.albumId)
        assertEquals("4K", shared.resolutionLabel)
        assertTrue(shared.isFavorite)
        assertEquals(0.88f, shared.darknessScore, 0.001f)
        assertTrue(shared.categoryTags.contains("amoled_dark"))
        assertFalse(stored.first { it.id == "wp-u1" }.isFavorite)
        assertEquals("a3", stored.first { it.id == "wp-u3" }.albumId)
    }

    @Test
    fun syncIfStaleSkipsNetworkWhenFreshAndSyncsAfter24Hours() = runTest {
        val freshUrl = "https://lh3.googleusercontent.com/pw/AP1GczFreshStaleTestPhoto1234567890"
        val hits = AtomicInteger(0)

        fakeAlbumDao.upsertAll(
            listOf(
                WallpaperAlbumEntity("a1", "Visual Vibes", server.url("/a1").toString(), true, true, 0, fakeClockMs, 1, null)
            )
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                hits.incrementAndGet()
                return MockResponse().setResponseCode(200).setBody(
                    """
                    <script>AF_initDataCallback({key:'ds:1',data:[null,[
                      ["wp-1", ["$freshUrl", 2160, 3840], 100, "x", 0, 200]
                    ],"tok",["id","Visual Vibes"]],sideChannel:{}});</script>
                    """.trimIndent()
                )
            }
        }

        // Fresh (0ms elapsed): should skip network
        assertEquals(fakeClockMs, repository.getOldestEnabledAlbumSyncTimeMs())
        val freshOutcome = repository.syncIfDue(WallpaperRepository.DEFAULT_STALE_INTERVAL_MS)
        assertFalse(freshOutcome.didSync)
        assertEquals(0, hits.get())

        // Advance clock by 25 hours: should sync and report 1 newly added wallpaper
        fakeClockMs += 25L * 60L * 60L * 1000L
        val dueOutcome = repository.syncIfDue(WallpaperRepository.DEFAULT_STALE_INTERVAL_MS)
        assertTrue(dueOutcome.didSync)
        assertEquals(1, dueOutcome.newWallpapersCount)
        assertEquals(1, hits.get())
    }

    @Test
    fun partialAlbumFailurePreservesFailedAlbumCacheAndUpdatesWorkingAlbum() = runTest {
        val cachedUrl = "https://lh3.googleusercontent.com/pw/AP1GczCachedFailingAlbumPhoto123456"
        val freshUrl = "https://lh3.googleusercontent.com/pw/AP1GczFreshWorkingAlbumPhoto123456"

        fakeAlbumDao.upsertAll(
            listOf(
                WallpaperAlbumEntity("ok", "Working", server.url("/ok").toString(), true, true, 0, null, 0, null),
                WallpaperAlbumEntity("fail", "Failing", server.url("/fail").toString(), true, true, 1, 999L, 1, null),
            )
        )
        fakeDao.upsertAll(
            listOf(
                WallpaperEntity(
                    id = "cached-1",
                    baseUrl = cachedUrl,
                    thumbnailUrl = "$cachedUrl=w600",
                    originalUrl = "$cachedUrl=s0",
                    width = 1080,
                    height = 2400,
                    createdAtMs = 1L,
                    addedAtMs = 1L,
                    sortOrder = 0,
                    isFavorite = true,
                    albumId = "fail",
                    albumName = "Failing",
                )
            )
        )

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/ok" -> MockResponse().setResponseCode(200).setBody(
                        """
                        <script>AF_initDataCallback({key:'ds:1',data:[null,[
                          ["fresh-1", ["$freshUrl", 2160, 4096], 500, "x", 0, 500]
                        ],"tok",["id","Working"]],sideChannel:{}});</script>
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(500)
                }
            }
        }

        val summary = repository.syncAllEnabledAlbums()

        assertEquals(2, summary.totalAlbumsAttempted)
        assertEquals(1, summary.succeededAlbums)
        assertEquals(1, summary.failedAlbums.size)
        assertEquals("Failing", summary.failedAlbums.first().first)

        val storedIds = fakeDao.items.value.map { it.id }.toSet()
        assertEquals(setOf("fresh-1", "cached-1"), storedIds)
        assertTrue(fakeAlbumDao.getById("fail")?.lastError != null)
        assertEquals(null, fakeAlbumDao.getById("ok")?.lastError)
    }

    @Test
    fun readsEveryPageOfAnAlbumBeyondTheFirst() = runTest {
        val album = PagedAlbumServer(pageCount = 4)
        album.install()

        val summary = repository.syncAllEnabledAlbums()

        assertEquals(8, summary.totalWallpapers)
        assertEquals(8, fakeDao.items.value.size)
        assertEquals((0..7).toList(), fakeDao.items.value.map { it.sortOrder })
        assertEquals(listOf("token-1", "token-2", "token-3"), album.requestedTokens)
        assertEquals(fakeClockMs, fakeAlbumDao.getById("paged")?.lastFullSyncAtMs)
    }

    @Test
    fun failedPageKeepsPhotosStoredEarlier() = runTest {
        val album = PagedAlbumServer(pageCount = 4)
        album.install()
        repository.syncAllEnabledAlbums()

        album.failFromPage = 2
        val summary = repository.syncAllEnabledAlbums()

        assertEquals(1, summary.succeededAlbums)
        assertEquals(8, fakeDao.items.value.size)
    }

    @Test
    fun removedPhotosDisappearAfterACompleteSync() = runTest {
        val album = PagedAlbumServer(pageCount = 4)
        album.install()
        repository.syncAllEnabledAlbums()

        album.pageCount = 2
        repository.syncAllEnabledAlbums()

        assertEquals(4, fakeDao.items.value.size)
    }

    @Test
    fun periodicCheckOnlyReadsFurtherPagesWhenSomethingIsNewOrADayHasPassed() = runTest {
        val album = PagedAlbumServer(pageCount = 3)
        album.install()
        repository.syncAllEnabledAlbums()
        album.requestedTokens.clear()

        fakeClockMs += 60L * 60L * 1000L
        val unchanged = repository.syncIfDue(1_000L)
        assertTrue(unchanged.didSync)
        assertEquals(6, unchanged.totalWallpapers)
        assertTrue(album.requestedTokens.isEmpty())

        album.newestPhoto = true
        fakeClockMs += 60L * 60L * 1000L
        assertEquals(1, repository.syncIfDue(1_000L).newWallpapersCount)
        assertEquals(2, album.requestedTokens.size)

        album.requestedTokens.clear()
        fakeClockMs += 25L * 60L * 60L * 1000L
        repository.syncIfDue(1_000L)
        assertEquals(2, album.requestedTokens.size)
    }

    /** Mimics Google Photos: page one inside the HTML, the others through the batchexecute RPC. */
    private inner class PagedAlbumServer(var pageCount: Int) {
        var failFromPage = Int.MAX_VALUE
        var newestPhoto = false
        val requestedTokens = mutableListOf<String>()

        suspend fun install() {
            fakeAlbumDao.upsert(
                WallpaperAlbumEntity(
                    "paged", "Paged", server.url("/share/AF1QPaged?key=secret").toString(),
                    true, true, 0, null, 0, null,
                )
            )
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    if (request.method == "GET") {
                        val extra = if (newestPhoto) entry("newest") + "," else ""
                        return MockResponse().setBody(
                            "<script>AF_initDataCallback({key:'ds:1',data:[null,[$extra${entries(0)}]," +
                                "${token(0)},[\"AF1QPaged\",\"Paged\"]],sideChannel:{}});</script>"
                        )
                    }
                    val form = java.net.URLDecoder.decode(request.body.readUtf8(), "UTF-8")
                    assertTrue(form.contains("AF1QPaged") && form.contains("secret"))
                    val page = Regex("token-(\\d+)").find(form)!!.groupValues[1].toInt()
                    requestedTokens.add("token-$page")
                    if (page >= failFromPage) return MockResponse().setResponseCode(500)
                    val payload = org.json.JSONObject.quote("[null,[${entries(page)}],${token(page)}]")
                    return MockResponse().setBody(")]}'\n\n123\n[[\"wrb.fr\",\"snAcKc\",$payload,null]]\n")
                }
            }
        }

        private fun token(page: Int) = if (page + 1 < pageCount) "\"token-${page + 1}\"" else "\"\""
        private fun entries(page: Int) = (0..1).joinToString(",") { entry("p${page}n$it") }
        private fun entry(name: String) =
            "[\"$name\",[\"https://lh3.googleusercontent.com/pw/AP1GczPagedAlbumPhoto_$name\",1080,2400],1,\"x\",0,2]"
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

    private class FakeWallpaperAlbumDao : WallpaperAlbumDao {
        val albums = MutableStateFlow<List<WallpaperAlbumEntity>>(emptyList())

        override fun observeAll(): Flow<List<WallpaperAlbumEntity>> = albums
        override suspend fun getAll(): List<WallpaperAlbumEntity> = albums.value
        override suspend fun getEnabled(): List<WallpaperAlbumEntity> =
            albums.value.filter { it.isEnabled }.sortedBy { it.sortOrder }

        override suspend fun getById(id: String): WallpaperAlbumEntity? =
            albums.value.firstOrNull { it.id == id }

        override suspend fun count(): Int = albums.value.size

        override suspend fun upsert(album: WallpaperAlbumEntity) {
            val map = albums.value.associateBy { it.id }.toMutableMap()
            map[album.id] = album
            albums.value = map.values.sortedBy { it.sortOrder }
        }

        override suspend fun upsertAll(albums: List<WallpaperAlbumEntity>) {
            val map = this.albums.value.associateBy { it.id }.toMutableMap()
            albums.forEach { map[it.id] = it }
            this.albums.value = map.values.sortedBy { it.sortOrder }
        }

        override suspend fun updateName(id: String, name: String) {
            albums.value = albums.value.map { if (it.id == id) it.copy(name = name) else it }
        }

        override suspend fun updateUrl(id: String, url: String) {
            albums.value = albums.value.map { if (it.id == id) it.copy(url = url, lastError = null) else it }
        }

        override suspend fun setEnabled(id: String, enabled: Boolean) {
            albums.value = albums.value.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
        }

        override suspend fun updateSyncSuccess(id: String, syncedAtMs: Long, itemCount: Int) {
            albums.value = albums.value.map {
                if (it.id == id) it.copy(lastSyncedAtMs = syncedAtMs, itemCount = itemCount, lastError = null) else it
            }
        }

        override suspend fun updateFullSync(id: String, syncedAtMs: Long) {
            albums.value = albums.value.map { if (it.id == id) it.copy(lastFullSyncAtMs = syncedAtMs) else it }
        }

        override suspend fun updateSyncError(id: String, error: String?) {
            albums.value = albums.value.map { if (it.id == id) it.copy(lastError = error) else it }
        }

        override suspend fun deleteById(id: String) {
            albums.value = albums.value.filterNot { it.id == id }
        }
    }

    private class FakeWallpaperDao(
        private val albumDao: FakeWallpaperAlbumDao,
    ) : WallpaperDao {
        val items = MutableStateFlow<List<WallpaperEntity>>(emptyList())

        override fun observeAll(): Flow<List<WallpaperEntity>> = items
        override fun observeEnabled(): Flow<List<WallpaperEntity>> =
            combine(items, albumDao.albums) { list, albums ->
                val enabledIds = albums.filter { it.isEnabled }.map { it.id }.toSet()
                list.filter { it.albumId in enabledIds }
            }

        override fun observeBySource(sourceId: String): Flow<List<WallpaperEntity>> =
            items.map { list -> list.filter { it.source == sourceId } }

        override fun observeFavorites(): Flow<List<WallpaperEntity>> =
            items.map { list -> list.filter { it.isFavorite } }

        override fun observeById(id: String): Flow<WallpaperEntity?> =
            items.map { list -> list.firstOrNull { it.id == id } }

        override fun observeTotalCount(): Flow<Int> =
            items.map { list -> list.distinctBy { it.baseUrl }.size }

        override fun observeEnabledCount(): Flow<Int> =
            observeEnabled().map { list -> list.distinctBy { it.baseUrl }.size }

        override suspend fun getByAlbumId(albumId: String): List<WallpaperEntity> =
            items.value.filter { it.albumId == albumId }

        override suspend fun getByIds(ids: List<String>): List<WallpaperEntity> =
            items.value.filter { it.id in ids }

        override suspend fun getById(id: String): WallpaperEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun getFavoriteIds(): List<String> =
            items.value.filter { it.isFavorite }.map { it.id }

        override suspend fun getFavoriteBaseUrls(): List<String> =
            items.value.filter { it.isFavorite }.map { it.baseUrl }

        override suspend fun getAnalyzedDarknessScores(): List<CachedDarknessScore> =
            items.value.filter { it.darknessScore >= 0f }.map { CachedDarknessScore(it.baseUrl, it.darknessScore) }

        override suspend fun getBaseUrlsExcludingAlbum(albumId: String): List<String> =
            items.value.filter { it.albumId != albumId }.map { it.baseUrl }

        override suspend fun setFavorite(id: String, isFavorite: Boolean) {
            items.value = items.value.map { if (it.id == id) it.copy(isFavorite = isFavorite) else it }
        }

        override suspend fun updateAlbumNameForAlbum(albumId: String, newName: String) {
            items.value = items.value.map { if (it.albumId == albumId) it.copy(albumName = newName) else it }
        }

        override suspend fun updateDimensionsAndTitle(
            id: String,
            width: Int,
            height: Int,
            resolutionLabel: String,
            title: String,
            categoryTags: String,
        ) {
            items.value = items.value.map {
                if (it.id == id) {
                    it.copy(
                        width = width,
                        height = height,
                        resolutionLabel = resolutionLabel,
                        title = title,
                        categoryTags = categoryTags,
                    )
                } else it
            }
        }

        override suspend fun updateCategoryAnalysis(
            id: String,
            darknessScore: Float,
            categoryTags: String,
        ) {
            items.value = items.value.map {
                if (it.id == id) it.copy(darknessScore = darknessScore, categoryTags = categoryTags) else it
            }
        }

        override suspend fun deleteByAlbumId(albumId: String) {
            items.value = items.value.filterNot { it.albumId == albumId }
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
