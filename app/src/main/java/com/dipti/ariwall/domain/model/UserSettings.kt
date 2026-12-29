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
) {
    companion object {
        const val DEFAULT_ALBUM_URL = "https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8"
        const val DEFAULT_GALLERY_FOLDER = "Pictures/AlbumWalls"
        const val DEFAULT_FOREGROUND_SYNC_MINUTES = 15
        val SYNC_INTERVAL_OPTIONS_MINUTES = listOf(0, 5, 15, 30, 60)
    }
}
