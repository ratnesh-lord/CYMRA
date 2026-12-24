package com.fable.audio.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.fable.audio.domain.models.PresetCategory

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val isBuiltIn: Boolean,
    val isFavorite: Boolean,
    val jsonPayload: String,
    val version: Int,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "recent_presets")
data class RecentPresetEntity(
    @PrimaryKey val presetId: String,
    val activatedAtEpochMs: Long
)

@Entity(tableName = "preset_history")
data class PresetHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val presetId: String,
    val presetName: String,
    val intensity: Float,
    val activatedAtEpochMs: Long,
    val outputDeviceName: String
)

fun String.toPresetCategory(): PresetCategory =
    runCatching { PresetCategory.valueOf(this) }.getOrDefault(PresetCategory.CUSTOM)
