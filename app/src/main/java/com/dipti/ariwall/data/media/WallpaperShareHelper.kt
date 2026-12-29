package com.dipti.ariwall.data.media

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.dipti.ariwall.domain.usecase.WallpaperShareGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class WallpaperShareHelper(
    context: Context,
    private val sharedDir: File,
) : WallpaperShareGateway {

    private val appContext = context.applicationContext

    override suspend fun createShareIntent(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IOException("Original wallpaper file is not ready to share yet.")
            }

            if (!sharedDir.exists()) {
                sharedDir.mkdirs()
            }

            // Keep only recent share copies to prevent uncontrolled cache growth
            pruneOldShares()

            val normalizedMime = mimeType.ifBlank { "image/jpeg" }
            val ext = extensionForMime(normalizedMime)
            val safeId = wallpaperId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "wall" }
            val shareFile = File(sharedDir, "AriWall_$safeId.$ext")
            sourceFile.copyTo(shareFile, overwrite = true)

            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                shareFile,
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = normalizedMime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newUri(appContext.contentResolver, "AriWall Wallpaper", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            Intent.createChooser(sendIntent, "Share Wallpaper").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun pruneOldShares() {
        val files = sharedDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(MAX_RETAINED_SHARE_FILES).forEach { it.delete() }
    }

    private fun extensionForMime(mimeType: String): String = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }

    private companion object {
        const val MAX_RETAINED_SHARE_FILES = 6
    }
}
