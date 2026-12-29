package com.dipti.ariwall.domain.usecase

import java.io.File

fun interface WallpaperDownloadGateway {
    suspend fun saveToGallery(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<String>
}

class DownloadWallpaperUseCase(
    private val gateway: WallpaperDownloadGateway,
) {
    suspend operator fun invoke(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<String> {
        return gateway.saveToGallery(sourceFile, wallpaperId, mimeType)
    }
}
