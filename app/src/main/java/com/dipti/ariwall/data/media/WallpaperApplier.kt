package com.dipti.ariwall.data.media

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.domain.usecase.WallpaperApplyGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

class WallpaperApplier(
    context: Context,
) : WallpaperApplyGateway {

    private val appContext = context.applicationContext

    override suspend fun apply(
        file: File,
        target: WallpaperTarget,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || file.length() == 0L) {
                throw IOException("Wallpaper image file is missing.")
            }

            val wallpaperManager = WallpaperManager.getInstance(appContext)
            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)

            val displayMetrics = appContext.resources.displayMetrics
            val reqWidth = maxOf(displayMetrics.widthPixels, wallpaperManager.desiredMinimumWidth)
                .coerceIn(1080, MAX_WALLPAPER_DIMENSION_PX)
            val reqHeight = maxOf(displayMetrics.heightPixels, wallpaperManager.desiredMinimumHeight)
                .coerceIn(1920, MAX_WALLPAPER_DIMENSION_PX)

            val inSampleSize = computeSampleSize(
                srcWidth = bounds.outWidth,
                srcHeight = bounds.outHeight,
                maxWidth = reqWidth,
                maxHeight = reqHeight,
            )

            // Prefer zero-heap setStream when image dimensions and file size are safe.
            if (inSampleSize == 1 && file.length() <= MAX_DIRECT_STREAM_BYTES) {
                FileInputStream(file).use { stream ->
                    wallpaperManager.setStream(stream, null, true, flags)
                }
            } else {
                val bitmap = decodeSafely(file, inSampleSize)
                try {
                    wallpaperManager.setBitmap(bitmap, null, true, flags)
                } finally {
                    bitmap.recycle()
                }
            }
            Unit
        }
    }

    private fun decodeSafely(file: File, initialSampleSize: Int): Bitmap {
        var sampleSize = initialSampleSize.coerceAtLeast(1)
        repeat(3) {
            try {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                return BitmapFactory.decodeFile(file.absolutePath, options)
                    ?: throw IOException("Unable to decode wallpaper image.")
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
            }
        }
        throw IOException("Image is too large to decode safely into wallpaper memory.")
    }

    private fun computeSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        maxWidth: Int,
        maxHeight: Int,
    ): Int {
        if (srcWidth <= 0 || srcHeight <= 0) return 1
        var sampleSize = 1
        while (
            srcWidth / (sampleSize * 2) >= maxWidth &&
            srcHeight / (sampleSize * 2) >= maxHeight
        ) {
            sampleSize *= 2
        }
        while (
            srcWidth / sampleSize > MAX_WALLPAPER_DIMENSION_PX ||
            srcHeight / sampleSize > MAX_WALLPAPER_DIMENSION_PX
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private companion object {
        const val MAX_WALLPAPER_DIMENSION_PX = 4096
        const val MAX_DIRECT_STREAM_BYTES = 12L * 1024L * 1024L
    }
}
