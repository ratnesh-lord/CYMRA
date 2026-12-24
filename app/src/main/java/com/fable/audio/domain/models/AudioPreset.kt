package com.fable.audio.domain.models

import kotlinx.serialization.Serializable

@Serializable
enum class PresetCategory(val displayName: String, val accentHex: Long) {
    CINEMATIC("Cinematic", 0xFF06B6D4),
    LO_FI("Lo-Fi", 0xFFF59E0B),
    MUSIC_ENHANCEMENT("Enhancement", 0xFF10B981),
    EXPERIMENTAL("Experimental", 0xFF8B5CF6),
    CUSTOM("My Presets", 0xFFF43F5E)
}

@Serializable
enum class FilterType(val code: Int, val label: String) {
    PEAKING(0, "Peak"),
    LOW_SHELF(1, "Low Shelf"),
    HIGH_SHELF(2, "High Shelf"),
    LOW_PASS(3, "Low Pass"),
    HIGH_PASS(4, "High Pass"),
    BAND_PASS(5, "Band Pass"),
    NOTCH(6, "Notch")
}

@Serializable
enum class SaturationMode(val code: Int, val label: String) {
    OFF(0, "Off"),
    TAPE(1, "Tape"),
    TUBE(2, "Tube"),
    SOFT_CLIP(3, "Soft Clip")
}

@Serializable
enum class ReverbMode(val code: Int, val label: String) {
    ROOM(0, "Room"),
    HALL(1, "Hall"),
    PLATE(2, "Plate"),
    AMBIENT(3, "Ambient")
}

@Serializable
data class EqBand(
    val frequencyHz: Float,
    val gainDb: Float,
    val q: Float = 1.0f,
    val type: FilterType = FilterType.PEAKING,
    val enabled: Boolean = true
)

@Serializable
data class ToneFilterConfig(
    val lowPassEnabled: Boolean = false,
    val lowPassHz: Float = 18000f,
    val lowPassQ: Float = 0.707f,
    val highPassEnabled: Boolean = false,
    val highPassHz: Float = 25f,
    val highPassQ: Float = 0.707f,
    val notchEnabled: Boolean = false,
    val notchHz: Float = 60f,
    val notchQ: Float = 4.0f,
    val bandPassEnabled: Boolean = false,
    val bandPassHz: Float = 1000f,
    val bandPassQ: Float = 1.0f
)

@Serializable
data class SaturationConfig(
    val enabled: Boolean = false,
    val mode: SaturationMode = SaturationMode.TAPE,
    val drive: Float = 0.0f,
    val warmth: Float = 0.0f,
    val mix: Float = 0.0f
)

@Serializable
data class StereoConfig(
    val enabled: Boolean = true,
    val width: Float = 1.0f,
    val midGainDb: Float = 0.0f,
    val sideGainDb: Float = 0.0f,
    val monoCompatBass: Boolean = true
)

@Serializable
data class ReverbConfig(
    val enabled: Boolean = false,
    val mode: ReverbMode = ReverbMode.ROOM,
    val size: Float = 0.45f,
    val damping: Float = 0.5f,
    val mix: Float = 0.0f
)

@Serializable
data class CompressorConfig(
    val enabled: Boolean = false,
    val thresholdDb: Float = -18f,
    val ratio: Float = 1.8f,
    val attackMs: Float = 20f,
    val releaseMs: Float = 150f,
    val makeupGainDb: Float = 0f
)

@Serializable
data class VinylConfig(
    val enabled: Boolean = false,
    val noiseLevel: Float = 0.0f,
    val crackleAmount: Float = 0.0f
)

@Serializable
data class LimiterConfig(
    val enabled: Boolean = true,
    val ceilingDb: Float = -0.3f,
    val releaseMs: Float = 60f
)

@Serializable
data class EqualizerConfig(
    val enabled: Boolean = true,
    val bands: List<EqBand> = AudioPreset.defaultEqBands()
)

@Serializable
data class AudioPreset(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String,
    val name: String,
    val category: PresetCategory,
    val description: String,
    val soundCharacter: List<String> = emptyList(),
    val recommendedFor: String = "All genres",
    val accentHex: Long = category.accentHex,
    val secondaryAccentHex: Long = 0xFF3B82F6,
    val defaultIntensity: Float = 0.85f,
    val preampDb: Float = 0.0f,
    val outputGainDb: Float = 0.0f,
    val referenceSampleRateHz: Int = 48000,
    val channelCount: Int = 2,
    val equalizer: EqualizerConfig = EqualizerConfig(),
    val filters: ToneFilterConfig = ToneFilterConfig(),
    val saturation: SaturationConfig = SaturationConfig(),
    val stereo: StereoConfig = StereoConfig(),
    val reverb: ReverbConfig = ReverbConfig(),
    val compression: CompressorConfig = CompressorConfig(),
    val vinyl: VinylConfig = VinylConfig(),
    val limiter: LimiterConfig = LimiterConfig(),
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val version: Int = 1,
    val updatedAtEpochMs: Long = 0L
) {
    fun validated(): AudioPreset {
        val safeBands = (if (equalizer.bands.isEmpty()) defaultEqBands() else equalizer.bands)
            .take(10)
            .map { band ->
                band.copy(
                    frequencyHz = band.frequencyHz.coerceIn(20f, 20000f),
                    gainDb = band.gainDb.coerceIn(-12f, 12f),
                    q = band.q.coerceIn(0.2f, 10f)
                )
            }
            .let { list ->
                if (list.size == 10) list else {
                    val defaults = defaultEqBands()
                    List(10) { idx -> list.getOrElse(idx) { defaults[idx] } }
                }
            }

        return copy(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            name = name.trim().ifBlank { "Untitled Preset" }.take(48),
            description = description.trim().take(240),
            defaultIntensity = defaultIntensity.coerceIn(0f, 1f),
            preampDb = preampDb.coerceIn(-12f, 12f),
            outputGainDb = outputGainDb.coerceIn(-12f, 6f),
            referenceSampleRateHz = referenceSampleRateHz.coerceIn(8000, 192000),
            channelCount = channelCount.coerceIn(1, 2),
            equalizer = equalizer.copy(bands = safeBands),
            filters = filters.copy(
                lowPassHz = filters.lowPassHz.coerceIn(120f, 20000f),
                lowPassQ = filters.lowPassQ.coerceIn(0.2f, 10f),
                highPassHz = filters.highPassHz.coerceIn(20f, 4000f),
                highPassQ = filters.highPassQ.coerceIn(0.2f, 10f),
                notchHz = filters.notchHz.coerceIn(30f, 16000f),
                notchQ = filters.notchQ.coerceIn(0.5f, 12f),
                bandPassHz = filters.bandPassHz.coerceIn(60f, 16000f),
                bandPassQ = filters.bandPassQ.coerceIn(0.3f, 8f)
            ),
            saturation = saturation.copy(
                drive = saturation.drive.coerceIn(0f, 1f),
                warmth = saturation.warmth.coerceIn(0f, 1f),
                mix = saturation.mix.coerceIn(0f, 1f)
            ),
            stereo = stereo.copy(
                width = stereo.width.coerceIn(0f, 2f),
                midGainDb = stereo.midGainDb.coerceIn(-6f, 6f),
                sideGainDb = stereo.sideGainDb.coerceIn(-6f, 6f)
            ),
            reverb = reverb.copy(
                size = reverb.size.coerceIn(0f, 1f),
                damping = reverb.damping.coerceIn(0f, 1f),
                mix = reverb.mix.coerceIn(0f, 0.75f)
            ),
            compression = compression.copy(
                thresholdDb = compression.thresholdDb.coerceIn(-48f, 0f),
                ratio = compression.ratio.coerceIn(1f, 12f),
                attackMs = compression.attackMs.coerceIn(1f, 200f),
                releaseMs = compression.releaseMs.coerceIn(10f, 1000f),
                makeupGainDb = compression.makeupGainDb.coerceIn(-6f, 12f)
            ),
            vinyl = vinyl.copy(
                noiseLevel = vinyl.noiseLevel.coerceIn(0f, 1f),
                crackleAmount = vinyl.crackleAmount.coerceIn(0f, 1f)
            ),
            limiter = limiter.copy(
                ceilingDb = limiter.ceilingDb.coerceIn(-6f, 0f),
                releaseMs = limiter.releaseMs.coerceIn(10f, 500f)
            )
        )
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        val STANDARD_FREQUENCIES = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

        fun defaultEqBands(gains: List<Float> = List(10) { 0f }): List<EqBand> {
            return STANDARD_FREQUENCIES.mapIndexed { idx, freq ->
                EqBand(
                    frequencyHz = freq,
                    gainDb = gains.getOrElse(idx) { 0f },
                    q = if (idx == 0 || idx == 9) 0.707f else 1.0f,
                    type = when (idx) {
                        0 -> FilterType.LOW_SHELF
                        9 -> FilterType.HIGH_SHELF
                        else -> FilterType.PEAKING
                    },
                    enabled = true
                )
            }
        }
    }
}

@Serializable
data class PresetExportBundle(
    val schemaVersion: Int = AudioPreset.CURRENT_SCHEMA_VERSION,
    val appName: String = "CYMRA",
    val exportedAtEpochMs: Long = 0L,
    val presets: List<AudioPreset> = emptyList()
)
