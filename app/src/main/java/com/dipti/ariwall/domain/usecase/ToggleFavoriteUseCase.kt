package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.repository.WallpaperRepository

class ToggleFavoriteUseCase(
    private val repository: WallpaperRepository,
    private val onToggled: suspend (Wallpaper) -> Unit = {},
) {
    suspend operator fun invoke(id: String) {
        repository.toggleFavorite(id)
        repository.getWallpaperById(id)?.let { onToggled(it) }
    }
}
