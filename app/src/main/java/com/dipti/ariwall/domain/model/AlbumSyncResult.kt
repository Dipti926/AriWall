package com.dipti.ariwall.domain.model

data class AlbumSyncResult(
    val totalCount: Int,
    val albumTitle: String?,
    val syncedAtMs: Long,
    val resolvedUrl: String,
)
