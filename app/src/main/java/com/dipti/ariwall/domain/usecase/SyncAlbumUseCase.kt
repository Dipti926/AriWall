package com.dipti.ariwall.domain.usecase

import com.dipti.ariwall.domain.model.MultiAlbumSyncResult
import com.dipti.ariwall.domain.repository.WallpaperRepository

class SyncAlbumUseCase(
    private val repository: WallpaperRepository,
) {
    suspend operator fun invoke(): MultiAlbumSyncResult {
        return repository.syncAllEnabledAlbums()
    }
}
