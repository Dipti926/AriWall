package com.dipti.ariwall.domain.model

enum class AutoRotateSource(val id: String, val label: String) {
    FAVORITES("favorites", "Favorites"),
    ALL_ALBUMS("all_albums", "All Albums"),
    ALBUM("album", "Specific Album"),
    CATEGORY("category", "Specific Category");

    companion object {
        fun fromId(id: String?): AutoRotateSource {
            return entries.firstOrNull { it.id == id } ?: ALL_ALBUMS
        }
    }
}
