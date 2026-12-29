package com.dipti.ariwall.domain.model

enum class WallpaperCategory(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    AMOLED_DARK(
        id = "amoled_dark",
        title = "AMOLED & Dark",
        subtitle = "True-black & low-luminance battery savers",
    ),
    UHD_4K(
        id = "uhd_4k",
        title = "4K & Ultra HD",
        subtitle = "Crisp 4K+ ultra-high-resolution picks",
    ),
    MINIMAL_ABSTRACT(
        id = "minimal_abstract",
        title = "Minimal & Abstract",
        subtitle = "Clean geometry, gradients & minimalist art",
    ),
    NATURE_LANDSCAPES(
        id = "nature_landscapes",
        title = "Nature & Landscapes",
        subtitle = "Mountains, skies, forests & scenic views",
    ),
    ARCHITECTURE_URBAN(
        id = "architecture_urban",
        title = "Architecture & Urban",
        subtitle = "Cities, skylines, streets & structures",
    ),
    SPACE_SCIFI(
        id = "space_scifi",
        title = "Space & Sci-Fi",
        subtitle = "Cosmos, planets, cyberpunk & futuristic scenes",
    ),
    PORTRAIT(
        id = "portrait",
        title = "Portrait",
        subtitle = "Tall vertical framing built for phones",
    ),
    WIDESCREEN(
        id = "widescreen",
        title = "Widescreen & Landscape",
        subtitle = "Wide horizons & tablet-ready aspect ratios",
    ),
    GENERAL(
        id = "general",
        title = "General Collection",
        subtitle = "Curated everyday wallpapers",
    );

    companion object {
        fun fromId(id: String): WallpaperCategory? {
            return entries.firstOrNull { it.id == id }
        }
    }
}

data class CategorySummary(
    val category: WallpaperCategory,
    val count: Int,
    val previewWallpaper: Wallpaper,
)
