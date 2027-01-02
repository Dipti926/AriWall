package com.dipti.ariwall.domain.usecase

import android.content.Intent
import java.io.File

interface WallpaperShareGateway {
    suspend fun createShareIntent(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent>

    /** Opens the system chooser of apps that can set a picture as wallpaper. */
    suspend fun createSetWithIntent(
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

    suspend fun setWithAnotherApp(
        sourceFile: File,
        wallpaperId: String,
        mimeType: String,
    ): Result<Intent> = gateway.createSetWithIntent(sourceFile, wallpaperId, mimeType)
}
