package com.fable.audio.audio.transitions

import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.CompressorConfig
import com.fable.audio.domain.models.EqBand
import com.fable.audio.domain.models.EqualizerConfig
import com.fable.audio.domain.models.PresetCategory
import com.fable.audio.domain.models.ReverbConfig
import com.fable.audio.domain.models.SaturationConfig
import com.fable.audio.domain.models.StereoConfig
import com.fable.audio.domain.models.ToneFilterConfig
import com.fable.audio.domain.models.VinylConfig
import kotlin.math.pow

/**
 * Perceptually appropriate preset interpolation used for A -> B preset morphing
 * and intensity scaling (logarithmic for frequencies, linear/smoothstep for gains & mixes).
 */
object PresetInterpolator {

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun logLerp(a: Float, b: Float, t: Float): Float {
        val sa = a.coerceAtLeast(1f)
        val sb = b.coerceAtLeast(1f)
        return sa * (sb / sa).pow(t)
    }

    fun smoothStep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    fun morph(presetA: AudioPreset, presetB: AudioPreset, rawT: Float): AudioPreset {
        val t = smoothStep(rawT)
        if (t <= 0.001f) return presetA
        if (t >= 0.999f) return presetB

        val bandsA = presetA.equalizer.bands
        val bandsB = presetB.equalizer.bands
        val blendedBands = List(10) { idx ->
            val ba = bandsA.getOrElse(idx) { AudioPreset.defaultEqBands()[idx] }
            val bb = bandsB.getOrElse(idx) { AudioPreset.defaultEqBands()[idx] }
            val ga = if (presetA.equalizer.enabled && ba.enabled) ba.gainDb else 0f
            val gb = if (presetB.equalizer.enabled && bb.enabled) bb.gainDb else 0f
            EqBand(
                frequencyHz = logLerp(ba.frequencyHz, bb.frequencyHz, t),
                gainDb = lerp(ga, gb, t),
                q = lerp(ba.q, bb.q, t),
                type = if (t < 0.5f) ba.type else bb.type,
                enabled = ba.enabled || bb.enabled
            )
        }

        val satMix = lerp(
            if (presetA.saturation.enabled) presetA.saturation.mix else 0f,
            if (presetB.saturation.enabled) presetB.saturation.mix else 0f,
            t
        )
        val revMix = lerp(
            if (presetA.reverb.enabled) presetA.reverb.mix else 0f,
            if (presetB.reverb.enabled) presetB.reverb.mix else 0f,
            t
        )
        val compRatio = lerp(
            if (presetA.compression.enabled) presetA.compression.ratio else 1f,
            if (presetB.compression.enabled) presetB.compression.ratio else 1f,
            t
        )
        val vinylNoise = lerp(
            if (presetA.vinyl.enabled) presetA.vinyl.noiseLevel else 0f,
            if (presetB.vinyl.enabled) presetB.vinyl.noiseLevel else 0f,
            t
        )
        val vinylCrackle = lerp(
            if (presetA.vinyl.enabled) presetA.vinyl.crackleAmount else 0f,
            if (presetB.vinyl.enabled) presetB.vinyl.crackleAmount else 0f,
            t
        )

        return AudioPreset(
            id = "morph_${presetA.id}_${presetB.id}",
            name = "${presetA.name} → ${presetB.name}",
            category = if (t < 0.5f) presetA.category else presetB.category,
            description = "Morphed sound profile (${(t * 100).toInt()}% toward ${presetB.name}).",
            accentHex = if (t < 0.5f) presetA.accentHex else presetB.accentHex,
            secondaryAccentHex = presetB.accentHex,
            defaultIntensity = lerp(presetA.defaultIntensity, presetB.defaultIntensity, t),
            preampDb = lerp(presetA.preampDb, presetB.preampDb, t),
            outputGainDb = lerp(presetA.outputGainDb, presetB.outputGainDb, t),
            equalizer = EqualizerConfig(
                enabled = presetA.equalizer.enabled || presetB.equalizer.enabled,
                bands = blendedBands
            ),
            filters = ToneFilterConfig(
                lowPassEnabled = presetA.filters.lowPassEnabled || presetB.filters.lowPassEnabled,
                lowPassHz = logLerp(
                    if (presetA.filters.lowPassEnabled) presetA.filters.lowPassHz else 19500f,
                    if (presetB.filters.lowPassEnabled) presetB.filters.lowPassHz else 19500f,
                    t
                ),
                highPassEnabled = presetA.filters.highPassEnabled || presetB.filters.highPassEnabled,
                highPassHz = logLerp(
                    if (presetA.filters.highPassEnabled) presetA.filters.highPassHz else 20f,
                    if (presetB.filters.highPassEnabled) presetB.filters.highPassHz else 20f,
                    t
                ),
                notchEnabled = if (t < 0.5f) presetA.filters.notchEnabled else presetB.filters.notchEnabled,
                notchHz = logLerp(presetA.filters.notchHz, presetB.filters.notchHz, t)
            ),
            saturation = SaturationConfig(
                enabled = satMix > 0.005f,
                mode = if (t < 0.5f) presetA.saturation.mode else presetB.saturation.mode,
                drive = lerp(presetA.saturation.drive, presetB.saturation.drive, t),
                warmth = lerp(presetA.saturation.warmth, presetB.saturation.warmth, t),
                mix = satMix
            ),
            stereo = StereoConfig(
                enabled = true,
                width = lerp(presetA.stereo.width, presetB.stereo.width, t),
                midGainDb = lerp(presetA.stereo.midGainDb, presetB.stereo.midGainDb, t),
                sideGainDb = lerp(presetA.stereo.sideGainDb, presetB.stereo.sideGainDb, t),
                monoCompatBass = presetA.stereo.monoCompatBass || presetB.stereo.monoCompatBass
            ),
            reverb = ReverbConfig(
                enabled = revMix > 0.005f,
                mode = if (t < 0.5f) presetA.reverb.mode else presetB.reverb.mode,
                size = lerp(presetA.reverb.size, presetB.reverb.size, t),
                damping = lerp(presetA.reverb.damping, presetB.reverb.damping, t),
                mix = revMix
            ),
            compression = CompressorConfig(
                enabled = compRatio > 1.02f,
                thresholdDb = lerp(presetA.compression.thresholdDb, presetB.compression.thresholdDb, t),
                ratio = compRatio,
                attackMs = lerp(presetA.compression.attackMs, presetB.compression.attackMs, t),
                releaseMs = lerp(presetA.compression.releaseMs, presetB.compression.releaseMs, t),
                makeupGainDb = lerp(presetA.compression.makeupGainDb, presetB.compression.makeupGainDb, t)
            ),
            vinyl = VinylConfig(
                enabled = vinylNoise > 0.005f || vinylCrackle > 0.005f,
                noiseLevel = vinylNoise,
                crackleAmount = vinylCrackle
            ),
            limiter = presetB.limiter
        ).validated()
    }
}
