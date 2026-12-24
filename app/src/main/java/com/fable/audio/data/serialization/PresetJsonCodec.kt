package com.fable.audio.data.serialization

import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetExportBundle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object PresetJsonCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encodePreset(preset: AudioPreset): String {
        return json.encodeToString(preset.validated())
    }

    fun encodeBundle(presets: List<AudioPreset>, nowMs: Long = System.currentTimeMillis()): String {
        val bundle = PresetExportBundle(
            schemaVersion = AudioPreset.CURRENT_SCHEMA_VERSION,
            appName = "CYMRA",
            exportedAtEpochMs = nowMs,
            presets = presets.map { it.validated() }
        )
        return json.encodeToString(bundle)
    }

    fun decodePresets(rawJson: String): Result<List<AudioPreset>> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty." }

        // Support importing either a full PresetExportBundle or a single AudioPreset JSON object
        val imported = if (trimmed.contains("\"presets\"")) {
            val bundle = json.decodeFromString<PresetExportBundle>(trimmed)
            require(bundle.schemaVersion in 1..AudioPreset.CURRENT_SCHEMA_VERSION) {
                "Unsupported preset schema version: ${bundle.schemaVersion}"
            }
            require(bundle.presets.isNotEmpty()) { "Preset bundle contains no presets." }
            bundle.presets
        } else {
            val single = json.decodeFromString<AudioPreset>(trimmed)
            require(single.schemaVersion in 1..AudioPreset.CURRENT_SCHEMA_VERSION) {
                "Unsupported preset schema version: ${single.schemaVersion}"
            }
            listOf(single)
        }

        imported.map { it.validated() }
    }
}
