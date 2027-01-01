package com.dipti.ariwall.data.cache

import android.graphics.BitmapFactory
import com.dipti.ariwall.domain.model.ExpiredImageUrlException
import com.dipti.ariwall.domain.model.OriginalImageInfo
import com.dipti.ariwall.domain.model.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

class OriginalImageCache(
    private val cacheDir: File,
    private val okHttpClient: OkHttpClient,
    private val maxCacheBytes: Long = DEFAULT_MAX_CACHE_BYTES,
) {
    suspend fun getOrDownload(
        wallpaper: Wallpaper,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Result<OriginalImageInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }

            findCachedFile(wallpaper.id)?.let { existing ->
                existing.setLastModified(System.currentTimeMillis())
                val info = inspectFile(existing)
                onProgress(info.sizeBytes, info.sizeBytes)
                return@runCatching info
            }

            val request = Request.Builder()
                .url(wallpaper.originalUrl)
                .get()
                .build()

            var suggestedTitle: String? = null
            val downloadedFile = okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 403 || response.code == 404) {
                    throw ExpiredImageUrlException(response.code)
                }
                if (!response.isSuccessful) {
                    throw IOException("Failed to load full-resolution wallpaper (HTTP ${response.code})")
                }

                val body = response.body ?: throw IOException("Empty image response body")
                suggestedTitle = parseTitleFromContentDisposition(response.header("Content-Disposition"))
                val contentType = response.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                val extension = extensionFromMimeType(contentType)
                val targetFile = File(cacheDir, "${sanitizeId(wallpaper.id)}.$extension")
                val tempFile = File(cacheDir, "${sanitizeId(wallpaper.id)}.$extension.tmp")

                val totalBytes = body.contentLength()
                var bytesRead = 0L

                try {
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                bytesRead += read
                                onProgress(bytesRead, totalBytes)
                            }
                            output.flush()
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                } catch (throwable: Throwable) {
                    tempFile.delete()
                    throw throwable
                }

                targetFile
            }

            enforceLruBudget()
            inspectFile(downloadedFile, suggestedTitle)
        }
    }

    /** Originals already on disk, keyed by wallpaper id. */
    suspend fun cachedFiles(wallpapers: List<Wallpaper>): Map<String, File> = withContext(Dispatchers.IO) {
        val filesByName = cacheDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") && it.length() > 0L }
            ?.associateBy { it.name.substringBefore('.') }
            .orEmpty()
        if (filesByName.isEmpty()) return@withContext emptyMap()
        wallpapers.mapNotNull { wall -> filesByName[sanitizeId(wall.id)]?.let { wall.id to it } }.toMap()
    }

    private fun findCachedFile(wallpaperId: String): File? {
        val prefix = "${sanitizeId(wallpaperId)}."
        return cacheDir.listFiles()
            ?.firstOrNull { file ->
                file.isFile &&
                    !file.name.endsWith(".tmp") &&
                    file.name.startsWith(prefix) &&
                    file.length() > 0L
            }
    }

    private fun inspectFile(file: File, suggestedTitle: String? = null): OriginalImageInfo {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val mimeType = bounds.outMimeType
            ?.takeIf { it.isNotBlank() }
            ?: mimeTypeFromExtension(file.extension)

        return OriginalImageInfo(
            file = file,
            width = bounds.outWidth.coerceAtLeast(0),
            height = bounds.outHeight.coerceAtLeast(0),
            sizeBytes = file.length(),
            mimeType = mimeType,
            suggestedTitle = suggestedTitle,
        )
    }

    private fun parseTitleFromContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE).find(header)
        val rawName = match?.groupValues?.getOrNull(1)?.trim() ?: return null
        val withoutExt = rawName.substringBeforeLast('.').trim()
        return withoutExt
            .replace('-', ' ')
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .takeIf { it.length in 3..100 }
    }

    private fun enforceLruBudget() {
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") }
            ?.sortedBy { it.lastModified() }
            ?.toMutableList()
            ?: return

        var totalBytes = files.sumOf { it.length() }
        var index = 0
        while (totalBytes > maxCacheBytes && index < files.size - 1) {
            val victim = files[index]
            val victimSize = victim.length()
            if (victim.delete()) {
                totalBytes -= victimSize
            }
            index++
        }
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "wall" }
    }

    private fun extensionFromMimeType(mimeType: String?): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }

    private fun mimeTypeFromExtension(ext: String): String = when (ext.lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/jpeg"
    }

    companion object {
        private const val DEFAULT_MAX_CACHE_BYTES = 250L * 1024L * 1024L
        private const val DEFAULT_BUFFER_SIZE = 32 * 1024
    }
}
