package com.dipti.ariwall.domain.model

enum class WallpaperSource(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val requiresApiKey: Boolean,
    val isGitHubRepo: Boolean = false,
) {
    GOOGLE_PHOTOS(
        id = "google_photos",
        displayName = "Google Photos",
        shortLabel = "Google Photos",
        requiresApiKey = false,
    ),
    WALLHAVEN(
        id = "wallhaven",
        displayName = "Wallhaven",
        shortLabel = "Wallhaven",
        requiresApiKey = false,
    ),
    UNSPLASH(
        id = "unsplash",
        displayName = "Unsplash",
        shortLabel = "Unsplash",
        requiresApiKey = true,
    ),
    PEXELS(
        id = "pexels",
        displayName = "Pexels",
        shortLabel = "Pexels",
        requiresApiKey = true,
    ),
    BACKIEE(
        id = "backiee",
        displayName = "backiee",
        shortLabel = "backiee",
        requiresApiKey = false,
    ),
    GITHUB_DHARMX(
        id = "gh_dharmx",
        displayName = "dharmx/walls",
        shortLabel = "dharmx/walls",
        requiresApiKey = false,
        isGitHubRepo = true,
    ),
    GITHUB_MAKCCR(
        id = "gh_makccr",
        displayName = "makccr/wallpapers",
        shortLabel = "makccr/wallpapers",
        requiresApiKey = false,
        isGitHubRepo = true,
    ),
    GITHUB_MILES(
        id = "gh_miles",
        displayName = "MilesCorporate/The-Wallpaper-Collection",
        shortLabel = "MilesCorporate",
        requiresApiKey = false,
        isGitHubRepo = true,
    );

    fun prefixedId(rawId: String): String = "$id:$rawId"

    companion object {
        fun fromId(id: String?): WallpaperSource {
            return entries.firstOrNull { it.id == id } ?: GOOGLE_PHOTOS
        }

        fun defaultEnabledIds(): Set<String> = entries.map { it.id }.toSet()
    }
}
