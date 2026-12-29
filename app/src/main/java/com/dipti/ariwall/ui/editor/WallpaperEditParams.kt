package com.dipti.ariwall.ui.editor

import android.graphics.ColorMatrix
import kotlin.math.abs

enum class OpticalEffect(val id: String, val label: String) {
    NONE("none", "None"),
    ATMOSPHERE("atmosphere", "Atmosphere"),
    WAVES("waves", "Waves"),
    PIXELATE("pixelate", "Pixelate"),
    HEXAGONS("hexagons", "Hexagons"),
    GRID("grid", "Grid"),
    DOT_GRID("dot_grid", "Dot Grid"),
}

data class WallpaperEditParams(
    val brightness: Float = 0f,       // -1f..1f
    val contrast: Float = 1f,         // 0.5f..2.0f
    val saturation: Float = 1f,       // 0f..2.0f
    val effect: OpticalEffect = OpticalEffect.NONE,
    val effectIntensity: Float = 0.5f,// 0f..1f
    val zoom: Float = 1f,             // 1f..4f
    val panX: Float = 0f,             // normalized -1f..1f fraction of overflow
    val panY: Float = 0f,             // normalized -1f..1f fraction of overflow
) {
    val isModified: Boolean
        get() = abs(brightness) > 0.005f ||
            abs(contrast - 1f) > 0.005f ||
            abs(saturation - 1f) > 0.005f ||
            (effect != OpticalEffect.NONE && effectIntensity > 0.01f) ||
            zoom > 1.01f ||
            abs(panX) > 0.005f ||
            abs(panY) > 0.005f

    /**
     * Builds a 4x5 row-major Android [ColorMatrix] combining saturation, contrast, and brightness.
     */
    fun toAndroidColorMatrix(): ColorMatrix {
        val satMatrix = ColorMatrix().apply { setSaturation(saturation) }

        val c = contrast
        val translate = (-0.5f * c + 0.5f) * 255f + brightness * 110f
        val contrastBrightnessMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )

        val combined = ColorMatrix()
        combined.postConcat(satMatrix)
        combined.postConcat(contrastBrightnessMatrix)
        return combined
    }
}
