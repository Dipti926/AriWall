package com.dipti.ariwall.domain.model

/**
 * Orders wallpapers by how well they suit a tall AMOLED phone screen. This is a preference, not a
 * filter: landscape images stay reachable, they just come after everything that fits better.
 */
object PhoneFit {
    const val TIER_TALL = 0
    const val TIER_PORTRAIT = 1
    const val TIER_UNKNOWN = 2
    const val TIER_SQUARE = 3
    const val TIER_LANDSCAPE = 4

    /** How many places a dark wallpaper moves ahead of its neighbours in the same tier. */
    private const val DARK_LIFT = 12

    fun tier(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return TIER_UNKNOWN
        val ratio = height.toFloat() / width.toFloat()
        return when {
            ratio >= 1.6f -> TIER_TALL
            ratio >= 1.15f -> TIER_PORTRAIT
            ratio >= 0.87f -> TIER_SQUARE
            else -> TIER_LANDSCAPE
        }
    }

    fun tier(wallpaper: Wallpaper): Int = tier(wallpaper.width, wallpaper.height)

    /**
     * Stable portrait-first ordering. With [liftDark], dark images move slightly forward inside
     * their tier; leave it off when the incoming order is one the user asked for.
     */
    fun rank(wallpapers: List<Wallpaper>, liftDark: Boolean = true): List<Wallpaper> {
        if (wallpapers.size < 2) return wallpapers
        return wallpapers
            .mapIndexed { index, wallpaper ->
                val lift = if (liftDark && isDark(wallpaper)) DARK_LIFT else 0
                Ranked(wallpaper, tier(wallpaper), index - lift)
            }
            .sortedWith(compareBy<Ranked> { it.tier }.thenBy { it.position })
            .map { it.wallpaper }
    }

    /** Alternates between albums so one large album does not bury the others. */
    fun interleaveAlbums(wallpapers: List<Wallpaper>): List<Wallpaper> {
        val albums = wallpapers.groupBy { it.albumId }.values.toList()
        if (albums.size < 2) return wallpapers
        val result = ArrayList<Wallpaper>(wallpapers.size)
        for (index in 0 until albums.maxOf { it.size }) {
            for (album in albums) {
                album.getOrNull(index)?.let(result::add)
            }
        }
        return result
    }

    private fun isDark(wallpaper: Wallpaper): Boolean =
        wallpaper.darknessScore >= WallpaperCategorizer.AMOLED_DARKNESS_THRESHOLD ||
            WallpaperCategory.AMOLED_DARK.id in wallpaper.categoryTags

    private class Ranked(val wallpaper: Wallpaper, val tier: Int, val position: Int)
}
