package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.domain.model.OrientationMode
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

/**
 * Spreads an unfiltered feed across orientations: three portrait pages, then one landscape page.
 * The two sequences never overlap, so nothing is skipped or repeated.
 */
object PortraitFirstSchedule {
    private const val CYCLE = 4

    fun resolve(page: Int): Pair<OrientationMode, Int> =
        if (page % CYCLE == 0) {
            OrientationMode.LANDSCAPE to page / CYCLE
        } else {
            OrientationMode.PORTRAIT to page - page / CYCLE
        }
}

interface WallpaperProvider {
    val source: WallpaperSource

    /** True when the remote API can be asked for portrait or landscape images specifically. */
    val supportsOrientationQuery: Boolean
        get() = false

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
