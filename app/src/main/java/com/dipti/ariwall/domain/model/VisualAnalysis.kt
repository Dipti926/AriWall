package com.dipti.ariwall.domain.model

/** What was measured on-device from a cached thumbnail. Zero dimensions mean "not measured". */
data class VisualAnalysis(
    val wallpaperId: String,
    val darknessScore: Float,
    val dominantColorHex: String?,
    val width: Int = 0,
    val height: Int = 0,
)
