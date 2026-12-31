package com.dipti.ariwall.domain.model

enum class OrientationMode(val label: String) {
    ALL("All"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

data class SourceQueryFilter(
    val selectedSource: WallpaperSource? = null, // null = All enabled & ready sources
    val searchQuery: String = "",
    val fourKOnly: Boolean = false,
    val orientation: OrientationMode = OrientationMode.ALL,
    val categoryTag: String? = null,
    val forceRefresh: Boolean = false,
)
