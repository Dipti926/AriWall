package com.dipti.ariwall.domain.model

data class UserSettings(
    val albumUrl: String = DEFAULT_ALBUM_URL,
    val dynamicColorEnabled: Boolean = false,
    val trueOledDarkEnabled: Boolean = true,
    val selectedSourceAlbumId: String? = null,
    val lastSyncedAtMs: Long? = null,
    val albumTitle: String? = null,
    val galleryFolderName: String = DEFAULT_GALLERY_FOLDER,
) {
    companion object {
        const val DEFAULT_ALBUM_URL = "https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8"
        const val DEFAULT_GALLERY_FOLDER = "Pictures/AlbumWalls"
    }
}
