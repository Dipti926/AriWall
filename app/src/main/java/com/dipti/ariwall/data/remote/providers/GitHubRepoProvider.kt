package com.dipti.ariwall.data.remote.providers

import com.dipti.ariwall.data.local.GitHubTreeCacheDao
import com.dipti.ariwall.data.local.GitHubTreeCacheEntity
import com.dipti.ariwall.domain.model.OrientationMode
import com.dipti.ariwall.domain.model.SourceQueryFilter
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategorizer
import com.dipti.ariwall.domain.model.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class GitHubTreeImageEntry(
    val id: String,
    val path: String,
    val folderCategory: String,
    val title: String,
    val rawUrl: String,
)

/**
 * Reusable provider for GitHub wallpaper repositories.
 * Queries the Git Trees API once per repo, caches the parsed file tree in Room for 24 hours,
 * derives categories from parent folder names, and paginates locally at [pageSize] items/page.
 */
class GitHubRepoProvider(
    override val source: WallpaperSource,
    private val owner: String,
    private val repo: String,
    private val okHttpClient: OkHttpClient,
    private val treeCacheDao: GitHubTreeCacheDao,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : WallpaperProvider {

    private val repoId = "$owner/$repo"
    private val fetchMutex = Mutex()

    override fun isReady(config: ProviderConfig): Boolean = config.isSourceEnabled(source)

    override suspend fun fetchPage(
        page: Int,
        pageSize: Int,
        filter: SourceQueryFilter,
        config: ProviderConfig,
    ): Result<List<Wallpaper>> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = getOrRefreshTree(
                githubToken = config.githubToken,
                forceRefresh = filter.forceRefresh && page == 1,
            )

            val query = filter.searchQuery.trim().lowercase(Locale.ROOT)
            val categoryFilter = filter.categoryTag?.trim()?.lowercase(Locale.ROOT)

            val filtered = entries.filter { entry ->
                val matchesQuery = query.isBlank() ||
                    entry.title.lowercase(Locale.ROOT).contains(query) ||
                    entry.folderCategory.lowercase(Locale.ROOT).contains(query) ||
                    entry.path.lowercase(Locale.ROOT).contains(query) ||
                    repo.lowercase(Locale.ROOT).contains(query)

                val matchesCategory = categoryFilter.isNullOrBlank() ||
                    entry.folderCategory.lowercase(Locale.ROOT).contains(categoryFilter) ||
                    entry.path.lowercase(Locale.ROOT).contains(categoryFilter)

                // GitHub tree API doesn't expose pixel dimensions, so keep 4K/orientation non-destructive
                val matchesOrientation = when (filter.orientation) {
                    OrientationMode.ALL -> true
                    OrientationMode.PORTRAIT -> !entry.path.lowercase(Locale.ROOT).contains("desktop")
                    OrientationMode.LANDSCAPE -> !entry.path.lowercase(Locale.ROOT).contains("mobile") &&
                        !entry.path.lowercase(Locale.ROOT).contains("phone")
                }

                matchesQuery && matchesCategory && matchesOrientation
            }.let { matches ->
                if (filter.orientation == OrientationMode.LANDSCAPE) matches else matches.sortedBy(::phoneHintRank)
            }

            val fromIndex = ((page - 1) * pageSize).coerceAtLeast(0)
            if (fromIndex >= filtered.size) return@runCatching emptyList()
            val toIndex = (fromIndex + pageSize).coerceAtMost(filtered.size)
            val now = clockMs()

            filtered.subList(fromIndex, toIndex).mapIndexed { offset, entry ->
                val globalIndex = fromIndex + offset
                val tags = WallpaperCategorizer.encodeTags(
                    WallpaperCategorizer.classify(
                        title = "${entry.title} ${entry.folderCategory}",
                        albumName = source.shortLabel,
                        width = 0,
                        height = 0,
                        resolutionLabel = "",
                        darknessScore = -1f,
                    )
                )
                Wallpaper(
                    id = source.prefixedId(entry.id),
                    baseUrl = entry.rawUrl,
                    thumbnailUrl = entry.rawUrl,
                    originalUrl = entry.rawUrl,
                    width = 0,
                    height = 0,
                    createdAtMs = now - globalIndex,
                    addedAtMs = now,
                    sortOrder = globalIndex,
                    isFavorite = false,
                    albumId = source.id,
                    albumName = source.shortLabel,
                    title = entry.title,
                    resolutionLabel = "",
                    categoryTags = tags,
                    source = source,
                    folderCategory = entry.folderCategory,
                )
            }
        }
    }

    private suspend fun getOrRefreshTree(
        githubToken: String,
        forceRefresh: Boolean,
    ): List<GitHubTreeImageEntry> = fetchMutex.withLock {
        val cached = treeCacheDao.getByRepoId(repoId)
        val now = clockMs()
        val isFresh = cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS && cached.itemCount > 0

        if (!forceRefresh && isFresh) {
            return@withLock decodeEntriesJson(cached.entriesJson)
        }

        val fetchedResult = runCatching {
            val branch = resolveDefaultBranch(githubToken)
            val treeJson = fetchGitTreeJson(branch, githubToken)
            val entries = parseTreeJson(owner, repo, branch, treeJson)
            if (entries.isEmpty()) {
                throw IOException("No wallpaper images found in $repoId")
            }
            val encoded = encodeEntriesJson(entries)
            treeCacheDao.upsert(
                GitHubTreeCacheEntity(
                    repoId = repoId,
                    defaultBranch = branch,
                    entriesJson = encoded,
                    fetchedAtMs = now,
                    itemCount = entries.size,
                )
            )
            entries
        }

        fetchedResult.getOrElse { error ->
            // Fall back to stale cached tree on transient network/rate-limit errors
            if (cached != null && cached.entriesJson.isNotBlank()) {
                decodeEntriesJson(cached.entriesJson)
            } else {
                throw error
            }
        }
    }

    private fun resolveDefaultBranch(githubToken: String): String {
        val request = buildGitHubRequest("https://api.github.com/repos/$owner/$repo", githubToken)
        return runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                JSONObject(body).optString("default_branch").takeIf { it.isNotBlank() }
            }
        }.getOrNull() ?: "main"
    }

    private fun fetchGitTreeJson(branch: String, githubToken: String): String {
        val branchesToTry = listOf(branch, "main", "master").distinct()
        var lastError: Throwable? = null
        for (candidate in branchesToTry) {
            val url = "https://api.github.com/repos/$owner/$repo/git/trees/$candidate?recursive=1"
            val request = buildGitHubRequest(url, githubToken)
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrBlank()) return body
                    } else if (response.code != 404) {
                        throw IOException("GitHub API returned HTTP ${response.code} for $repoId")
                    }
                }
            } catch (t: Throwable) {
                lastError = t
                if (t is IOException && t.message?.contains("HTTP 403") == true) throw t
            }
        }
        throw lastError ?: IOException("Unable to fetch Git tree for $repoId")
    }

    private fun buildGitHubRequest(url: String, githubToken: String): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AriWall-Android")
        if (githubToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${githubToken.trim()}")
        }
        return builder.build()
    }

    companion object {
        private val PHONE_HINTS = listOf("mobile", "phone", "portrait", "vertical", "amoled")
        private val DESKTOP_HINTS = listOf("desktop", "ultrawide", "widescreen", "landscape")

        /** The tree API has no image sizes, so folder and file names are the only clue up front. */
        internal fun phoneHintRank(entry: GitHubTreeImageEntry): Int {
            val path = entry.path.lowercase(Locale.ROOT)
            return when {
                PHONE_HINTS.any { it in path } -> 0
                DESKTOP_HINTS.any { it in path } -> 2
                else -> 1
            }
        }

        const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
        private val IGNORED_SEGMENTS = listOf(
            "readme", "preview", "banner", "icon", "logo", "avatar", "thumb",
            "screenshot", ".github", "badge", "cover",
        )

        fun parseTreeJson(
            owner: String,
            repo: String,
            branch: String,
            json: String,
        ): List<GitHubTreeImageEntry> {
            val treeArray = JSONObject(json).optJSONArray("tree") ?: return emptyList()
            val results = mutableListOf<GitHubTreeImageEntry>()

            for (i in 0 until treeArray.length()) {
                val node = treeArray.optJSONObject(i) ?: continue
                if (node.optString("type") != "blob") continue
                val path = node.optString("path").trim()
                if (path.isBlank()) continue

                val lowerPath = path.lowercase(Locale.ROOT)
                val ext = lowerPath.substringAfterLast('.', "")
                if (ext !in IMAGE_EXTENSIONS) continue

                val fileName = path.substringAfterLast('/')
                val lowerFile = fileName.lowercase(Locale.ROOT)
                if (IGNORED_SEGMENTS.any { lowerFile.contains(it) || lowerPath.startsWith("$it/") }) {
                    continue
                }

                val folderRaw = if (path.contains('/')) {
                    path.substringBeforeLast('/').substringAfterLast('/')
                } else {
                    "General"
                }
                val category = folderRaw
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                    .ifBlank { "General" }

                val title = fileName.substringBeforeLast('.')
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                    .ifBlank { "Wallpaper" }

                val encodedPath = path.split('/').joinToString("/") { segment ->
                    URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")
                }
                val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/$encodedPath"
                val sha = node.optString("sha").take(16).ifBlank { path.hashCode().toUInt().toString(16) }

                results.add(
                    GitHubTreeImageEntry(
                        id = sha,
                        path = path,
                        folderCategory = category,
                        title = title,
                        rawUrl = rawUrl,
                    )
                )
            }
            return results
        }

        fun encodeEntriesJson(entries: List<GitHubTreeImageEntry>): String {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("p", e.path)
                        put("c", e.folderCategory)
                        put("t", e.title)
                        put("u", e.rawUrl)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeEntriesJson(json: String): List<GitHubTreeImageEntry> {
            val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            val list = ArrayList<GitHubTreeImageEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    GitHubTreeImageEntry(
                        id = obj.optString("id"),
                        path = obj.optString("p"),
                        folderCategory = obj.optString("c"),
                        title = obj.optString("t"),
                        rawUrl = obj.optString("u"),
                    )
                )
            }
            return list
        }
    }
}
