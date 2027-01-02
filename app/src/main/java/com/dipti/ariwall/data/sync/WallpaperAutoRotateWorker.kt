package com.dipti.ariwall.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dipti.ariwall.AriWallApplication
import com.dipti.ariwall.domain.model.UserSettings

/** Background entry point for automatic wallpaper changes and for downloading the next ones. */
class WallpaperAutoRotateWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? AriWallApplication)?.container ?: return Result.failure()
        val engine = container.wallpaperRotationEngine
        val mode = inputData.getString(KEY_MODE)

        if (mode == MODE_PREFETCH) {
            return if (engine.prefetch() || runAttemptCount >= MAX_RETRIES) Result.success() else Result.retry()
        }

        val settings = container.userPreferencesRepository.getCurrentSettings()
        val force = mode == MODE_FORCE
        val canDownload = isNetworkUsable(allowMetered = force || settings.autoRotateAllowMetered)
        val outcome = engine.rotate(force = force, allowDownload = canDownload)
        scheduleNext(container.userPreferencesRepository.getCurrentSettings(), outcome)

        return if (outcome == RotationOutcome.FAILED && runAttemptCount < MAX_RETRIES) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private fun scheduleNext(settings: UserSettings, outcome: RotationOutcome) {
        if (!settings.autoRotateEnabled) return
        AutoRotateScheduler.setAlarm(applicationContext, settings)
        when (outcome) {
            RotationOutcome.ROTATED ->
                AutoRotateScheduler.enqueuePrefetch(applicationContext, settings.autoRotateAllowMetered)
            RotationOutcome.NEEDS_NETWORK ->
                AutoRotateScheduler.enqueueWhenNetworkReturns(applicationContext, settings.autoRotateAllowMetered)
            else -> Unit
        }
    }

    private fun isNetworkUsable(allowMetered: Boolean): Boolean {
        val connectivity = applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (allowMetered || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "ariwall_auto_rotate_periodic"
        const val UNIQUE_IMMEDIATE_WORK_NAME = "ariwall_auto_rotate_now"
        const val KEY_MODE = "mode"
        const val MODE_PREFETCH = "prefetch"
        const val MODE_FORCE = "force"
        private const val MAX_RETRIES = 4
    }
}
