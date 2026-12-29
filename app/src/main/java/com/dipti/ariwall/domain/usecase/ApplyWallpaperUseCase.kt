package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.WallpaperTarget
import java.io.File

fun interface WallpaperApplyGateway {
    suspend fun apply(file: File, target: WallpaperTarget): Result<Unit>
}

class ApplyWallpaperUseCase(
    private val gateway: WallpaperApplyGateway,
) {
    suspend operator fun invoke(file: File, target: WallpaperTarget): Result<Unit> {
        return gateway.apply(file, target)
    }
}
