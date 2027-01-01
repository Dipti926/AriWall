package com.dipti.ariwall.data.media

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.dipti.ariwall.domain.usecase.WallpaperShareGateway
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
            val type = mimeType.ifBlank { "image/jpeg" }
            val contentUri = exposeCopy(sourceFile, wallpaperId, type)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                this.type = type
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newUri(appContext.contentResolver, "AriWall Wallpaper", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            chooser(sendIntent, "Share Wallpaper")
        }
    }

    override suspend fun createSetWithIntent(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val type = mimeType.ifBlank { "image/jpeg" }
            val contentUri = exposeCopy(sourceFile, wallpaperId, type)
            // ACTION_ATTACH_DATA is the "Set as…" action that galleries, launchers and wallpaper
            // apps register for; some of them read the type from this extra instead of the intent.
            val setAsIntent = Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(contentUri, type)
                putExtra("mimeType", type)
                clipData = ClipData.newUri(appContext.contentResolver, "AriWall Wallpaper", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            chooser(setAsIntent, "Set wallpaper with")
        }
    }

    private fun chooser(intent: Intent, title: String): Intent =
        Intent.createChooser(intent, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun exposeCopy(sourceFile: File, wallpaperId: String, mimeType: String): Uri {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            throw IOException("Original wallpaper file is not ready to share yet.")
        }
        if (!sharedDir.exists()) {
            sharedDir.mkdirs()
        }

        // Keep only recent share copies to prevent uncontrolled cache growth
        pruneOldShares()

        val safeId = wallpaperId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "wall" }
        val shareFile = File(sharedDir, "AriWall_$safeId.${extensionForMime(mimeType)}")
        sourceFile.copyTo(shareFile, overwrite = true)
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", shareFile)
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
