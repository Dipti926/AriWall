package com.dipti.ariwall

import com.dipti.ariwall.data.sync.ForegroundAutoSyncController
import com.dipti.ariwall.data.sync.ForegroundSyncEvent
import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.model.AutoSyncOutcome
import com.dipti.ariwall.domain.model.MultiAlbumSyncResult
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundAutoSyncControllerTest {

    @Test
    fun syncsImmediatelyWhenUnsyncedRepeatsOnIntervalAndStopsWhenCancelled() = runTest {
        val repo = FakeAutoSyncRepository(oldestSyncMs = null, newCountPerSync = 3)
        val intervalFlow = MutableStateFlow(15)
        val controller = ForegroundAutoSyncController(
            wallpaperRepository = repo,
            intervalMinutesFlow = intervalFlow,
            clockMs = { testScheduler.currentTime },
        )

        val emittedEvents = mutableListOf<ForegroundSyncEvent>()
        val eventJob = backgroundScope.launch {
            controller.events.collect { emittedEvents.add(it) }
        }

        val foregroundJob = launch {
            controller.runWhileInForeground()
        }

        // Initial unsynced foreground check runs immediately
        runCurrent()
        assertEquals(1, repo.syncCalls)
        assertEquals(1, emittedEvents.size)
        assertEquals(ForegroundSyncEvent.NewWallpapersFound(3), emittedEvents.first())

        // After 14 minutes: should NOT have synced again yet
        advanceTimeBy(14L * 60_000L)
        runCurrent()
        assertEquals(1, repo.syncCalls)

        // Crossing 15 minutes while still in foreground: triggers 2nd periodic sync
        advanceTimeBy(2L * 60_000L)
        runCurrent()
        assertEquals(2, repo.syncCalls)
        assertEquals(2, emittedEvents.size)

        // Simulate app moving to background (ON_STOP cancels repeatOnLifecycle block)
        foregroundJob.cancel()
        advanceTimeBy(5L * 60L * 60_000L)
        runCurrent()
        assertEquals(2, repo.syncCalls)

        eventJob.cancel()
    }

    @Test
    fun intervalZeroDisablesPeriodicSyncWhenAlreadySeeded() = runTest {
        val repo = FakeAutoSyncRepository(oldestSyncMs = 1_000L, newCountPerSync = 1)
        val intervalFlow = MutableStateFlow(0)
        val controller = ForegroundAutoSyncController(
            wallpaperRepository = repo,
            intervalMinutesFlow = intervalFlow,
            clockMs = { 5_000L + testScheduler.currentTime },
        )

        val foregroundJob = launch {
            controller.runWhileInForeground()
        }

        advanceTimeBy(3L * 60L * 60_000L)
        runCurrent()
        assertEquals(0, repo.syncCalls)
        assertTrue(!controller.state.value.isAutoSyncing)

        foregroundJob.cancel()
    }

    @Test
    fun backsOffFullIntervalAfterTransientFailure() = runTest {
        val repo = FakeAutoSyncRepository(oldestSyncMs = null, shouldThrow = true)
        val intervalFlow = MutableStateFlow(5)
        val controller = ForegroundAutoSyncController(
            wallpaperRepository = repo,
            intervalMinutesFlow = intervalFlow,
            clockMs = { testScheduler.currentTime },
        )

        val foregroundJob = launch {
            controller.runWhileInForeground()
        }

        runCurrent()
        assertEquals(1, repo.syncCalls)
        assertTrue(!controller.state.value.isAutoSyncing)

        // Must NOT spin-loop immediately after failure
        advanceTimeBy(4L * 60_000L)
        runCurrent()
        assertEquals(1, repo.syncCalls)

        // Retries only after full 5-minute interval
        advanceTimeBy(2L * 60_000L)
        runCurrent()
        assertEquals(2, repo.syncCalls)

        foregroundJob.cancel()
    }

    private class FakeAutoSyncRepository(
        var oldestSyncMs: Long?,
        private val newCountPerSync: Int = 0,
        private val shouldThrow: Boolean = false,
    ) : WallpaperRepository {
        var syncCalls = 0

        override fun observeWallpapers(): Flow<List<Wallpaper>> = emptyFlow()
        override fun observeEnabledWallpapers(): Flow<List<Wallpaper>> = emptyFlow()
        override fun observeAlbums(): Flow<List<WallpaperAlbum>> = emptyFlow()
        override fun observeFavorites(): Flow<List<Wallpaper>> = emptyFlow()
        override fun observeWallpaper(id: String): Flow<Wallpaper?> = emptyFlow()
        override suspend fun getWallpaperById(id: String): Wallpaper? = null
        override suspend fun ensureDefaultAlbumsSeeded() = Unit
        override suspend fun syncAlbum(urlOverride: String?): Result<AlbumSyncResult> =
            Result.failure(UnsupportedOperationException())

        override suspend fun syncAllEnabledAlbums(): MultiAlbumSyncResult =
            MultiAlbumSyncResult(0, 0, emptyList(), 0, 0L)

        override suspend fun syncSingleAlbum(albumId: String): Result<AlbumSyncResult> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getOldestEnabledAlbumSyncTimeMs(): Long? = oldestSyncMs

        override suspend fun syncIfDue(maxAgeMs: Long): AutoSyncOutcome {
            syncCalls++
            if (shouldThrow) throw RuntimeException("offline")
            val syncedAt = 10_000L + syncCalls * 1_000L
            oldestSyncMs = syncedAt
            return AutoSyncOutcome(
                didSync = true,
                newWallpapersCount = newCountPerSync,
                totalWallpapers = 100 + syncCalls * newCountPerSync,
                syncedAtMs = syncedAt,
            )
        }

        override suspend fun syncIfStale(maxAgeMs: Long): Boolean = syncIfDue(maxAgeMs).didSync
        override suspend fun addAlbum(name: String, url: String): Result<WallpaperAlbum> =
            Result.failure(UnsupportedOperationException())

        override suspend fun renameAlbum(albumId: String, newName: String) = Unit
        override suspend fun updateAlbumUrl(albumId: String, newUrl: String) = Unit
        override suspend fun setAlbumEnabled(albumId: String, enabled: Boolean) = Unit
        override suspend fun removeAlbum(albumId: String) = Unit
        override suspend fun updateMetadataFromOriginal(
            wallpaperId: String,
            width: Int,
            height: Int,
            title: String?,
        ) = Unit

        override suspend fun updateDarknessScore(wallpaperId: String, darknessScore: Float) = Unit
        override suspend fun refreshIfLinkExpired(httpCode: Int): Boolean = false
        override suspend fun toggleFavorite(id: String) = Unit
    }
}
