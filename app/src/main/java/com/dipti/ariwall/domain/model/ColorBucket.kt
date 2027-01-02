package com.dipti.ariwall.domain.model

/** Coarse colour families, broad enough that a handful of choices reveals a preference. */
enum class ColorBucket(val label: String) {
    BLACK("Black"),
    GRAY("Grey"),
    WHITE("White"),
    RED("Red"),
    ORANGE("Orange"),
    YELLOW("Yellow"),
    GREEN("Green"),
    TEAL("Teal"),
    BLUE("Blue"),
    PURPLE("Purple"),
    PINK("Pink");

    val isChromatic: Boolean get() = this != BLACK && this != GRAY && this != WHITE

    companion object {
        /** Share of pixels a colour needs to define an image that is otherwise black or grey. */
        private const val ACCENT_SHARE = 0.12f

        fun of(rgb: Int): ColorBucket {
            val r = (rgb shr 16 and 0xFF) / 255f
            val g = (rgb shr 8 and 0xFF) / 255f
            val b = (rgb and 0xFF) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val delta = max - min
            val saturation = if (max <= 0f) 0f else delta / max

            if (max < 0.14f) return BLACK
            if (saturation < 0.18f) {
                return when {
                    max < 0.24f -> BLACK
                    max > 0.82f -> WHITE
                    else -> GRAY
                }
            }
            val hue = when (max) {
                r -> 60f * (((g - b) / delta) % 6f)
                g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }
            return when {
                hue < 14f || hue >= 345f -> RED
                hue < 42f -> ORANGE
                hue < 68f -> YELLOW
                hue < 158f -> GREEN
                hue < 192f -> TEAL
                hue < 255f -> BLUE
                hue < 292f -> PURPLE
                else -> PINK
            }
        }

        fun fromHex(hex: String?): ColorBucket? {
            val digits = hex?.trim()?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
            return digits.toIntOrNull(16)?.let(::of)
        }

        /** Average colour of the family that best characterises [pixels], as `#rrggbb`. */
        fun dominantHex(pixels: IntArray): String? {
            if (pixels.isEmpty()) return null
            val groups = pixels.groupBy(::of)
            val accent = groups.filterKeys { it.isChromatic }.maxByOrNull { it.value.size }
            val chosen = accent?.takeIf { it.value.size >= pixels.size * ACCENT_SHARE }
                ?: groups.maxBy { it.value.size }
            val members = chosen.value
            val r = members.sumOf { it shr 16 and 0xFF } / members.size
            val g = members.sumOf { it shr 8 and 0xFF } / members.size
            val b = members.sumOf { it and 0xFF } / members.size
            return "#%02x%02x%02x".format(r, g, b)
        }
    }
}
