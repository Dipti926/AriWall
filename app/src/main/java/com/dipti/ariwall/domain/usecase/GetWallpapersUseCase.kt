package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.model.WallpaperFilter
import com.dipti.ariwall.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GetWallpapersUseCase(
    private val repository: WallpaperRepository,
) {
    operator fun invoke(filter: WallpaperFilter): Flow<List<Wallpaper>> {
        return repository.observeWallpapers().map { wallpapers ->
            applyFilter(wallpapers, filter)
        }
    }

    companion object {
        fun applyFilter(wallpapers: List<Wallpaper>, filter: WallpaperFilter): List<Wallpaper> {
            return when (filter) {
                WallpaperFilter.ALL -> wallpapers.sortedBy { it.sortOrder }
                WallpaperFilter.PORTRAIT -> wallpapers
                    .filter { it.isPortrait || (it.width == 0 && it.height == 0) }
                    .sortedBy { it.sortOrder }
                WallpaperFilter.RECENT -> wallpapers
                    .sortedWith(
                        compareByDescending<Wallpaper> { it.latestTimestampMs }
                            .thenBy { it.sortOrder }
                    )
            }
        }
    }
}
