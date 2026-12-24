package com.fable.audio.data.repositories

import com.fable.audio.data.local.PresetDao
import com.fable.audio.data.local.PresetEntity
import com.fable.audio.data.local.PresetHistoryEntity
import com.fable.audio.data.local.RecentPresetEntity
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.data.serialization.PresetJsonCodec
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PresetRepository @Inject constructor(
    private val dao: PresetDao
) {
    suspend fun seedBuiltInsIfNeeded() {
        val entities = BuiltInPresets.ALL.map { preset ->
            val existing = dao.getById(preset.id)
            val fav = existing?.isFavorite ?: (preset.id in setOf("animated_epic", "warm_lofi", "deep_bass"))
            preset.copy(isFavorite = fav).toEntity()
        }
        dao.upsertAll(entities)
    }

    fun observeAllPresets(): Flow<List<AudioPreset>> =
        dao.observeAll().map { list -> list.mapNotNull { it.toDomain() } }

    fun observeFavorites(): Flow<List<AudioPreset>> =
        dao.observeFavorites().map { list -> list.mapNotNull { it.toDomain() } }

    fun observeRecent(): Flow<List<AudioPreset>> =
        dao.observeRecent().map { list -> list.mapNotNull { it.toDomain() } }

    fun observeHistory(): Flow<List<PresetHistoryEntity>> = dao.observeHistory()

    suspend fun getPreset(id: String): AudioPreset? = dao.getById(id)?.toDomain()

    suspend fun toggleFavorite(presetId: String) {
        val existing = dao.getById(presetId) ?: return
        dao.setFavorite(presetId, !existing.isFavorite)
    }

    suspend fun recordActivation(preset: AudioPreset, intensity: Float, outputDeviceName: String) {
        val now = System.currentTimeMillis()
        dao.upsertRecent(RecentPresetEntity(preset.id, now))
        dao.insertHistory(
            PresetHistoryEntity(
                presetId = preset.id,
                presetName = preset.name,
                intensity = intensity,
                activatedAtEpochMs = now,
                outputDeviceName = outputDeviceName
            )
        )
    }

    suspend fun saveCustomPreset(preset: AudioPreset): AudioPreset {
        val safe = preset.copy(
            id = if (preset.isBuiltIn || preset.id.isBlank()) "custom_${UUID.randomUUID().toString().take(8)}" else preset.id,
            category = if (preset.isBuiltIn) PresetCategory.CUSTOM else preset.category,
            isBuiltIn = false,
            updatedAtEpochMs = System.currentTimeMillis()
        ).validated()
        dao.upsert(safe.toEntity())
        return safe
    }

    suspend fun duplicatePreset(source: AudioPreset, newName: String = "${source.name} Copy"): AudioPreset {
        return saveCustomPreset(
            source.copy(
                id = "",
                name = newName,
                category = PresetCategory.CUSTOM,
                isBuiltIn = false,
                isFavorite = false
            )
        )
    }

    suspend fun deleteCustomPreset(id: String) {
        dao.deleteCustom(id)
    }

    suspend fun exportCustomPresetsJson(allPresets: List<AudioPreset>): String {
        val toExport = allPresets.filter { !it.isBuiltIn }.ifEmpty { allPresets }
        return PresetJsonCodec.encodeBundle(toExport)
    }

    suspend fun importPresetsJson(rawJson: String): Result<List<AudioPreset>> {
        return PresetJsonCodec.decodePresets(rawJson).map { presets ->
            presets.map { imported ->
                saveCustomPreset(
                    imported.copy(
                        id = "imported_${UUID.randomUUID().toString().take(8)}",
                        isBuiltIn = false,
                        category = if (imported.category == PresetCategory.CUSTOM) PresetCategory.CUSTOM else imported.category
                    )
                )
            }
        }
    }

    private fun AudioPreset.toEntity(): PresetEntity = PresetEntity(
        id = id,
        name = name,
        category = category.name,
        isBuiltIn = isBuiltIn,
        isFavorite = isFavorite,
        jsonPayload = PresetJsonCodec.encodePreset(this),
        version = version,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun PresetEntity.toDomain(): AudioPreset? {
        return PresetJsonCodec.decodePresets(jsonPayload).getOrNull()?.firstOrNull()?.copy(
            isFavorite = isFavorite,
            isBuiltIn = isBuiltIn
        )
    }
}
