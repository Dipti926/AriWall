package com.dipti.ariwall.data.remote

import com.dipti.ariwall.data.local.UserPreferencesRepository
import com.dipti.ariwall.data.local.WallpaperDao
import com.dipti.ariwall.data.local.toDomain
import com.dipti.ariwall.data.local.toEntity
import com.dipti.ariwall.data.remote.providers.PortraitFirstSchedule
import com.dipti.ariwall.data.remote.providers.ProviderConfig
import com.dipti.ariwall.data.remote.providers.WallpaperProvider
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class UnifiedPageResult(
    val items: List<Wallpaper>,
    val sourceWarnings: List<String>,
)

class UnifiedWallpaperRepository(
    private val providers: List<WallpaperProvider>,
    private val wallpaperDao: WallpaperDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val okHttpClient: OkHttpClient,
) {
    private val providersBySource: Map<WallpaperSource, WallpaperProvider> =
        providers.associateBy { it.source }

    private val _sourceWarnings = MutableStateFlow<List<String>>(emptyList())
    val sourceWarnings: StateFlow<List<String>> = _sourceWarnings.asStateFlow()

    suspend fun getProviderConfig(): ProviderConfig {
        return ProviderConfig.fromSettings(preferencesRepository.getCurrentSettings())
    }

    suspend fun fetchUnifiedPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
    ): Result<UnifiedPageResult> = withContext(Dispatchers.IO) {
        val config = getProviderConfig()
        val selected = filter.selectedSource

        if (selected != null) {
            val provider = providersBySource[selected]
                ?: return@withContext Result.failure(IllegalStateException("Provider not found for ${selected.displayName}"))
            if (!config.isSourceEnabled(selected)) {
                return@withContext Result.success(
                    UnifiedPageResult(
                        items = emptyList(),
                        sourceWarnings = listOf("${selected.shortLabel} is disabled in Settings."),
                    )
                )
            }
            if (!provider.isReady(config)) {
                return@withContext Result.success(
                    UnifiedPageResult(
                        items = emptyList(),
                        sourceWarnings = listOf("Add your ${selected.shortLabel} API key in Settings → Sources."),
                    )
                )
            }

            return@withContext fetchPortraitFirst(provider, page, pageSize, filter, config)
                .map { items ->
                    val stored = persistRemoteItems(items)
                    _sourceWarnings.value = emptyList()
                    UnifiedPageResult(items = rankForPhone(stored, filter), sourceWarnings = emptyList())
                }
                .onFailure { err ->
                    _sourceWarnings.value = listOf("${selected.shortLabel}: ${err.message ?: "failed to load"}")
                }
        }

        // All Sources mode: run all enabled & ready providers concurrently
        val readyProviders = providers.filter { it.isReady(config) }
        val skippedKeyProviders = providers.filter {
            config.isSourceEnabled(it.source) && it.source.requiresApiKey && !it.isReady(config)
        }

        if (readyProviders.isEmpty()) {
            val msg = "No wallpaper sources are enabled or ready. Check Settings → Sources."
            _sourceWarnings.value = listOf(msg)
            return@withContext Result.success(UnifiedPageResult(emptyList(), listOf(msg)))
        }

        val perProviderPageSize = (pageSize / readyProviders.size).coerceIn(6, 15)
        val pairs: List<Pair<WallpaperSource, Result<List<Wallpaper>>>> = coroutineScope {
            readyProviders.map { provider ->
                async {
                    val result = runCatching {
                        fetchPortraitFirst(provider, page, perProviderPageSize, filter, config).getOrThrow()
                    }
                    provider.source to result
                }
            }.awaitAll()
        }

        val successfulBuckets = mutableListOf<List<Wallpaper>>()
        val warnings = mutableListOf<String>()

        pairs.forEach { (source, result) ->
            result
                .onSuccess { list -> if (list.isNotEmpty()) successfulBuckets.add(list) }
                .onFailure { err ->
                    warnings.add("${source.shortLabel}: ${err.message ?: "unavailable"}")
                }
        }

        if (page == 1 && skippedKeyProviders.isNotEmpty()) {
            val names = skippedKeyProviders.joinToString(", ") { it.source.shortLabel }
            warnings.add("API key needed for $names (Settings → Sources)")
        }

        val interleaved = rankForPhone(
            persistRemoteItems(roundRobinInterleave(successfulBuckets).distinctBy { it.id }),
            filter,
        )
        _sourceWarnings.value = warnings

        if (interleaved.isEmpty() && successfulBuckets.isEmpty() && warnings.isNotEmpty()) {
            Result.failure(Exception(warnings.first()))
        } else {
            Result.success(UnifiedPageResult(items = interleaved, sourceWarnings = warnings))
        }
    }

    /**
     * Fires a silent background GET to Unsplash's `download_location` endpoint on download/apply
     * to satisfy Unsplash API attribution guidelines.
     */
    suspend fun triggerDownloadIfNeeded(wallpaper: Wallpaper) = withContext(Dispatchers.IO) {
        val triggerUrl = wallpaper.downloadTriggerUrl ?: return@withContext
        val config = getProviderConfig()
        val reqBuilder = Request.Builder()
            .url(triggerUrl)
            .get()
            .header("User-Agent", "AriWall-Android")
        if (wallpaper.source == WallpaperSource.UNSPLASH && config.unsplashAccessKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Client-ID ${config.unsplashAccessKey.trim()}")
        }
        runCatching {
            okHttpClient.newCall(reqBuilder.build()).execute().close()
        }
    }

    /**
     * Without an orientation filter the feed still leads with portrait images: sources that can be
     * asked for them are, and landscape pages are mixed in less often.
     */
    private suspend fun fetchPortraitFirst(
        provider: WallpaperProvider,
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> {
        if (filter.orientation != OrientationMode.ALL || !provider.supportsOrientationQuery) {
            return provider.fetchPage(page, pageSize, filter, config)
        }
        val (orientation, orientationPage) = PortraitFirstSchedule.resolve(page)
        val result = provider.fetchPage(orientationPage, pageSize, filter.copy(orientation = orientation), config)
        val portraitExhausted = orientation == OrientationMode.PORTRAIT && result.getOrNull()?.isEmpty() == true
        return if (portraitExhausted) {
            provider.fetchPage(orientationPage, pageSize, filter.copy(orientation = OrientationMode.LANDSCAPE), config)
        } else {
            result
        }
    }

    private fun rankForPhone(items: List<Wallpaper>, filter: SourceQueryFilter): List<Wallpaper> =
        if (filter.orientation == OrientationMode.ALL) {
            PhoneFit.rank(items, liftDark = !filter.sortRecentFirst)
        } else {
            items
        }

    /** Stores remote items and returns them enriched with anything already measured on-device. */
    private suspend fun persistRemoteItems(items: List<Wallpaper>): List<Wallpaper> {
        val remoteOnly = items.filter { it.source != WallpaperSource.GOOGLE_PHOTOS }
        if (remoteOnly.isEmpty()) return items
        val storedById = wallpaperDao.upsertRemotePreservingFavorites(remoteOnly.map { it.toEntity() })
            .associateBy { it.id }
        return items.map { storedById[it.id]?.toDomain() ?: it }
    }

    companion object {
        fun <T> roundRobinInterleave(buckets: List<List<T>>): List<T> {
            if (buckets.isEmpty()) return emptyList()
            val maxSize = buckets.maxOf { it.size }
            val result = ArrayList<T>(buckets.sumOf { it.size })
            for (index in 0 until maxSize) {
                for (bucket in buckets) {
                    if (index < bucket.size) {
                        result.add(bucket[index])
                    }
                }
            }
            return result
        }
    }
}
