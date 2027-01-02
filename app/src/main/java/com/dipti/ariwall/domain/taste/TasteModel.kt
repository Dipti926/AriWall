package com.dipti.ariwall.domain.taste

import com.dipti.ariwall.domain.model.ColorBucket
import com.dipti.ariwall.domain.model.PhoneFit
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.model.WallpaperSource
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/** Things the user does that say something about a wallpaper, and how much they say. */
enum class TasteSignal(val weight: Float) {
    APPLIED(3f),
    FAVORITED(2f),
    DOWNLOADED(1.5f),
    SHARED(1f),

    /** An automatically chosen wallpaper stayed up for its whole interval. */
    KEPT(0.25f),

    /** The user asked for the next wallpaper instead of keeping the automatic one. */
    SKIPPED(-1f),

    /** The user replaced an automatic wallpaper by hand. */
    REPLACED(-1f),
    UNFAVORITED(-1.5f),
}

/** Breaks a wallpaper down into the traits a preference can attach to, as `kind:value` strings. */
object TasteFeatures {
    private val STOP_WORDS = setOf(
        "wallpaper", "wallpapers", "wallhaven", "backiee", "image", "photo", "picture", "general",
        "screenshot", "with", "from", "this", "that", "and", "the", "original", "collection",
    )
    private val WORD_BREAK = Regex("[^\\p{L}]+")
    private val SHAPE_CATEGORIES = setOf(
        WallpaperCategory.PORTRAIT,
        WallpaperCategory.WIDESCREEN,
        WallpaperCategory.UHD_4K,
        WallpaperCategory.GENERAL,
        // Covered more precisely by the tone feature.
        WallpaperCategory.AMOLED_DARK,
    )
    private const val MAX_WORDS = 5

    fun of(wallpaper: Wallpaper): List<String> = buildList {
        add("source:${wallpaper.source.id}")
        add("album:${wallpaper.albumId}")
        toneOf(wallpaper.darknessScore)?.let { add("tone:$it") }
        ColorBucket.fromHex(wallpaper.dominantColorHex)?.let { add("color:${it.name.lowercase()}") }
        wallpaper.categories.filter { it !in SHAPE_CATEGORIES }.forEach { add("category:${it.id}") }
        wallpaper.authorName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { add("author:$it") }
        "${meaningfulTitle(wallpaper)} ${wallpaper.folderCategory.orEmpty()}"
            .lowercase()
            .split(WORD_BREAK)
            .filter { it.length >= 4 && it !in STOP_WORDS }
            .distinct()
            .take(MAX_WORDS)
            .forEach { add("word:$it") }
    }

    /** Google Photos often supplies an internal token instead of a caption; real captions have spaces. */
    private fun meaningfulTitle(wallpaper: Wallpaper): String =
        wallpaper.title.takeUnless {
            wallpaper.source == WallpaperSource.GOOGLE_PHOTOS && ' ' !in it.trim()
        }.orEmpty()

    private fun toneOf(darkness: Float): String? = when {
        darkness < 0f -> null
        darkness >= 0.62f -> "dark"
        darkness >= 0.3f -> "moody"
        else -> "bright"
    }
}

/** Learned preferences. Weights fade over time so that old choices count for less than recent ones. */
class TasteProfile(private val weights: Map<String, Float>) {

    /** Roughly how much has been learned: every signal touches exactly one source feature. */
    val evidence: Float = weights.entries
        .filter { it.key.startsWith("source:") }
        .sumOf { abs(it.value).toDouble() }
        .toFloat()

    val isEmpty: Boolean get() = weights.isEmpty()

    /** Positive for wallpapers resembling what the user chooses, negative for what they reject. */
    fun score(wallpaper: Wallpaper): Float =
        TasteFeatures.of(wallpaper)
            .groupBy { it.substringBefore(':') }
            .entries
            .sumOf { (kind, features) ->
                // Averaged per kind, so long titles do not outweigh colour or tone.
                val average = features.map { squash(weights[it] ?: 0f) }.average()
                average * (KIND_IMPORTANCE[kind] ?: 0f)
            }
            .toFloat()

    /** Human-readable summary of the strongest likes, for display in Settings. */
    fun topLikes(limit: Int): List<String> = weights.entries
        .filter { it.value >= MIN_LIKE }
        .mapNotNull { (feature, weight) -> describe(feature)?.let { it to weight } }
        .sortedByDescending { it.second }
        .map { it.first }
        .distinct()
        .take(limit)

    private fun squash(weight: Float): Double = (weight / (abs(weight) + SATURATION)).toDouble()

    private fun describe(feature: String): String? {
        val value = feature.substringAfter(':')
        return when (feature.substringBefore(':')) {
            "tone" -> value.replaceFirstChar { it.uppercase() }
            "color" -> ColorBucket.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }?.label
            "category" -> WallpaperCategory.fromId(value)?.title
            "word" -> value.replaceFirstChar { it.uppercase() }
            else -> null
        }
    }

    companion object {
        private const val SATURATION = 4f
        private const val MIN_LIKE = 1f
        private const val HALF_LIFE_MS = 45.0 * 24 * 60 * 60 * 1000

        private val KIND_IMPORTANCE = mapOf(
            "tone" to 1.0f,
            "color" to 1.0f,
            "category" to 1.0f,
            "word" to 0.6f,
            "author" to 0.5f,
            "album" to 0.4f,
            "source" to 0.3f,
        )

        fun decay(weight: Float, elapsedMs: Long): Float {
            if (elapsedMs <= 0L) return weight
            return (weight * 0.5.pow(elapsedMs / HALF_LIFE_MS)).toFloat()
        }
    }
}

/**
 * Picks the next automatic wallpaper: mostly things that match the learned taste, with enough
 * chance left over to keep discovering new styles. With nothing learned it is a fair shuffle.
 */
class TastefulPicker(private val random: Random = Random.Default) {

    fun pick(
        candidates: List<Wallpaper>,
        profile: TasteProfile,
        recentlyShownIds: Set<String>,
        preferPortrait: Boolean,
    ): Wallpaper? {
        val fresh = candidates.filter { it.id !in recentlyShownIds }.ifEmpty { candidates }
        val pool = if (preferPortrait) {
            fresh.filter { PhoneFit.tier(it) <= PhoneFit.TIER_PORTRAIT }
                .ifEmpty { fresh.filter { PhoneFit.tier(it) == PhoneFit.TIER_UNKNOWN } }
                .ifEmpty { fresh }
        } else {
            fresh
        }
        if (pool.isEmpty()) return null
        if (profile.isEmpty || random.nextFloat() < explorationRate(profile)) return pool.random(random)

        return sample(pool, SAMPLE_SIZE).maxByOrNull { profile.score(it) * TASTE_STRENGTH + gumbel() }
    }

    private fun explorationRate(profile: TasteProfile): Float =
        (INITIAL_EXPLORATION - profile.evidence * EXPLORATION_DROP).coerceAtLeast(MIN_EXPLORATION)

    private fun sample(pool: List<Wallpaper>, size: Int): List<Wallpaper> =
        if (pool.size <= size) pool else List(size) { pool[random.nextInt(pool.size)] }.distinctBy { it.id }

    /** Gumbel noise turns "take the maximum" into a weighted random draw. */
    private fun gumbel(): Float {
        val uniform = random.nextDouble().coerceIn(1e-9, 1.0 - 1e-9)
        return -ln(-ln(uniform)).toFloat()
    }

    private companion object {
        const val SAMPLE_SIZE = 120
        const val TASTE_STRENGTH = 4f
        const val INITIAL_EXPLORATION = 0.5f
        const val EXPLORATION_DROP = 0.02f
        const val MIN_EXPLORATION = 0.15f
    }
}
