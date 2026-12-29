package com.dipti.ariwall.data.media

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.dipti.ariwall.domain.usecase.WallpaperDownloadGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

class MediaStoreSaver(
    context: Context,
) : WallpaperDownloadGateway {

    private val appContext = context.applicationContext

    override suspend fun saveToGallery(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IOException("Original image file is unavailable.")
            }

            val normalizedMime = mimeType.ifBlank { "image/jpeg" }
            val ext = extensionForMime(normalizedMime)
            val safeId = wallpaperId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "wall" }
            val displayName = "AriWall_${safeId}_${System.currentTimeMillis()}.$ext"
            val relativePath = "${Environment.DIRECTORY_PICTURES}/AlbumWalls"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, normalizedMime)
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val resolver = appContext.contentResolver
            val insertedUri = resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values,
            ) ?: throw IOException("Could not create gallery entry in $relativePath.")

            try {
                resolver.openOutputStream(insertedUri)?.use { output ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                    output.flush()
                } ?: throw IOException("Failed to open gallery output stream.")

                val completeValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, completeValues, null, null)
                insertedUri.toString()
            } catch (throwable: Throwable) {
                resolver.delete(insertedUri, null, null)
                throw throwable
            }
        }
    }

    private fun extensionForMime(mimeType: String): String = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }
}
