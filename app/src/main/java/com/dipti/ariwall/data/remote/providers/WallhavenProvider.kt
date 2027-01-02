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
import org.json.JSONObject
import java.io.IOException

class WallhavenProvider(
    private val okHttpClient: OkHttpClient,
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.WALLHAVEN

    override val supportsOrientationQuery: Boolean = true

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

            val urlBuilder = "https://wallhaven.cc/api/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("categories", "100") // General
                .addQueryParameter("purity", "100")     // SFW
                .addQueryParameter("sorting", if (queryText.isBlank()) "toplist" else "relevance")
                .addQueryParameter("page", page.coerceAtLeast(1).toString())

            if (queryText.isNotBlank()) {
                urlBuilder.addQueryParameter("q", queryText)
            } else {
                // The default one-month toplist only holds a few dozen portrait wallpapers.
                urlBuilder.addQueryParameter("topRange", "1y")
            }
            if (filter.fourKOnly) {
                urlBuilder.addQueryParameter("atleast", "3840x2160")
            }
            when (filter.orientation) {
                OrientationMode.PORTRAIT -> urlBuilder.addQueryParameter("ratios", "portrait")
                OrientationMode.LANDSCAPE -> urlBuilder.addQueryParameter("ratios", "landscape")
                OrientationMode.ALL -> Unit
            }

            val reqBuilder = Request.Builder()
                .url(urlBuilder.build())
                .header("Accept", "application/json")
                .header("User-Agent", "AriWall-Android")

            if (config.wallhavenApiKey.isNotBlank()) {
                reqBuilder.header("X-API-Key", config.wallhavenApiKey.trim())
            }

            okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Wallhaven returned HTTP ${response.code}")
                }
                val body = response.body?.string() ?: throw IOException("Empty Wallhaven response")
                parseResponse(body, page, pageSize)
            }
        }
    }

    companion object {
        fun parseResponse(json: String, page: Int, pageSize: Int): List<Wallpaper> {
            val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
            val now = System.currentTimeMillis()
            val items = mutableListOf<Wallpaper>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").trim()
                val fullUrl = obj.optString("path").trim()
                val thumbs = obj.optJSONObject("thumbs")
                val thumbUrl = thumbs?.optString("large")?.ifBlank { thumbs.optString("small") }.orEmpty().ifBlank { fullUrl }
                if (rawId.isBlank() || fullUrl.isBlank()) continue

                val width = obj.optInt("dimension_x", 0)
                val height = obj.optInt("dimension_y", 0)
                val resLabel = computeResolutionLabel(width, height)
                val colors = obj.optJSONArray("colors")
                val dominantHex = if (colors != null && colors.length() > 0) colors.optString(0).takeIf { it.isNotBlank() } else null
                val categoryName = obj.optString("category", "general").replaceFirstChar { it.uppercase() }
                val title = "Wallhaven $rawId ($categoryName)"
                val tags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = title,
                        albumName = "Wallhaven",
                        width = width,
                        height = height,
                        resolutionLabel = resLabel,
                        darknessScore = -1f,
                    )
                )

                items.add(
                    Wallpaper(
                        id = WallpaperSource.WALLHAVEN.prefixedId(rawId),
                        baseUrl = fullUrl,
                        thumbnailUrl = thumbUrl,
                        originalUrl = fullUrl,
                        width = width,
                        height = height,
                        createdAtMs = now - (page * 10_000L) - i,
                        addedAtMs = now,
                        sortOrder = ((page - 1) * pageSize) + i,
                        isFavorite = false,
                        albumId = WallpaperSource.WALLHAVEN.id,
                        albumName = WallpaperSource.WALLHAVEN.displayName,
                        title = title,
                        resolutionLabel = resLabel,
                        categoryTags = tags,
                        source = WallpaperSource.WALLHAVEN,
                        dominantColorHex = dominantHex,
                        folderCategory = categoryName,
                    )
                )
            }
            return items
        }
    }
}
