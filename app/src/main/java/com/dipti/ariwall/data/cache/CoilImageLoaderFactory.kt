package com.dipti.ariwall.data.cache

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import com.dipti.ariwall.domain.usecase.CacheMaintenanceGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File

class CoilImageLoaderFactory(
    context: Context,
    private val okHttpClient: OkHttpClient,
) : CacheMaintenanceGateway {

    private val appContext = context.applicationContext

    val thumbnailsDiskCacheDir: File = File(appContext.cacheDir, THUMBNAILS_DIR)
    val originalsDiskCacheDir: File = File(appContext.cacheDir, ORIGINALS_COIL_DIR)
    val originalsRawDir: File = File(appContext.cacheDir, ORIGINALS_RAW_DIR)
    val sharedWallpapersDir: File = File(appContext.cacheDir, SHARED_DIR)

    val thumbnailImageLoader: ImageLoader by lazy {
        ImageLoader.Builder(appContext)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(appContext, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(thumbnailsDiskCacheDir.toOkioPath())
                    .maxSizeBytes(THUMBNAILS_DISK_CACHE_BYTES)
                    .build()
            }
            // Hardware bitmaps give GPU-backed rendering with lower RAM/CPU draw on grids
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    val originalImageLoader: ImageLoader by lazy {
        ImageLoader.Builder(appContext)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCache {
                DiskCache.Builder()
                    .directory(originalsDiskCacheDir.toOkioPath())
                    .maxSizeBytes(ORIGINALS_DISK_CACHE_BYTES)
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }

    override suspend fun calculateDiskCacheBytes(): Long = withContext(Dispatchers.IO) {
        val managedDirs = listOf(
            thumbnailsDiskCacheDir,
            originalsDiskCacheDir,
            originalsRawDir,
            sharedWallpapersDir,
        )
        managedDirs.sumOf { directorySize(it) }
    }

    override suspend fun clearAllCaches(): Long = withContext(Dispatchers.IO) {
        thumbnailImageLoader.memoryCache?.clear()
        thumbnailImageLoader.diskCache?.clear()
        originalImageLoader.memoryCache?.clear()
        originalImageLoader.diskCache?.clear()

        listOf(
            thumbnailsDiskCacheDir,
            originalsDiskCacheDir,
            originalsRawDir,
            sharedWallpapersDir,
        ).forEach { dir ->
            if (dir.exists()) {
                dir.listFiles()?.forEach { child ->
                    child.deleteRecursively()
                }
            }
        }
        calculateDiskCacheBytes()
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    companion object {
        const val THUMBNAILS_DIR = "coil_thumbnails"
        const val ORIGINALS_COIL_DIR = "coil_originals"
        const val ORIGINALS_RAW_DIR = "originals_raw"
        const val SHARED_DIR = "shared_wallpapers"

        private const val THUMBNAILS_DISK_CACHE_BYTES = 150L * 1024L * 1024L
        private const val ORIGINALS_DISK_CACHE_BYTES = 250L * 1024L * 1024L
    }
}
