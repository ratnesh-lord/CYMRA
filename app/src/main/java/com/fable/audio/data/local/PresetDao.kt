package com.fable.audio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PresetEntity?

    @Query("SELECT * FROM presets WHERE isFavorite = 1 ORDER BY name ASC")
    fun observeFavorites(): Flow<List<PresetEntity>>

    @Query("SELECT COUNT(*) FROM presets WHERE isBuiltIn = 1")
    suspend fun countBuiltIn(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PresetEntity>)

    @Query("UPDATE presets SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM presets WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustom(id: String)

    @Query("SELECT p.* FROM presets p INNER JOIN recent_presets r ON p.id = r.presetId ORDER BY r.activatedAtEpochMs DESC LIMIT 10")
    fun observeRecent(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(recent: RecentPresetEntity)

    @Insert
    suspend fun insertHistory(entry: PresetHistoryEntity)

    @Query("SELECT * FROM preset_history ORDER BY activatedAtEpochMs DESC LIMIT 30")
    fun observeHistory(): Flow<List<PresetHistoryEntity>>
}
