package com.dipti.ariwall.data.remote

import org.json.JSONArray
import java.security.MessageDigest

data class ParsedAlbumItem(
    val id: String,
    val baseUrl: String,
    val thumbnailUrl: String,
    val originalUrl: String,
    val width: Int,
    val height: Int,
    val createdAtMs: Long,
    val addedAtMs: Long,
    val sortOrder: Int,
)

data class ParsedAlbum(
    val title: String?,
    val items: List<ParsedAlbumItem>,
)

object GooglePhotosHtmlParser {

    private const val THUMBNAIL_SUFFIX = "=w600"
    private const val ORIGINAL_SUFFIX = "=s0"
    private const val MIN_PHOTO_DIMENSION_PX = 200

    private val EXCLUDED_PATH_MARKERS = listOf(
        "/a/",
        "/a-/",
        "/ogw/",
        "/cm/",
        "/proxy/",
        "googleusercontent.com/s/",
    )

    private val ICON_SIZE_PARAM_REGEX = Regex(
        """=(?:s(?:16|24|32|40|48|56|64|72|80|96)(?:-[a-z0-9]+)?|w(?:16|24|32|40|48|56|64|72|80|96)(?:-[a-z0-9]+)?|s\d+-c(?:-[a-z0-9]+)?)$""",
        RegexOption.IGNORE_CASE,
    )

    private val SCRIPT_BLOCK_REGEX = Regex(
        """<script\b[^>]*>(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )

    private val PW_URL_REGEX = Regex(
        """https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_\-]+(?:=[^"'\s<>\\)]*)?"""
    )

    private val GENERIC_LH3_URL_REGEX = Regex(
        """https://lh3\.googleusercontent\.com/[A-Za-z0-9_\-/]+(?:=[^"'\s<>\\)]*)?"""
    )

    fun parse(html: String): ParsedAlbum {
        if (html.isBlank()) return ParsedAlbum(title = null, items = emptyList())

        val structured = parseFromInitDataCallbacks(html)
        if (structured.items.isNotEmpty()) {
            return structured
        }

        val fallbackTitle = structured.title ?: extractMetaAlbumTitle(html)
        val fallbackItems = parseFallbackUrls(html)
        return ParsedAlbum(title = fallbackTitle, items = fallbackItems)
    }

    internal fun parseFromInitDataCallbacks(html: String): ParsedAlbum {
        val dataArrays = extractInitDataCallbackArrays(html)
        val seenBaseUrls = LinkedHashSet<String>()
        val items = mutableListOf<ParsedAlbumItem>()
        var albumTitle: String? = null

        for (rawJson in dataArrays) {
            val root = runCatching { JSONArray(rawJson) }.getOrNull() ?: continue
            if (albumTitle == null) {
                albumTitle = extractAlbumTitleFromRoot(root)
            }
            val candidateList = root.optJSONArray(1) ?: continue
            for (i in 0 until candidateList.length()) {
                val entry = candidateList.optJSONArray(i) ?: continue
                val mediaMeta = entry.optJSONArray(1) ?: continue
                val rawUrl = mediaMeta.optString(0).takeIf { it.isNotBlank() } ?: continue
                val width = mediaMeta.optInt(1, 0)
                val height = mediaMeta.optInt(2, 0)

                if (width > 0 && height > 0 && (width < MIN_PHOTO_DIMENSION_PX || height < MIN_PHOTO_DIMENSION_PX)) {
                    continue
                }

                val baseUrl = normalizeAndValidateBaseUrl(rawUrl, requirePwPath = false) ?: continue
                if (!seenBaseUrls.add(baseUrl)) continue

                val mediaId = entry.optString(0).takeIf { it.isNotBlank() } ?: sha256Short(baseUrl)
                val createdAtMs = entry.optLong(2, 0L).coerceAtLeast(0L)
                val addedAtMs = entry.optLong(5, 0L).coerceAtLeast(0L)

                items.add(
                    ParsedAlbumItem(
                        id = mediaId,
                        baseUrl = baseUrl,
                        thumbnailUrl = "$baseUrl$THUMBNAIL_SUFFIX",
                        originalUrl = "$baseUrl$ORIGINAL_SUFFIX",
                        width = width.coerceAtLeast(0),
                        height = height.coerceAtLeast(0),
                        createdAtMs = createdAtMs,
                        addedAtMs = addedAtMs,
                        sortOrder = items.size,
                    )
                )
            }
        }

        return ParsedAlbum(
            title = albumTitle ?: extractMetaAlbumTitle(html),
            items = items,
        )
    }

    internal fun extractInitDataCallbackArrays(html: String): List<String> {
        val results = mutableListOf<String>()
        var searchFrom = 0
        val marker = "AF_initDataCallback("

        while (searchFrom < html.length) {
            val startIdx = html.indexOf(marker, searchFrom)
            if (startIdx == -1) break

            val dataKeyIdx = html.indexOf("data:", startIdx + marker.length)
            val callbackCloseHint = html.indexOf("});", startIdx + marker.length)
            if (dataKeyIdx == -1 || (callbackCloseHint != -1 && dataKeyIdx > callbackCloseHint)) {
                searchFrom = startIdx + marker.length
                continue
            }

            var arrayStart = dataKeyIdx + "data:".length
            while (arrayStart < html.length && html[arrayStart].isWhitespace()) {
                arrayStart++
            }
            if (arrayStart >= html.length || html[arrayStart] != '[') {
                searchFrom = dataKeyIdx + "data:".length
                continue
            }

            val arrayEnd = findMatchingBracket(html, arrayStart)
            if (arrayEnd != -1) {
                results.add(html.substring(arrayStart, arrayEnd + 1))
                searchFrom = arrayEnd + 1
            } else {
                searchFrom = arrayStart + 1
            }
        }
        return results
    }

    private fun findMatchingBracket(text: String, openIndex: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false

        for (i in openIndex until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                if (inString) escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                when (ch) {
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return -1
    }

    private fun extractAlbumTitleFromRoot(root: JSONArray): String? {
        val meta = root.optJSONArray(3) ?: return null
        val candidate = meta.optString(1).trim()
        return candidate.takeIf { it.isNotEmpty() && it != "null" }
    }

    private fun extractMetaAlbumTitle(html: String): String? {
        val ogRegex = Regex(
            """<meta\s+property=["']og:title["']\s+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )
        return ogRegex.find(html)?.groupValues?.getOrNull(1)
            ?.trim()
            ?.removeSuffix(" - Google Photos")
            ?.takeIf { it.isNotBlank() }
    }

    internal fun parseFallbackUrls(html: String): List<ParsedAlbumItem> {
        val scriptJoined = SCRIPT_BLOCK_REGEX.findAll(html)
            .joinToString("\n") { it.groupValues[1] }
        val searchSource = scriptJoined.ifBlank { html }
        val unescaped = unescapeUrlTokens(searchSource)

        val pwMatches = collectNormalizedUrls(unescaped, PW_URL_REGEX, requirePwPath = true)
        val finalUrls = if (pwMatches.isNotEmpty()) {
            pwMatches
        } else {
            collectNormalizedUrls(unescaped, GENERIC_LH3_URL_REGEX, requirePwPath = false)
        }

        return finalUrls.mapIndexed { index, baseUrl ->
            ParsedAlbumItem(
                id = sha256Short(baseUrl),
                baseUrl = baseUrl,
                thumbnailUrl = "$baseUrl$THUMBNAIL_SUFFIX",
                originalUrl = "$baseUrl$ORIGINAL_SUFFIX",
                width = 0,
                height = 0,
                createdAtMs = 0L,
                addedAtMs = 0L,
                sortOrder = index,
            )
        }
    }

    private fun collectNormalizedUrls(
        text: String,
        regex: Regex,
        requirePwPath: Boolean,
    ): List<String> {
        val unique = LinkedHashSet<String>()
        for (match in regex.findAll(text)) {
            val baseUrl = normalizeAndValidateBaseUrl(match.value, requirePwPath) ?: continue
            unique.add(baseUrl)
        }
        return unique.toList()
    }

    internal fun normalizeAndValidateBaseUrl(
        rawInput: String,
        requirePwPath: Boolean,
    ): String? {
        val unescaped = unescapeUrlTokens(rawInput).trim()
            .trimEnd('"', '\'', ')', ',', ';', ']')
        if (!unescaped.startsWith("https://lh3.googleusercontent.com/")) return null

        val lower = unescaped.lowercase()
        if (EXCLUDED_PATH_MARKERS.any { lower.contains(it) }) return null

        val queryTrimmed = unescaped.substringBefore('?').substringBefore('#')
        val isLikelyIconParam = ICON_SIZE_PARAM_REGEX.containsMatchIn(queryTrimmed)
        if (isLikelyIconParam) return null

        val baseUrl = stripSizeParameter(queryTrimmed)
        val path = baseUrl.removePrefix("https://lh3.googleusercontent.com/")
        if (requirePwPath && !path.startsWith("pw/")) return null
        if (path.length < 24) return null

        return baseUrl
    }

    fun stripSizeParameter(url: String): String {
        val eqIndex = url.lastIndexOf('=')
        val slashIndex = url.lastIndexOf('/')
        return if (eqIndex > slashIndex) {
            url.substring(0, eqIndex)
        } else {
            url
        }
    }

    private fun unescapeUrlTokens(input: String): String {
        return input
            .replace("\\u003d", "=")
            .replace("\\u0026", "&")
            .replace("\\u002f", "/")
            .replace("\\/", "/")
    }

    internal fun sha256Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
