package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperSource

data class ProviderConfig(
    val enabledSourceIds: Set<String> = WallpaperSource.defaultEnabledIds(),
    val unsplashAccessKey: String = "",
    val pexelsApiKey: String = "",
    val wallhavenApiKey: String = "",
    val githubToken: String = "",
) {
    fun isSourceEnabled(source: WallpaperSource): Boolean = source.id in enabledSourceIds

    companion object {
        fun fromSettings(settings: UserSettings): ProviderConfig = ProviderConfig(
            enabledSourceIds = settings.enabledSourceIds,
            unsplashAccessKey = settings.unsplashAccessKey,
            pexelsApiKey = settings.pexelsApiKey,
            wallhavenApiKey = settings.wallhavenApiKey,
            githubToken = settings.githubToken,
        )
    }
}

interface WallpaperProvider {
    val source: WallpaperSource

    /**
     * Returns true when this provider is enabled and has any required API key configured.
     */
    fun isReady(config: ProviderConfig): Boolean

    /**
     * Fetches a 1-indexed page of wallpapers matching [filter].
     * Implementations must isolate errors by returning [Result.failure] instead of throwing.
     */
    suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>>
}
