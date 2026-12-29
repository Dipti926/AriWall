package com.dipti.ariwall.domain.model

data class WallpaperAlbum(
    val id: String,
    val name: String,
    val url: String,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val itemCount: Int = 0,
    val lastError: String? = null,
) {
    companion object {
        const val DEFAULT_ALBUM_1_ID = "album_default_1"
        const val DEFAULT_ALBUM_1_NAME = "Visual Vibes"
        const val DEFAULT_ALBUM_1_URL = "https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8"

        const val DEFAULT_ALBUM_2_ID = "album_default_2"
        const val DEFAULT_ALBUM_2_NAME = "D O M Â"
        const val DEFAULT_ALBUM_2_URL = "https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9"

        const val DEFAULT_ALBUM_3_ID = "album_default_3"
        const val DEFAULT_ALBUM_3_NAME = "Wallpaper Zone"
        const val DEFAULT_ALBUM_3_URL = "https://photos.app.goo.gl/1rM89NyrsVxUTjCv2"

        fun defaults(): List<WallpaperAlbum> = listOf(
            WallpaperAlbum(
                id = DEFAULT_ALBUM_1_ID,
                name = DEFAULT_ALBUM_1_NAME,
                url = DEFAULT_ALBUM_1_URL,
                isEnabled = true,
                isDefault = true,
                sortOrder = 0,
            ),
            WallpaperAlbum(
                id = DEFAULT_ALBUM_2_ID,
                name = DEFAULT_ALBUM_2_NAME,
                url = DEFAULT_ALBUM_2_URL,
                isEnabled = true,
                isDefault = true,
                sortOrder = 1,
            ),
            WallpaperAlbum(
                id = DEFAULT_ALBUM_3_ID,
                name = DEFAULT_ALBUM_3_NAME,
                url = DEFAULT_ALBUM_3_URL,
                isEnabled = true,
                isDefault = true,
                sortOrder = 2,
            ),
        )
    }
}
