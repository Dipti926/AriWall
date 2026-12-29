package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.AlbumSyncResult
import com.dipti.ariwall.domain.repository.WallpaperRepository

class SyncAlbumUseCase(
    private val repository: WallpaperRepository,
) {
    suspend operator fun invoke(urlOverride: String? = null): Result<AlbumSyncResult> {
        return repository.syncAlbum(urlOverride)
    }
}
