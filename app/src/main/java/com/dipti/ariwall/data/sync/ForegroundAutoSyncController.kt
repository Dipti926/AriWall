package com.dipti.ariwall.data.sync

import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive

data class ForegroundSyncState(
    val isAutoSyncing: Boolean = false,
    val lastAutoSyncedAtMs: Long? = null,
    val lastNewCount: Int = 0,
)

sealed interface ForegroundSyncEvent {
    data class NewWallpapersFound(val count: Int) : ForegroundSyncEvent
}

/**
 * Periodically checks enabled albums for newly added wallpapers strictly while the app
 * is open in the foreground (`repeatOnLifecycle(Lifecycle.State.STARTED)`).
 * Cancels immediately when the app moves to the background (`ON_STOP`).
 */
class ForegroundAutoSyncController(
    private val wallpaperRepository: WallpaperRepository,
    private val intervalMinutesFlow: Flow<Int>,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(ForegroundSyncState())
    val state: StateFlow<ForegroundSyncState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ForegroundSyncEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ForegroundSyncEvent> = _events.asSharedFlow()

    @Volatile
    private var lastAttemptMs: Long = 0L

    suspend fun runWhileInForeground() {
        wallpaperRepository.ensureDefaultAlbumsSeeded()

        intervalMinutesFlow
            .distinctUntilChanged()
            .collectLatest { intervalMinutes ->
                if (intervalMinutes <= 0) {
                    // Manual mode: still bootstrap once if cache is completely empty / never synced
                    val oldestSync = wallpaperRepository.getOldestEnabledAlbumSyncTimeMs()
                    if (oldestSync == null) {
                        runSingleCheck(maxAgeMs = WallpaperRepository.DEFAULT_STALE_INTERVAL_MS)
                    }
                    return@collectLatest
                }

                val intervalMs = intervalMinutes * 60_000L
                while (currentCoroutineContext().isActive) {
                    val now = clockMs()
                    val oldestSync = wallpaperRepository.getOldestEnabledAlbumSyncTimeMs()
                    val referenceMs = when {
                        oldestSync == null && lastAttemptMs == 0L -> null
                        oldestSync == null -> lastAttemptMs
                        else -> maxOf(oldestSync, lastAttemptMs)
                    }

                    val waitMs = if (referenceMs == null) {
                        0L
                    } else {
                        val elapsed = (now - referenceMs).coerceAtLeast(0L)
                        (intervalMs - elapsed).coerceAtLeast(0L)
                    }

                    if (waitMs > 0L) {
                        delay(waitMs)
                    }

                    if (!currentCoroutineContext().isActive) break
                    lastAttemptMs = clockMs()
                    runSingleCheck(maxAgeMs = intervalMs)
                    delay(intervalMs)
                }
            }
    }

    private suspend fun runSingleCheck(maxAgeMs: Long) {
        _state.update { it.copy(isAutoSyncing = true) }
        try {
            val outcome = wallpaperRepository.syncIfDue(maxAgeMs)
            if (outcome.didSync) {
                _state.update {
                    it.copy(
                        lastAutoSyncedAtMs = outcome.syncedAtMs,
                        lastNewCount = outcome.newWallpapersCount,
                    )
                }
                if (outcome.newWallpapersCount > 0) {
                    _events.tryEmit(ForegroundSyncEvent.NewWallpapersFound(outcome.newWallpapersCount))
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            // Back off cleanly for the configured interval on transient offline errors.
        } finally {
            _state.update { it.copy(isAutoSyncing = false) }
        }
    }
}
