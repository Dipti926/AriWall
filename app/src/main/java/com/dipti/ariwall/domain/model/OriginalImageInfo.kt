package com.dipti.ariwall.domain.model

import java.io.File
import java.util.Locale

data class OriginalImageInfo(
    val file: File,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String,
    val suggestedTitle: String? = null,
) {
    fun resolutionAndSizeLabel(): String {
        val resolution = if (width > 0 && height > 0) "$width × $height" else "Original"
        return "$resolution • ${formatBytes(sizeBytes)}"
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            return when {
                bytes < 1024L -> "$bytes B"
                bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
                bytes < 1024L * 1024L * 1024L -> String.format(
                    Locale.US,
                    "%.1f MB",
                    bytes / (1024.0 * 1024.0)
                )
                else -> String.format(
                    Locale.US,
                    "%.2f GB",
                    bytes / (1024.0 * 1024.0 * 1024.0)
                )
            }
        }
    }
}
