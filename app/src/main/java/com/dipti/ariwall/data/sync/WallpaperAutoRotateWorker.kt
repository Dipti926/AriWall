package com.dipti.ariwall.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dipti.ariwall.AriWallApplication
import com.dipti.ariwall.domain.model.AutoRotateSource
import com.dipti.ariwall.domain.model.ExpiredImageUrlException
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategory
import kotlinx.coroutines.flow.first

/**
 * Battery-friendly WorkManager worker for automatic wallpaper rotation.
 * Runs only under OS-scheduled constraints (no foreground service or wake locks).
 */
class WallpaperAutoRotateWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AriWallApplication ?: return Result.failure()
        val container = app.container
        val prefs = container.userPreferencesRepository
        val settings = prefs.getCurrentSettings()
        val repo = container.wallpaperRepository

        val candidates: List<Wallpaper> = when (settings.autoRotateSource) {
            AutoRotateSource.FAVORITES -> repo.observeFavorites().first()
            AutoRotateSource.ALL_ALBUMS -> repo.observeEnabledWallpapers().first().distinctBy { it.baseUrl }
            AutoRotateSource.ALBUM -> {
                val albumId = settings.autoRotateSourceId
                if (albumId.isNullOrBlank()) {
                    repo.observeEnabledWallpapers().first().distinctBy { it.baseUrl }
                } else {
                    repo.observeEnabledWallpapers().first()
                        .filter { it.albumId == albumId }
                        .distinctBy { it.baseUrl }
                }
            }
            AutoRotateSource.CATEGORY -> {
                val category = settings.autoRotateSourceId?.let { WallpaperCategory.fromId(it) }
                val all = repo.observeEnabledWallpapers().first().distinctBy { it.baseUrl }
                if (category == null) all else all.filter { category in it.categories }
            }
        }

        if (candidates.isEmpty()) {
            return Result.success()
        }

        val chosen = candidates.random()
        val downloadResult = container.originalImageCache.getOrDownload(chosen)
        val info = downloadResult.getOrElse { error ->
            if (error is ExpiredImageUrlException) {
                repo.refreshIfLinkExpired(error.httpCode)
                val refreshed = repo.getWallpaperById(chosen.id)
                if (refreshed != null) {
                    container.originalImageCache.getOrDownload(refreshed).getOrNull()
                } else {
                    null
                }
            } else {
                null
            }
        } ?: return Result.retry()

        val applied = container.applyWallpaperUseCase(info.file, settings.autoRotateTarget)
        return if (applied.isSuccess) {
            prefs.updateAutoRotateLastRotatedAt(System.currentTimeMillis())
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "ariwall_auto_rotate_periodic"
        const val UNIQUE_IMMEDIATE_WORK_NAME = "ariwall_auto_rotate_now"
    }
}
