package com.dipti.ariwall.data.taste

import com.dipti.ariwall.data.local.RotationHistoryEntity
import com.dipti.ariwall.data.local.TasteDao
import com.dipti.ariwall.data.local.TasteWeightEntity
import com.dipti.ariwall.domain.model.Wallpaper
import com.dipti.ariwall.domain.taste.TasteFeatures
import com.dipti.ariwall.domain.taste.TasteProfile
import com.dipti.ariwall.domain.taste.TasteSignal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Stores what the user seems to like. Everything stays in the app's own database. */
class TasteRepository(
    private val dao: TasteDao,
    private val isLearningEnabled: suspend () -> Boolean,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val writeMutex = Mutex()

    suspend fun record(signal: TasteSignal, wallpaper: Wallpaper) {
        if (!isLearningEnabled()) return
        writeMutex.withLock {
            val now = clockMs()
            val current = dao.getWeights().associateBy { it.feature }
            val updated = TasteFeatures.of(wallpaper).map { feature ->
                val previous = current[feature]
                val faded = previous?.let { TasteProfile.decay(it.weight, now - it.updatedAtMs) } ?: 0f
                TasteWeightEntity(feature, faded + signal.weight, now)
            }
            dao.upsertWeights(updated)
        }
    }

    suspend fun profile(): TasteProfile =
        if (isLearningEnabled()) dao.getWeights().toProfile() else TasteProfile(emptyMap())

    fun observeProfile(): Flow<TasteProfile> = dao.observeWeights().map { it.toProfile() }

    suspend fun reset() = writeMutex.withLock { dao.clearWeights() }

    suspend fun recentlyShownIds(limit: Int): Set<String> = dao.getRecentlyShown(limit).toSet()

    suspend fun markShown(wallpaperId: String) {
        dao.upsertHistory(RotationHistoryEntity(wallpaperId, clockMs()))
        dao.trimHistory(MAX_HISTORY)
    }

    private fun List<TasteWeightEntity>.toProfile(): TasteProfile {
        val now = clockMs()
        return TasteProfile(associate { it.feature to TasteProfile.decay(it.weight, now - it.updatedAtMs) })
    }

    companion object {
        const val MAX_HISTORY = 400
    }
}
