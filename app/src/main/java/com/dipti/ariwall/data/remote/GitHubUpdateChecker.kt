package com.dipti.ariwall.data.remote

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val htmlUrl: String,
)

class GitHubUpdateChecker(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val owner: String = "Dipti926",
    private val repo: String = "AriWall",
) {

    private val appContext = context.applicationContext

    suspend fun checkForUpdate(currentVersionName: String): Result<AppReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "AriWall-Android-Updater")
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("GitHub returned HTTP ${response.code}")
                    }
                    val body = response.body?.string() ?: throw IOException("Empty response from GitHub")
                    val release = parseLatestReleaseJson(body)
                    if (isNewerVersion(release.tagName, currentVersionName)) {
                        release
                    } else {
                        null
                    }
                }
            }
        }

    fun downloadAndInstallApk(
        release: AppReleaseInfo,
        onError: (String) -> Unit,
    ) {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            onError("No APK asset attached to ${release.tagName}.")
            return
        }

        val fileName = release.apkFileName?.takeIf { it.isNotBlank() }
            ?: "AriWall-${release.tagName}.apk"

        val downloadDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir != null) {
            val existing = File(downloadDir, fileName)
            if (existing.exists()) existing.delete()
        }

        val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (downloadManager == null) {
            onError("DownloadManager is unavailable on this device.")
            return
        }

        val request = DownloadManager.Request(Uri.parse(downloadUrl))
            .setTitle("AriWall ${release.tagName}")
            .setDescription("Downloading app update...")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                fileName,
            )

        val downloadId = runCatching { downloadManager.enqueue(request) }
            .getOrElse {
                onError(it.message ?: "Failed to start APK download.")
                return
            }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != downloadId) return
                runCatching { appContext.unregisterReceiver(this) }

                val apkFile = if (downloadDir != null) File(downloadDir, fileName) else null
                if (apkFile != null && apkFile.exists() && apkFile.length() > 0L) {
                    launchApkInstaller(apkFile, onError)
                } else {
                    val uri = downloadManager.getUriForDownloadedFile(downloadId)
                    if (uri != null) {
                        val installIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { appContext.startActivity(installIntent) }
                            .onFailure { onError("Unable to open installer: ${it.message}") }
                    } else {
                        onError("Downloaded APK file could not be found.")
                    }
                }
            }
        }

        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    private fun launchApkInstaller(apkFile: File, onError: (String) -> Unit) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }.onFailure { err ->
            onError(err.message ?: "Unable to launch package installer.")
        }
    }

    companion object {
        fun parseLatestReleaseJson(json: String): AppReleaseInfo {
            val obj = JSONObject(json)
            val tagName = obj.optString("tag_name", "").trim()
            val body = obj.optString("body", "").trim()
            val htmlUrl = obj.optString("html_url", "https://github.com/Dipti926/AriWall/releases")
            val assets = obj.optJSONArray("assets")

            var releaseApkUrl: String? = null
            var releaseApkName: String? = null
            var fallbackApkUrl: String? = null
            var fallbackApkName: String? = null

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dlUrl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) {
                        if (name.contains("release", ignoreCase = true)) {
                            releaseApkUrl = dlUrl
                            releaseApkName = name
                        } else if (fallbackApkUrl == null) {
                            fallbackApkUrl = dlUrl
                            fallbackApkName = name
                        }
                    }
                }
            }

            return AppReleaseInfo(
                tagName = tagName,
                versionName = normalizeVersion(tagName),
                releaseNotes = body,
                apkDownloadUrl = releaseApkUrl ?: fallbackApkUrl,
                apkFileName = releaseApkName ?: fallbackApkName,
                htmlUrl = htmlUrl,
            )
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remoteParts = normalizeVersion(remoteTag).split('.').mapNotNull { it.toIntOrNull() }
            val currentParts = normalizeVersion(currentVersion).split('.').mapNotNull { it.toIntOrNull() }
            if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }
    }
}
