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

class PexelsProvider(
    private val okHttpClient: OkHttpClient,
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.PEXELS

    override val supportsOrientationQuery: Boolean = true

    override fun isReady(config: ProviderConfig): Boolean =
        config.isSourceEnabled(source) && config.pexelsApiKey.isNotBlank()

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = config.pexelsApiKey.trim()
            if (apiKey.isBlank()) {
                throw IOException("Pexels API Key not configured")
            }

            val queryText = listOfNotNull(
                filter.searchQuery.trim().takeIf { it.isNotEmpty() },
                filter.categoryTag?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" ").ifBlank {
                // Only the search endpoint understands orientation.
                if (filter.orientation == OrientationMode.ALL) "" else "wallpaper"
            }

            val isSearch = queryText.isNotBlank()
            val endpoint = if (isSearch) "https://api.pexels.com/v1/search" else "https://api.pexels.com/v1/curated"
            val urlBuilder = endpoint.toHttpUrl().newBuilder()
                .addQueryParameter("page", page.coerceAtLeast(1).toString())
                .addQueryParameter("per_page", pageSize.coerceIn(1, 40).toString())

            if (isSearch) {
                urlBuilder.addQueryParameter("query", queryText)
                when (filter.orientation) {
                    OrientationMode.PORTRAIT -> urlBuilder.addQueryParameter("orientation", "portrait")
                    OrientationMode.LANDSCAPE -> urlBuilder.addQueryParameter("orientation", "landscape")
                    OrientationMode.ALL -> Unit
                }
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", apiKey)
                .header("Accept", "application/json")
                .header("User-Agent", "AriWall-Android")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Pexels returned HTTP ${response.code}")
                }
                val body = response.body?.string() ?: throw IOException("Empty Pexels response")
                parseResponse(body, page, pageSize)
            }
        }
    }

    companion object {
        fun parseResponse(json: String, page: Int, pageSize: Int): List<Wallpaper> {
            val photos = JSONObject(json).optJSONArray("photos") ?: return emptyList()
            val now = System.currentTimeMillis()
            val items = mutableListOf<Wallpaper>()
            for (i in 0 until photos.length()) {
                val obj = photos.optJSONObject(i) ?: continue
                val rawId = obj.optLong("id", 0L)
                val src = obj.optJSONObject("src") ?: continue
                val thumbUrl = src.optString("large").ifBlank { src.optString("large2x") }.trim()
                val fullUrl = src.optString("original").trim()
                if (rawId <= 0L || fullUrl.isBlank()) continue

                val width = obj.optInt("width", 0)
                val height = obj.optInt("height", 0)
                val resLabel = computeResolutionLabel(width, height)
                val authorName = obj.optString("photographer").takeIf { it.isNotBlank() }
                val authorUrl = obj.optString("photographer_url").takeIf { it.isNotBlank() }
                val colorHex = obj.optString("avg_color").takeIf { it.isNotBlank() }
                val title = obj.optString("alt").ifBlank { "Pexels Photo" }
                val tags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = title,
                        albumName = "Pexels",
                        width = width,
                        height = height,
                        resolutionLabel = resLabel,
                        darknessScore = -1f,
                    )
                )

                items.add(
                    Wallpaper(
                        id = WallpaperSource.PEXELS.prefixedId(rawId.toString()),
                        baseUrl = fullUrl,
                        thumbnailUrl = thumbUrl.ifBlank { fullUrl },
                        originalUrl = fullUrl,
                        width = width,
                        height = height,
                        createdAtMs = now - (page * 10_000L) - i,
                        addedAtMs = now,
                        sortOrder = ((page - 1) * pageSize) + i,
                        isFavorite = false,
                        albumId = WallpaperSource.PEXELS.id,
                        albumName = WallpaperSource.PEXELS.displayName,
                        title = title,
                        resolutionLabel = resLabel,
                        categoryTags = tags,
                        source = WallpaperSource.PEXELS,
                        authorName = authorName,
                        authorUrl = authorUrl,
                        dominantColorHex = colorHex,
                    )
                )
            }
            return items
        }
    }
}
