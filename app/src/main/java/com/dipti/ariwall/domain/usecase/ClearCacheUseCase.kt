package com.dipti.ariwall.domain.usecase

interface CacheMaintenanceGateway {
    suspend fun calculateDiskCacheBytes(): Long
    suspend fun clearAllCaches(): Long
}

class ClearCacheUseCase(
    private val gateway: CacheMaintenanceGateway,
) {
    suspend operator fun invoke(): Long {
        return gateway.clearAllCaches()
    }

    suspend fun getCacheSizeBytes(): Long {
        return gateway.calculateDiskCacheBytes()
    }
}
