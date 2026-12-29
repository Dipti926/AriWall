package com.dipti.ariwall.domain.usecase

import android.content.Intent
import java.io.File

fun interface WallpaperShareGateway {
    suspend fun createShareIntent(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent>
}

class ShareWallpaperUseCase(
    private val gateway: WallpaperShareGateway,
) {
    suspend operator fun invoke(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent> {
        return gateway.createShareIntent(sourceFile, wallpaperId, mimeType)
    }
}
