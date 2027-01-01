package com.dipti.ariwall.data.remote

import com.dipti.ariwall.domain.model.computeResolutionLabel
import org.json.JSONArray
import org.json.JSONObject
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
    val title: String = "",
    val resolutionLabel: String = "",
)

data class ParsedAlbum(
    val title: String?,
    val items: List<ParsedAlbumItem>,
    /** Continuation token for the next page, or null when [items] is the whole album. */
    val nextPageToken: String? = null,
    /** Google's own id for the shared album, needed to request further pages. */
    val mediaKey: String? = null,
)

object GooglePhotosHtmlParser {

    private const val THUMBNAIL_SUFFIX = "=w600"
    private const val ORIGINAL_SUFFIX = "=s0"
    private const val MIN_PHOTO_DIMENSION_PX = 200
    const val PAGE_RPC_ID = "snAcKc"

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

    private val IMG_TAG_REGEX = Regex(
        """<img\b[^>]*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val ALT_ATTR_REGEX = Regex(
        """\balt=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )

    private val SRC_ATTR_REGEX = Regex(
        """\b(?:src|data-src)=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )

    private val META_REFRESH_REGEX = Regex(
        """<meta[^>]*http-equiv=["']refresh["'][^>]*content=["'][^"']*url\s*=\s*([^"'\s;>]+)[^"']*["']""",
        RegexOption.IGNORE_CASE,
    )

    private val OPAQUE_ID_REGEX = Regex("""^[A-Za-z0-9_\-]{18,}$""")
    private val HEX_HASH_REGEX = Regex("""^[0-9a-f]{12,}$""", RegexOption.IGNORE_CASE)

    fun extractMetaRefreshUrl(html: String): String? {
        return META_REFRESH_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.trim()
            ?.trim('"', '\'')
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    fun parse(html: String): ParsedAlbum {
        if (html.isBlank()) return ParsedAlbum(title = null, items = emptyList())

        val altMap = extractImgAltTextMap(html)

        val structured = parseFromInitDataCallbacks(html, altMap)
        if (structured.items.isNotEmpty()) {
            return structured
        }

        val fallbackTitle = structured.title ?: extractMetaAlbumTitle(html)
        val fallbackItems = parseFallbackUrls(html, altMap)
        return ParsedAlbum(title = fallbackTitle, items = fallbackItems)
    }

    internal fun parseFromInitDataCallbacks(
        html: String,
        altMap: Map<String, String> = emptyMap(),
    ): ParsedAlbum {
        val dataArrays = extractInitDataCallbackArrays(html)
        val seenBaseUrls = HashSet<String>()
        val items = mutableListOf<ParsedAlbumItem>()
        var albumTitle: String? = null
        var nextPageToken: String? = null
        var mediaKey: String? = null

        for (rawJson in dataArrays) {
            val root = runCatching { JSONArray(rawJson) }.getOrNull() ?: continue
            if (albumTitle == null) {
                albumTitle = extractAlbumTitleFromRoot(root)
            }
            val before = items.size
            appendEntries(root, altMap, seenBaseUrls, items)
            if (items.size > before && nextPageToken == null) {
                nextPageToken = extractNextPageToken(root)
                mediaKey = root.optJSONArray(3)?.optString(0)?.takeIf { it.isNotBlank() && it != "null" }
            }
        }

        return ParsedAlbum(
            title = albumTitle ?: extractMetaAlbumTitle(html),
            items = items,
            nextPageToken = nextPageToken,
            mediaKey = mediaKey,
        )
    }

    /**
     * Form value for the `snAcKc` RPC, the same call the Google Photos web page makes when a
     * shared album is scrolled past the ~300 photos embedded in its HTML.
     */
    fun buildPageRequest(mediaKey: String, pageToken: String, authKey: String?): String {
        val arguments = JSONArray()
            .put(mediaKey)
            .put(pageToken)
            .put(JSONObject.NULL)
            .put(authKey ?: JSONObject.NULL)
        val call = JSONArray()
            .put(PAGE_RPC_ID)
            .put(arguments.toString())
            .put(JSONObject.NULL)
            .put("generic")
        return JSONArray().put(JSONArray().put(call)).toString()
    }

    /** Parses a `batchexecute` response, or returns null if it carries no album page. */
    fun parsePageResponse(body: String): ParsedAlbum? {
        for (line in body.lineSequence()) {
            if (!line.startsWith("[[")) continue
            val envelopes = runCatching { JSONArray(line) }.getOrNull() ?: continue
            for (i in 0 until envelopes.length()) {
                val envelope = envelopes.optJSONArray(i) ?: continue
                if (envelope.optString(0) != "wrb.fr" || envelope.optString(1) != PAGE_RPC_ID) continue
                val payload = envelope.opt(2) as? String ?: continue
                val root = runCatching { JSONArray(payload) }.getOrNull() ?: continue
                val items = mutableListOf<ParsedAlbumItem>()
                appendEntries(root, emptyMap(), HashSet(), items)
                return ParsedAlbum(
                    title = null,
                    items = items,
                    nextPageToken = extractNextPageToken(root),
                )
            }
        }
        return null
    }

    private fun extractNextPageToken(root: JSONArray): String? =
        (root.opt(2) as? String)?.takeIf { it.isNotBlank() }

    private fun appendEntries(
        root: JSONArray,
        altMap: Map<String, String>,
        seenBaseUrls: MutableSet<String>,
        items: MutableList<ParsedAlbumItem>,
    ) {
        val candidateList = root.optJSONArray(1) ?: return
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

            val safeWidth = width.coerceAtLeast(0)
            val safeHeight = height.coerceAtLeast(0)
            items.add(
                ParsedAlbumItem(
                    id = entry.optString(0).takeIf { it.isNotBlank() } ?: sha256Short(baseUrl),
                    baseUrl = baseUrl,
                    thumbnailUrl = "$baseUrl$THUMBNAIL_SUFFIX",
                    originalUrl = "$baseUrl$ORIGINAL_SUFFIX",
                    width = safeWidth,
                    height = safeHeight,
                    createdAtMs = entry.optLong(2, 0L).coerceAtLeast(0L),
                    addedAtMs = entry.optLong(5, 0L).coerceAtLeast(0L),
                    sortOrder = items.size,
                    title = extractItemTitle(entry, baseUrl, altMap),
                    resolutionLabel = computeResolutionLabel(safeWidth, safeHeight),
                )
            )
        }
    }

    internal fun extractItemTitle(
        entry: JSONArray,
        baseUrl: String,
        altMap: Map<String, String>,
    ): String {
        // Check trailing metadata dictionary / extra string fields where Google Photos places captions or filenames
        for (idx in 9 until entry.length()) {
            val element = entry.opt(idx) ?: continue
            when (element) {
                is String -> sanitizeCandidateTitle(element)?.let { return it }
                is JSONObject -> {
                    val keys = element.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = element.opt(key)
                        if (value is String) {
                            sanitizeCandidateTitle(value)?.let { return it }
                        } else if (value is JSONArray) {
                            extractReadableString(value)?.let { return it }
                        }
                    }
                }
                is JSONArray -> {
                    extractReadableString(element)?.let { return it }
                }
            }
        }
        return altMap[baseUrl].orEmpty()
    }

    private fun extractReadableString(array: JSONArray): String? {
        for (i in 0 until array.length()) {
            val value = array.opt(i)
            if (value is String) {
                sanitizeCandidateTitle(value)?.let { return it }
            }
        }
        return null
    }

    private fun sanitizeCandidateTitle(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.length < 3 || trimmed.length > 120) return null
        if (trimmed == "null") return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return null
        if (trimmed.startsWith("AF1Qip")) return null
        if (OPAQUE_ID_REGEX.matches(trimmed) && !trimmed.contains(' ') && !trimmed.contains('.')) return null
        if (HEX_HASH_REGEX.matches(trimmed)) return null
        if (trimmed.all { it.isDigit() }) return null
        return trimmed
    }

    private fun extractImgAltTextMap(html: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (match in IMG_TAG_REGEX.findAll(html)) {
            val tag = match.value
            val alt = ALT_ATTR_REGEX.find(tag)?.groupValues?.getOrNull(1)?.trim() ?: continue
            if (alt.isBlank() || alt.equals("Photo", ignoreCase = true) || alt.equals("Image", ignoreCase = true)) {
                continue
            }
            val src = SRC_ATTR_REGEX.find(tag)?.groupValues?.getOrNull(1) ?: continue
            val normalizedBase = normalizeAndValidateBaseUrl(src, requirePwPath = false) ?: continue
            sanitizeCandidateTitle(alt)?.let { cleaned ->
                map.putIfAbsent(normalizedBase, cleaned)
            }
        }
        return map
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

    internal fun parseFallbackUrls(
        html: String,
        altMap: Map<String, String> = emptyMap(),
    ): List<ParsedAlbumItem> {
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
                title = altMap[baseUrl].orEmpty(),
                resolutionLabel = "",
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
