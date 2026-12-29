package com.dipti.ariwall.data.cache

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import coil3.ImageLoader
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * Computes AMOLED darkness scores strictly from already-cached thumbnail files on disk
 * (never re-downloading images from the network) using a tiny 24x24 software bitmap so
 * hardware-accelerated grid bitmaps remain untouched.
 */
class ThumbnailPaletteAnalyzer(
    private val thumbnailImageLoader: ImageLoader,
    private val wallpaperRepository: WallpaperRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semaphore = Semaphore(permits = 2)
    private val inFlightIds = ConcurrentHashMap.newKeySet<String>()

    fun enqueueIfNeeded(
        wallpaper: Wallpaper,
        diskCacheKey: String?,
    ) {
        if (wallpaper.darknessScore >= 0f || diskCacheKey.isNullOrBlank()) return
        if (!inFlightIds.add(wallpaper.id)) return

        scope.launch {
            try {
                semaphore.withPermit {
                    val darkRatio = computeDarkRatioFromCache(diskCacheKey)
                    if (darkRatio != null) {
                        wallpaperRepository.updateDarknessScore(wallpaper.id, darkRatio)
                    }
                }
            } finally {
                inFlightIds.remove(wallpaper.id)
            }
        }
    }

    fun cancelPending() {
        scope.coroutineContext.cancelChildren()
        inFlightIds.clear()
    }

    private fun computeDarkRatioFromCache(diskCacheKey: String): Float? {
        val diskCache = thumbnailImageLoader.diskCache ?: return null
        val snapshot = diskCache.openSnapshot(diskCacheKey) ?: return null
        return snapshot.use { snap ->
            val filePath = snap.data.toFile().absolutePath
            val options = BitmapFactory.Options().apply {
                inSampleSize = SAMPLE_SIZE
                inPreferredConfig = Bitmap.Config.RGB_565
                inMutable = false
            }
            val decoded = BitmapFactory.decodeFile(filePath, options) ?: return@use null
            val scaled = if (decoded.width > TARGET_GRID_PX || decoded.height > TARGET_GRID_PX) {
                Bitmap.createScaledBitmap(decoded, TARGET_GRID_PX, TARGET_GRID_PX, false).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            try {
                val width = scaled.width
                val height = scaled.height
                val total = width * height
                if (total <= 0) return@use null

                var darkPixels = 0
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val pixel = scaled.getPixel(x, y)
                        val luminance =
                            0.2126f * Color.red(pixel) +
                                0.7152f * Color.green(pixel) +
                                0.0722f * Color.blue(pixel)
                        if (luminance < DARK_LUMINANCE_CUTOFF) {
                            darkPixels++
                        }
                    }
                }
                darkPixels.toFloat() / total.toFloat()
            } finally {
                scaled.recycle()
            }
        }
    }

    private companion object {
        const val SAMPLE_SIZE = 16
        const val TARGET_GRID_PX = 24
        const val DARK_LUMINANCE_CUTOFF = 52f
    }
}
