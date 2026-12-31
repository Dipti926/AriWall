package com.dipti.ariwall.domain.model

data class UserSettings(
    val albumUrl: String = DEFAULT_ALBUM_URL,
    val dynamicColorEnabled: Boolean = false,
    val trueOledDarkEnabled: Boolean = true,
    val selectedSourceAlbumId: String? = null,
    val foregroundSyncIntervalMinutes: Int = DEFAULT_FOREGROUND_SYNC_MINUTES,
    val lastSyncedAtMs: Long? = null,
    val albumTitle: String? = null,
    val galleryFolderName: String = DEFAULT_GALLERY_FOLDER,
    val dohEnabled: Boolean = false,
    val autoRotateEnabled: Boolean = false,
    val autoRotateIntervalHours: Int = DEFAULT_AUTO_ROTATE_INTERVAL_HOURS,
    val autoRotateTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val autoRotateSource: AutoRotateSource = AutoRotateSource.ALL_ALBUMS,
    val autoRotateSourceId: String? = null,
    val autoRotateAllowMetered: Boolean = false,
    val autoRotateLastRotatedAtMs: Long? = null,
    val enabledSourceIds: Set<String> = WallpaperSource.defaultEnabledIds(),
    val unsplashAccessKey: String = "",
    val pexelsApiKey: String = "",
    val wallhavenApiKey: String = "",
    val githubToken: String = "",
) {
    companion object {
        const val DEFAULT_ALBUM_URL = "https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8"
        const val DEFAULT_GALLERY_FOLDER = "Pictures/AlbumWalls"
        const val DEFAULT_FOREGROUND_SYNC_MINUTES = 15
        const val DEFAULT_AUTO_ROTATE_INTERVAL_HOURS = 24
        val SYNC_INTERVAL_OPTIONS_MINUTES = listOf(0, 5, 15, 30, 60)
        val AUTO_ROTATE_INTERVAL_OPTIONS_HOURS = listOf(6, 12, 24, 48)
    }
}
