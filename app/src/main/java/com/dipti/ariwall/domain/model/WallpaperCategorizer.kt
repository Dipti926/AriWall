package com.dipti.ariwall.domain.model

object WallpaperCategorizer {

    const val AMOLED_DARKNESS_THRESHOLD = 0.62f

    private val DARK_KEYWORDS = listOf(
        "amoled", "oled", "dark", "black", "night", "midnight",
        "shadow", "obsidian", "noir", "pitch",
    )

    private val MINIMAL_ABSTRACT_KEYWORDS = listOf(
        "minimal", "abstract", "gradient", "geometric", "wave", "pastel",
        "fluid", "vector", "shape", "clean", "monochrome", "mesh",
        "ribbon", "liquid", "pattern", "aesthetic",
    )

    private val NATURE_KEYWORDS = listOf(
        "nature", "mountain", "forest", "ocean", "sea", "lake", "sunset",
        "sunrise", "sky", "cloud", "beach", "river", "flower", "leaf",
        "tree", "valley", "alpine", "desert", "snow", "winter", "autumn",
        "waterfall", "landscape",
    )

    private val ARCHITECTURE_KEYWORDS = listOf(
        "city", "urban", "street", "building", "architecture", "bridge",
        "tokyo", "neon", "tower", "skyline", "alley", "metro",
        "interior", "brutalist", "temple",
    )

    private val SPACE_SCIFI_KEYWORDS = listOf(
        "space", "galaxy", "nebula", "planet", "moon", "star", "cosmos",
        "astronaut", "cyberpunk", "scifi", "sci-fi", "futuristic",
        "mars", "eclipse", "aurora", "orbit",
    )

    fun classify(
        title: String,
        albumName: String,
        width: Int,
        height: Int,
        resolutionLabel: String,
        darknessScore: Float,
    ): List<WallpaperCategory> {
        val text = "$title $albumName".lowercase()
        val categories = LinkedHashSet<WallpaperCategory>()

        val isDark = darknessScore >= AMOLED_DARKNESS_THRESHOLD || containsAny(text, DARK_KEYWORDS)
        if (isDark) categories.add(WallpaperCategory.AMOLED_DARK)

        val is4k = resolutionLabel == "4K" ||
            (width > 0 && height > 0 && (maxOf(width, height) >= 3840 || minOf(width, height) >= 2160))
        if (is4k) categories.add(WallpaperCategory.UHD_4K)

        if (containsAny(text, MINIMAL_ABSTRACT_KEYWORDS)) {
            categories.add(WallpaperCategory.MINIMAL_ABSTRACT)
        }
        if (containsAny(text, NATURE_KEYWORDS)) {
            categories.add(WallpaperCategory.NATURE_LANDSCAPES)
        }
        if (containsAny(text, ARCHITECTURE_KEYWORDS)) {
            categories.add(WallpaperCategory.ARCHITECTURE_URBAN)
        }
        if (containsAny(text, SPACE_SCIFI_KEYWORDS)) {
            categories.add(WallpaperCategory.SPACE_SCIFI)
        }

        val hasPrimaryCategory = categories.isNotEmpty()

        if (height > width) {
            categories.add(WallpaperCategory.PORTRAIT)
        } else if (width > height) {
            categories.add(WallpaperCategory.WIDESCREEN)
        }

        if (!hasPrimaryCategory || categories.isEmpty()) {
            categories.add(WallpaperCategory.GENERAL)
        }

        return categories.toList()
    }

    fun encodeTags(categories: List<WallpaperCategory>): String {
        return categories.distinct().joinToString(",") { it.id }
    }

    fun decodeTags(raw: String): Set<WallpaperCategory> {
        if (raw.isBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { WallpaperCategory.fromId(it.trim()) }
            .toSet()
    }

    private fun containsAny(haystack: String, keywords: List<String>): Boolean {
        return keywords.any { keyword -> haystack.contains(keyword) }
    }
}
