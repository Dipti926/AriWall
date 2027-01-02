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
    val autoRotateIntervalMinutes: Int = DEFAULT_AUTO_ROTATE_INTERVAL_MINUTES,
    val autoRotateTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val autoRotateSource: AutoRotateSource = AutoRotateSource.ALL_ALBUMS,
    val autoRotateSourceId: String? = null,
    val autoRotateAllowMetered: Boolean = false,
    val autoRotateLastRotatedAtMs: Long? = null,
    val autoRotateNextDueAtMs: Long? = null,
    /** The automatically chosen wallpaper currently on screen, or null if the user set their own. */
    val autoRotateCurrentWallpaperId: String? = null,
    val learnTasteEnabled: Boolean = true,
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
        const val DEFAULT_AUTO_ROTATE_INTERVAL_MINUTES = 24 * 60
        val SYNC_INTERVAL_OPTIONS_MINUTES = listOf(0, 5, 15, 30, 60)
        val AUTO_ROTATE_INTERVAL_OPTIONS_MINUTES = listOf(15, 30, 60, 180, 360, 720, 1440, 2880)
    }
}
