package com.dipti.ariwall.data.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.dipti.ariwall.domain.model.ColorBucket
import com.dipti.ariwall.domain.model.VisualAnalysis
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Measures darkness, dominant colour and (where a source does not report them) real dimensions
 * from thumbnails already cached on disk, using a tiny 24x24 software bitmap so the grid's
 * hardware bitmaps remain untouched.
 *
 * Results are written in batches: every write makes all wallpaper lists re-query, which is
 * noticeable while scrolling a library of several thousand photos.
 */
class ThumbnailPaletteAnalyzer(
    private val appContext: Context,
    private val thumbnailImageLoader: ImageLoader,
    private val wallpaperRepository: WallpaperRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semaphore = Semaphore(permits = 2)
    private val inFlightIds = ConcurrentHashMap.newKeySet<String>()
    private val pending = ConcurrentHashMap<String, VisualAnalysis>()
    private val flushScheduled = AtomicBoolean(false)

    fun enqueueIfNeeded(
        wallpaper: Wallpaper,
        diskCacheKey: String?,
    ) {
        if (diskCacheKey.isNullOrBlank() || !needsAnalysis(wallpaper)) return
        if (pending.containsKey(wallpaper.id) || !inFlightIds.add(wallpaper.id)) return

        scope.launch {
            try {
                semaphore.withPermit {
                    analyzeFromCache(wallpaper, diskCacheKey)?.let { analysis ->
                        pending[wallpaper.id] = analysis
                        scheduleFlush()
                    }
                }
            } finally {
                inFlightIds.remove(wallpaper.id)
            }
        }
    }

    /** Downloads thumbnails if necessary and stores their measurements. Used by auto-rotation. */
    suspend fun analyzeNow(wallpapers: List<Wallpaper>) {
        val analyses = wallpapers.filter(::needsAnalysis).mapNotNull { wallpaper ->
            val request = ImageRequest.Builder(appContext)
                .data(wallpaper.thumbnailUrl)
                .size(TARGET_GRID_PX)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            val key = (thumbnailImageLoader.execute(request) as? SuccessResult)?.diskCacheKey
            key?.let { withContext(Dispatchers.Default) { analyzeFromCache(wallpaper, it) } }
        }
        wallpaperRepository.updateVisualAnalyses(analyses)
    }

    fun cancelPending() {
        scope.coroutineContext.cancelChildren()
        inFlightIds.clear()
        flushScheduled.set(false)
        if (pending.isNotEmpty()) scheduleFlush(delayMs = 0L)
    }

    private fun needsAnalysis(wallpaper: Wallpaper): Boolean =
        wallpaper.darknessScore < 0f || wallpaper.dominantColorHex == null || needsDimensions(wallpaper)

    /** When thumbnail and original are the same file, its header holds the true image size. */
    private fun needsDimensions(wallpaper: Wallpaper): Boolean =
        wallpaper.width <= 0 && wallpaper.thumbnailUrl == wallpaper.originalUrl

    private fun scheduleFlush(delayMs: Long = FLUSH_DELAY_MS) {
        if (!flushScheduled.compareAndSet(false, true)) return
        scope.launch {
            delay(delayMs)
            flushScheduled.set(false)
            val batch = pending.values.take(MAX_BATCH)
            wallpaperRepository.updateVisualAnalyses(batch)
            batch.forEach { pending.remove(it.wallpaperId, it) }
            if (pending.isNotEmpty()) scheduleFlush()
        }
    }

    private fun analyzeFromCache(wallpaper: Wallpaper, diskCacheKey: String): VisualAnalysis? {
        val diskCache = thumbnailImageLoader.diskCache ?: return null
        val snapshot = diskCache.openSnapshot(diskCacheKey) ?: return null
        return snapshot.use { snap ->
            val filePath = snap.data.toFile().absolutePath
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = (minOf(bounds.outWidth, bounds.outHeight) / TARGET_GRID_PX).coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = false
            }
            val decoded = BitmapFactory.decodeFile(filePath, options) ?: return@use null
            val scaled = Bitmap.createScaledBitmap(decoded, TARGET_GRID_PX, TARGET_GRID_PX, true)
            if (scaled !== decoded) decoded.recycle()

            val pixels = IntArray(TARGET_GRID_PX * TARGET_GRID_PX)
            scaled.getPixels(pixels, 0, TARGET_GRID_PX, 0, 0, TARGET_GRID_PX, TARGET_GRID_PX)
            scaled.recycle()

            val darkPixels = pixels.count { pixel ->
                0.2126f * Color.red(pixel) + 0.7152f * Color.green(pixel) + 0.0722f * Color.blue(pixel) <
                    DARK_LUMINANCE_CUTOFF
            }
            val reportSize = needsDimensions(wallpaper)
            VisualAnalysis(
                wallpaperId = wallpaper.id,
                darknessScore = darkPixels.toFloat() / pixels.size,
                dominantColorHex = ColorBucket.dominantHex(pixels),
                width = if (reportSize) bounds.outWidth.coerceAtLeast(0) else 0,
                height = if (reportSize) bounds.outHeight.coerceAtLeast(0) else 0,
            )
        }
    }

    private companion object {
        const val TARGET_GRID_PX = 24
        const val DARK_LUMINANCE_CUTOFF = 52f
        const val FLUSH_DELAY_MS = 1_500L
        const val MAX_BATCH = 200
    }
}
