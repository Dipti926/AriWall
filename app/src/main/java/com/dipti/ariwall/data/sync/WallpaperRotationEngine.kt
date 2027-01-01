package com.dipti.ariwall.data.sync

import com.dipti.ariwall.data.cache.OriginalImageCache
import com.dipti.ariwall.data.cache.ThumbnailPaletteAnalyzer
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.taste.TasteRepository
import com.dipti.ariwall.domain.model.AutoRotateSource
import com.dipti.ariwall.domain.model.ExpiredImageUrlException
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.taste.TasteSignal
import com.dipti.ariwall.domain.taste.TastefulPicker
import com.dipti.ariwall.domain.usecase.ApplyWallpaperUseCase
import java.io.File
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class RotationOutcome {
    ROTATED,
    NOT_DUE,
    DISABLED,

    /** Nothing usable is stored on the device, and downloading is not allowed right now. */
    NEEDS_NETWORK,

    /** The chosen source has no wallpapers at all, e.g. an empty favorites list. */
    NO_CANDIDATES,
    FAILED,
}

/**
 * Changes the wallpaper when it is due. Alarms, WorkManager and app start may all trigger this at
 * about the same time; the lock plus the stored due time make sure only one of them acts.
 */
class WallpaperRotationEngine(
    private val preferences: UserPreferencesRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val tasteRepository: TasteRepository,
    private val originalImageCache: OriginalImageCache,
    private val analyzer: ThumbnailPaletteAnalyzer,
    private val applyWallpaper: ApplyWallpaperUseCase,
    private val queue: RotationQueue,
    private val isPhone: Boolean,
    private val picker: TastefulPicker = TastefulPicker(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val rotationMutex = Mutex()
    private val prefetchMutex = Mutex()

    suspend fun rotate(force: Boolean, allowDownload: Boolean): RotationOutcome =
        rotationMutex.withLock { rotateLocked(force, allowDownload) }

    private suspend fun rotateLocked(force: Boolean, allowDownload: Boolean): RotationOutcome {
        val settings = preferences.getCurrentSettings()
        if (!force) {
            if (!settings.autoRotateEnabled) return RotationOutcome.DISABLED
            val due = RotationSchedule.isDue(
                clockMs(), settings.autoRotateNextDueAtMs, settings.autoRotateIntervalMinutes,
            )
            if (!due) return RotationOutcome.NOT_DUE
        }

        val key = queueKey(settings)
        queue.peek(key)?.let { queued ->
            val applied = applyAndRecord(settings, queued.wallpaperId, queued.file, force)
            queue.remove(key, queued.wallpaperId)
            if (applied) return RotationOutcome.ROTATED
        }

        var candidates = loadCandidates(settings)
        if (candidates.isEmpty() && allowDownload && settings.autoRotateSource != AutoRotateSource.FAVORITES) {
            wallpaperRepository.syncIfDue(WallpaperRepository.DEFAULT_STALE_INTERVAL_MS)
            candidates = loadCandidates(settings)
        }
        if (candidates.isEmpty()) return RotationOutcome.NO_CANDIDATES

        val (wallpaper, file) = (if (allowDownload) download(settings, candidates) else null)
            ?: pickAlreadyOnDevice(settings, candidates)
            ?: return if (allowDownload) RotationOutcome.FAILED else RotationOutcome.NEEDS_NETWORK

        return if (applyAndRecord(settings, wallpaper.id, file, force)) {
            RotationOutcome.ROTATED
        } else {
            RotationOutcome.FAILED
        }
    }

    /** Not cancellable: a change that reached the screen must also be recorded, or it happens twice. */
    private suspend fun applyAndRecord(
        settings: UserSettings,
        wallpaperId: String,
        file: File,
        force: Boolean,
    ): Boolean = withContext(NonCancellable) {
        applyWallpaper(file, settings.autoRotateTarget)
            .onSuccess { onRotated(settings, wallpaperId, force) }
            .isSuccess
    }

    /** Tops up the queue. Returns false if it could not be filled and is worth retrying. */
    suspend fun prefetch(): Boolean = prefetchMutex.withLock { prefetchLocked() }

    private suspend fun prefetchLocked(): Boolean {
        val settings = preferences.getCurrentSettings()
        if (!settings.autoRotateEnabled) return true
        val key = queueKey(settings)
        val target = if (settings.autoRotateIntervalMinutes < 6 * 60) QUEUE_SIZE_FREQUENT else QUEUE_SIZE
        var missing = target - queue.entries(key).size
        if (missing <= 0) return true

        val candidates = loadCandidates(settings)
        if (candidates.isEmpty()) return true
        measureSome(candidates)
        val measured = loadCandidates(settings).ifEmpty { candidates }

        while (missing-- > 0) {
            val (wallpaper, file) = download(settings, measured) ?: return false
            // Settings may have changed while downloading; do not overwrite the new queue.
            if (queueKey(preferences.getCurrentSettings()) != key) return true
            queue.add(key, wallpaper.id, file)
        }
        return true
    }

    fun discardQueue() = queue.clear()

    private suspend fun onRotated(settings: UserSettings, wallpaperId: String, force: Boolean) {
        val now = clockMs()
        preferences.recordAutoRotation(
            wallpaperId = wallpaperId,
            rotatedAtMs = now,
            nextDueAtMs = RotationSchedule.nextAfterRotation(
                nowMs = now,
                previousDueMs = settings.autoRotateNextDueAtMs.takeUnless { force },
                intervalMinutes = settings.autoRotateIntervalMinutes,
            ),
        )
        tasteRepository.markShown(wallpaperId)
        settings.autoRotateCurrentWallpaperId
            ?.let { wallpaperRepository.getWallpaperById(it) }
            ?.let { previous ->
                tasteRepository.record(if (force) TasteSignal.SKIPPED else TasteSignal.KEPT, previous)
            }
    }

    private suspend fun loadCandidates(settings: UserSettings): List<Wallpaper> {
        if (settings.autoRotateSource == AutoRotateSource.FAVORITES) {
            return wallpaperRepository.observeFavorites().first()
        }
        val all = wallpaperRepository.observeEnabledWallpapers().first().distinctBy { it.baseUrl }
        val sourceId = settings.autoRotateSourceId
        return when (settings.autoRotateSource) {
            AutoRotateSource.ALBUM ->
                if (sourceId.isNullOrBlank()) all else all.filter { it.albumId == sourceId }
            AutoRotateSource.CATEGORY -> {
                val category = sourceId?.let(WallpaperCategory::fromId)
                if (category == null) all else all.filter { category in it.categories }
            }
            else -> all
        }
    }

    private suspend fun pick(settings: UserSettings, candidates: List<Wallpaper>, excluded: Set<String>): Wallpaper? {
        val historyLimit = (candidates.size * 6 / 10).coerceAtMost(TasteRepository.MAX_HISTORY)
        val queued = queue.entries(queueKey(settings)).map { it.wallpaperId }
        val avoid = tasteRepository.recentlyShownIds(historyLimit) + queued + excluded +
            listOfNotNull(settings.autoRotateCurrentWallpaperId)
        return picker.pick(
            candidates = candidates,
            profile = tasteRepository.profile(),
            recentlyShownIds = avoid,
            // Favorites were chosen one by one, so orientation is the user's call there.
            preferPortrait = isPhone && settings.autoRotateSource != AutoRotateSource.FAVORITES,
        )
    }

    private suspend fun download(settings: UserSettings, candidates: List<Wallpaper>): Pair<Wallpaper, File>? {
        val failed = HashSet<String>()
        repeat(DOWNLOAD_ATTEMPTS) {
            val choice = pick(settings, candidates, failed) ?: return null
            // Use the latest row: links refreshed by a sync supersede the candidate's own.
            val wallpaper = wallpaperRepository.getWallpaperById(choice.id) ?: choice
            val error = originalImageCache.getOrDownload(wallpaper)
                .onSuccess { return wallpaper to it.file }
                .exceptionOrNull()
            failed += choice.id
            if (error is ExpiredImageUrlException) {
                wallpaperRepository.refreshIfLinkExpired(error.httpCode)
            }
        }
        return null
    }

    /** Falls back to originals the user has already opened, so a change still happens offline. */
    private suspend fun pickAlreadyOnDevice(
        settings: UserSettings,
        candidates: List<Wallpaper>,
    ): Pair<Wallpaper, File>? {
        val files = originalImageCache.cachedFiles(candidates)
        val available = candidates.filter { it.id in files && it.id != settings.autoRotateCurrentWallpaperId }
        val choice = pick(settings, available, emptySet()) ?: return null
        return files[choice.id]?.let { choice to it }
    }

    /** Tone and colour are only known for thumbnails seen so far, so measure a few more each time. */
    private suspend fun measureSome(candidates: List<Wallpaper>) {
        val profile = tasteRepository.profile()
        if (profile.isEmpty) return
        val unmeasured = candidates.filter { it.dominantColorHex == null }.shuffled().take(MEASURE_BATCH)
        runCatching { analyzer.analyzeNow(unmeasured) }
    }

    private fun queueKey(settings: UserSettings): String =
        "${settings.autoRotateSource.id}:${settings.autoRotateSourceId.orEmpty()}"

    private companion object {
        const val QUEUE_SIZE = 3
        const val QUEUE_SIZE_FREQUENT = 6
        const val DOWNLOAD_ATTEMPTS = 3
        const val MEASURE_BATCH = 16
    }
}
