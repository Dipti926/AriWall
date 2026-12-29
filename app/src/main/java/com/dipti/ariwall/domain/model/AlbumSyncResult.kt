package com.dipti.ariwall.domain.model

data class AlbumSyncResult(
    val totalCount: Int,
    val albumTitle: String?,
    val syncedAtMs: Long,
    val resolvedUrl: String,
)

data class MultiAlbumSyncResult(
    val totalAlbumsAttempted: Int,
    val succeededAlbums: Int,
    val failedAlbums: List<Pair<String, String>>,
    val totalWallpapers: Int,
    val syncedAtMs: Long,
)

data class AutoSyncOutcome(
    val didSync: Boolean,
    val newWallpapersCount: Int,
    val totalWallpapers: Int,
    val syncedAtMs: Long?,
)
