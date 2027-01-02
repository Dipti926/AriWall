package com.dipti.ariwall.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** How strongly the user leans towards one wallpaper trait, e.g. `color:blue`. */
@Entity(tableName = "taste_weights")
data class TasteWeightEntity(
    @PrimaryKey
    val feature: String,
    val weight: Float,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
)

@Entity(tableName = "rotation_history")
data class RotationHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "wallpaper_id")
    val wallpaperId: String,
    @ColumnInfo(name = "shown_at_ms")
    val shownAtMs: Long,
)

@Dao
interface TasteDao {
    @Query("SELECT * FROM taste_weights")
    fun observeWeights(): Flow<List<TasteWeightEntity>>

    @Query("SELECT * FROM taste_weights")
    suspend fun getWeights(): List<TasteWeightEntity>

    @Upsert
    suspend fun upsertWeights(weights: List<TasteWeightEntity>)

    @Query("DELETE FROM taste_weights")
    suspend fun clearWeights()

    @Upsert
    suspend fun upsertHistory(entry: RotationHistoryEntity)

    @Query("SELECT wallpaper_id FROM rotation_history ORDER BY shown_at_ms DESC LIMIT :limit")
    suspend fun getRecentlyShown(limit: Int): List<String>

    @Query(
        """
        DELETE FROM rotation_history WHERE wallpaper_id NOT IN (
            SELECT wallpaper_id FROM rotation_history ORDER BY shown_at_ms DESC LIMIT :keep
        )
        """
    )
    suspend fun trimHistory(keep: Int)
}
