package com.dipti.ariwall.domain.model

data class Wallpaper(
    val id: String,
    val baseUrl: String,
    val thumbnailUrl: String,
    val originalUrl: String,
    val width: Int,
    val height: Int,
    val createdAtMs: Long,
    val addedAtMs: Long,
    val sortOrder: Int,
    val isFavorite: Boolean,
) {
    val isPortrait: Boolean
        get() = height > width

    val aspectRatio: Float
        get() = if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.48f, 1.35f)
        } else {
            0.62f
        }

    val latestTimestampMs: Long
        get() = maxOf(addedAtMs, createdAtMs)
}
