package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.model.computeResolutionLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

/**
 * Fetches curated 4K/5K/8K mobile & desktop wallpapers from backiee's public HTML listings
 * using OkHttp + resilient regex parsing. Errors are strictly isolated via [Result].
 */
class BackieeProvider(
    private val okHttpClient: OkHttpClient,
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.BACKIEE

    override fun isReady(config: ProviderConfig): Boolean = config.isSourceEnabled(source)

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = withContext(Dispatchers.IO) {
        runCatching {
            val queryText = listOfNotNull(
                filter.searchQuery.trim().takeIf { it.isNotEmpty() },
                filter.categoryTag?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" ")

            val baseUrl = when {
                queryText.isNotBlank() ->
                    "https://backiee.com/search".toHttpUrl().newBuilder()
                        .addQueryParameter("q", queryText)
                        .addQueryParameter("page", page.coerceAtLeast(1).toString())
                        .build()
                filter.fourKOnly ->
                    "https://backiee.com/4k-wallpapers".toHttpUrl().newBuilder()
                        .addQueryParameter("page", page.coerceAtLeast(1).toString())
                        .build()
                else ->
                    "https://backiee.com/latest".toHttpUrl().newBuilder()
                        .addQueryParameter("page", page.coerceAtLeast(1).toString())
                        .build()
            }

            val request = Request.Builder()
                .url(baseUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                )
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("backiee returned HTTP ${response.code}")
                }
                val html = response.body?.string() ?: throw IOException("Empty backiee response")
                parseHtml(html, page, pageSize, filter.orientation)
            }
        }
    }

    companion object {
        // Matches backiee CDN wallpaper image URLs like https://backiee.com/static/wpdb/wallpapers/1000x563/123456.jpg
        private val IMAGE_URL_REGEX = Regex(
            """https://backiee\.com/static/wpdb/wallpapers/(?:(\d+)x(\d+)/)?([A-Za-z0-9_-]+)\.(jpg|jpeg|png|webp)""",
            RegexOption.IGNORE_CASE,
        )

        private val ANCHOR_TITLE_REGEX = Regex(
            """<a[^>]+href=["']/wallpaper/([a-z0-9-]+)/(\d+)["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )

        fun parseHtml(
            html: String,
            page: Int,
            pageSize: Int,
            orientation: OrientationMode = OrientationMode.ALL,
        ): List<Wallpaper> {
            val titlesById = mutableMapOf<String, String>()
            ANCHOR_TITLE_REGEX.findAll(html).forEach { match ->
                val slug = match.groupValues[1]
                val id = match.groupValues[2]
                if (slug.isNotBlank() && id.isNotBlank()) {
                    titlesById[id] = slug.replace('-', ' ')
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                }
            }

            val seenIds = LinkedHashSet<String>()
            val now = System.currentTimeMillis()
            val results = mutableListOf<Wallpaper>()

            IMAGE_URL_REGEX.findAll(html).forEach { match ->
                val matchedUrl = match.value
                val rawW = match.groupValues[1].toIntOrNull() ?: 0
                val rawH = match.groupValues[2].toIntOrNull() ?: 0
                val id = match.groupValues[3]
                val ext = match.groupValues[4].lowercase(Locale.ROOT)

                if (id.isBlank() || !seenIds.add(id)) return@forEach

                // Upgrade thumbnail path to high-resolution backiee original path when possible
                val fullUrl = "https://backiee.com/static/wpdb/wallpapers/3840x2160/$id.$ext"
                val thumbUrl = matchedUrl

                // Skip strict orientation mismatches only when dimensions are present
                val isPortrait = rawH > rawW
                val isLandscape = rawW > rawH
                if (orientation == OrientationMode.PORTRAIT && rawW > 0 && rawH > 0 && isLandscape) {
                    return@forEach
                }
                if (orientation == OrientationMode.LANDSCAPE && rawW > 0 && rawH > 0 && isPortrait) {
                    return@forEach
                }

                val width = if (rawW > 0) rawW * 3 else 3840
                val height = if (rawH > 0) rawH * 3 else 2160
                val resLabel = computeResolutionLabel(width, height).ifBlank { "4K" }
                val title = titlesById[id] ?: "backiee $id"
                val tags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = title,
                        albumName = "backiee",
                        width = width,
                        height = height,
                        resolutionLabel = resLabel,
                        darknessScore = -1f,
                    )
                )

                results.add(
                    Wallpaper(
                        id = WallpaperSource.BACKIEE.prefixedId(id),
                        baseUrl = fullUrl,
                        thumbnailUrl = thumbUrl,
                        originalUrl = fullUrl,
                        width = width,
                        height = height,
                        createdAtMs = now - (page * 10_000L) - results.size,
                        addedAtMs = now,
                        sortOrder = ((page - 1) * pageSize) + results.size,
                        isFavorite = false,
                        albumId = WallpaperSource.BACKIEE.id,
                        albumName = WallpaperSource.BACKIEE.displayName,
                        title = title,
                        resolutionLabel = resLabel,
                        categoryTags = tags,
                        source = WallpaperSource.BACKIEE,
                    )
                )
            }

            return results.take(pageSize)
        }
    }
}
