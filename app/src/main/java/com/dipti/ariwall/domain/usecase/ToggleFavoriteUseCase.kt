package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.repository.WallpaperRepository

class ToggleFavoriteUseCase(
    private val repository: WallpaperRepository,
) {
    suspend operator fun invoke(id: String) {
        repository.toggleFavorite(id)
    }
}
