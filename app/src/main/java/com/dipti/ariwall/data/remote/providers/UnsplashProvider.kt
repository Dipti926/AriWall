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
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class UnsplashProvider(
    private val okHttpClient: OkHttpClient,
) : WallpaperProvider {

    override val source: WallpaperSource = WallpaperSource.UNSPLASH

    override val supportsOrientationQuery: Boolean = true

    override fun isReady(config: ProviderConfig): Boolean =
        config.isSourceEnabled(source) && config.unsplashAccessKey.isNotBlank()

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = config.unsplashAccessKey.trim()
            if (apiKey.isBlank()) {
                throw IOException("Unsplash Access Key not configured")
            }

            val queryText = listOfNotNull(
                filter.searchQuery.trim().takeIf { it.isNotEmpty() },
                filter.categoryTag?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" ").ifBlank {
                // Only the search endpoint understands orientation.
                if (filter.orientation == OrientationMode.ALL) "" else "wallpaper"
            }

            val isSearch = queryText.isNotBlank()
            val endpoint = if (isSearch) "https://api.unsplash.com/search/photos" else "https://api.unsplash.com/photos"
            val urlBuilder = endpoint.toHttpUrl().newBuilder()
                .addQueryParameter("page", page.coerceAtLeast(1).toString())
                .addQueryParameter("per_page", pageSize.coerceIn(1, 30).toString())

            if (isSearch) {
                urlBuilder.addQueryParameter("query", queryText)
                when (filter.orientation) {
                    OrientationMode.PORTRAIT -> urlBuilder.addQueryParameter("orientation", "portrait")
                    OrientationMode.LANDSCAPE -> urlBuilder.addQueryParameter("orientation", "landscape")
                    OrientationMode.ALL -> Unit
                }
            } else {
                urlBuilder.addQueryParameter("order_by", "popular")
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Client-ID $apiKey")
                .header("Accept", "application/json")
                .header("User-Agent", "AriWall-Android")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Unsplash returned HTTP ${response.code}")
                }
                val body = response.body?.string() ?: throw IOException("Empty Unsplash response")
                parseResponse(body, isSearch, page, pageSize)
            }
        }
    }

    companion object {
        fun parseResponse(json: String, isSearch: Boolean, page: Int, pageSize: Int): List<Wallpaper> {
            val array = if (isSearch) {
                JSONObject(json).optJSONArray("results") ?: return emptyList()
            } else {
                JSONArray(json)
            }
            val now = System.currentTimeMillis()
            val items = mutableListOf<Wallpaper>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").trim()
                val urls = obj.optJSONObject("urls") ?: continue
                val thumbUrl = urls.optString("regular").trim()
                val fullUrl = urls.optString("full").ifBlank { urls.optString("raw") }.trim()
                if (rawId.isBlank() || fullUrl.isBlank()) continue

                val width = obj.optInt("width", 0)
                val height = obj.optInt("height", 0)
                val resLabel = computeResolutionLabel(width, height)
                val user = obj.optJSONObject("user")
                val authorName = user?.optString("name")?.takeIf { it.isNotBlank() }
                val authorUrl = user?.optJSONObject("links")?.optString("html")?.takeIf { it.isNotBlank() }
                val downloadLocation = obj.optJSONObject("links")?.optString("download_location")?.takeIf { it.isNotBlank() }
                val colorHex = obj.optString("color").takeIf { it.isNotBlank() }
                val title = obj.optString("alt_description").ifBlank { obj.optString("description") }
                    .ifBlank { "Unsplash Photo" }
                    .replaceFirstChar { it.uppercase() }

                val tags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = title,
                        albumName = "Unsplash",
                        width = width,
                        height = height,
                        resolutionLabel = resLabel,
                        darknessScore = -1f,
                    )
                )

                items.add(
                    Wallpaper(
                        id = WallpaperSource.UNSPLASH.prefixedId(rawId),
                        baseUrl = fullUrl,
                        thumbnailUrl = thumbUrl.ifBlank { fullUrl },
                        originalUrl = fullUrl,
                        width = width,
                        height = height,
                        createdAtMs = now - (page * 10_000L) - i,
                        addedAtMs = now,
                        sortOrder = ((page - 1) * pageSize) + i,
                        isFavorite = false,
                        albumId = WallpaperSource.UNSPLASH.id,
                        albumName = WallpaperSource.UNSPLASH.displayName,
                        title = title,
                        resolutionLabel = resLabel,
                        categoryTags = tags,
                        source = WallpaperSource.UNSPLASH,
                        authorName = authorName,
                        authorUrl = authorUrl,
                        downloadTriggerUrl = downloadLocation,
                        dominantColorHex = colorHex,
                    )
                )
            }
            return items
        }
    }
}
