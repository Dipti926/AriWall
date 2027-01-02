package com.dipti.ariwall.data.taste

import android.content.Context
import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.sync.AutoRotateScheduler
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository
import com.dipti.ariwall.domain.taste.TasteSignal

/** Single place where screens report what the user did with a wallpaper. */
class WallpaperFeedback(
    context: Context,
    private val preferences: UserPreferencesRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val tasteRepository: TasteRepository,
) {
    private val appContext = context.applicationContext

    suspend fun onDownloaded(wallpaper: Wallpaper) = tasteRepository.record(TasteSignal.DOWNLOADED, wallpaper)

    suspend fun onShared(wallpaper: Wallpaper) = tasteRepository.record(TasteSignal.SHARED, wallpaper)

    suspend fun onFavoriteToggled(wallpaper: Wallpaper) = tasteRepository.record(
        if (wallpaper.isFavorite) TasteSignal.FAVORITED else TasteSignal.UNFAVORITED,
        wallpaper,
    )

    /** A wallpaper set by hand also restarts the rotation interval, so it is not replaced moments later. */
    suspend fun onSetManually(wallpaper: Wallpaper) {
        tasteRepository.record(TasteSignal.APPLIED, wallpaper)
        val settings = preferences.getCurrentSettings()
        if (!settings.autoRotateEnabled) return

        settings.autoRotateCurrentWallpaperId
            ?.takeIf { it != wallpaper.id }
            ?.let { wallpaperRepository.getWallpaperById(it) }
            ?.let { tasteRepository.record(TasteSignal.REPLACED, it) }
        preferences.clearAutoRotateCurrentWallpaper()
        preferences.updateAutoRotateNextDueAt(
            System.currentTimeMillis() + RotationSchedule.intervalMs(settings.autoRotateIntervalMinutes)
        )
        AutoRotateScheduler.sync(appContext, preferences)
    }
}
