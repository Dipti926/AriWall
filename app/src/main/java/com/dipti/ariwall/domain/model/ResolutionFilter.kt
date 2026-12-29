package com.dipti.ariwall.domain.model

enum class ResolutionFilter(val label: String) {
    ALL("All"),
    UHD_4K("4K+"),
    QHD_2K("2K / QHD"),
    FULL_HD("Full HD"),
    PORTRAIT_ONLY("Portrait Only"),
}

fun computeResolutionLabel(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return ""
    val longSide = maxOf(width, height)
    val shortSide = minOf(width, height)
    return when {
        longSide >= 3840 || shortSide >= 2160 -> "4K"
        longSide >= 2560 || shortSide >= 1440 -> "2K / QHD"
        longSide >= 1920 || shortSide >= 1080 -> "FHD"
        longSide >= 1280 || shortSide >= 720 -> "HD"
        else -> ""
    }
}
