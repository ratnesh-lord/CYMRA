package com.fable.audio.audio.dsp

import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.MeteringData

/**
 * JNI wrapper for libfable_dsp.so (native/dsp_core C++17 engine).
 * Safely reports availability so FABLE automatically falls back to KotlinDspEngine
 * when built in an environment without CMake/NDK.
 */
object NativeDspBridge {
    val isAvailable: Boolean = try {
        System.loadLibrary("fable_dsp")
        true
    } catch (_: Throwable) {
        false
    }

    external fun nativeCreate(sampleRate: Float, channels: Int): Long
    external fun nativeDestroy(handle: Long)
    external fun nativePrepare(handle: Long, sampleRate: Float, channels: Int)
    external fun nativeReset(handle: Long)
    external fun nativeProcessFloat(handle: Long, buffer: FloatArray, numFrames: Int, numChannels: Int)
    external fun nativeUpdateConfig(
        handle: Long,
        bypass: Boolean,
        intensity: Float,
        preampDb: Float,
        outputGainDb: Float,
        transitionMs: Float,
        eqEnabled: Boolean,
        eqFreqs: FloatArray,
        eqGains: FloatArray,
        eqQs: FloatArray,
        eqTypes: IntArray,
        lowPassEnabled: Boolean,
        lowPassHz: Float,
        highPassEnabled: Boolean,
        highPassHz: Float,
        notchEnabled: Boolean,
        notchHz: Float,
        satEnabled: Boolean,
        satMode: Int,
        satDrive: Float,
        satWarmth: Float,
        satMix: Float,
        stereoEnabled: Boolean,
        stereoWidth: Float,
        monoCompatBass: Boolean,
        reverbEnabled: Boolean,
        reverbMode: Int,
        reverbSize: Float,
        reverbDamping: Float,
        reverbMix: Float,
        compEnabled: Boolean,
        compThresholdDb: Float,
        compRatio: Float,
        compAttackMs: Float,
        compReleaseMs: Float,
        compMakeupDb: Float,
        vinylEnabled: Boolean,
        vinylNoise: Float,
        vinylCrackle: Float,
        limiterEnabled: Boolean,
        limiterCeilingDb: Float,
        immediate: Boolean
    )

    external fun nativeGetMetering(handle: Long, outMetrics: FloatArray)
    external fun nativeGetSpectrum(handle: Long, outBins: FloatArray)
    external fun nativeGetWaveform(handle: Long, outSamples: FloatArray)

    fun pushPreset(
        handle: Long,
        preset: AudioPreset,
        intensity: Float,
        bypass: Boolean,
        transitionMs: Float,
        immediate: Boolean = false
    ) {
        if (!isAvailable || handle == 0L) return
        val safe = preset.validated()
        val bands = safe.equalizer.bands
        val freqs = FloatArray(10) { bands[it].frequencyHz }
        val gains = FloatArray(10) { bands[it].gainDb }
        val qs = FloatArray(10) { bands[it].q }
        val types = IntArray(10) { bands[it].type.code }

        nativeUpdateConfig(
            handle = handle,
            bypass = bypass,
            intensity = intensity.coerceIn(0f, 1f),
            preampDb = safe.preampDb,
            outputGainDb = safe.outputGainDb,
            transitionMs = transitionMs.coerceIn(50f, 1000f),
            eqEnabled = safe.equalizer.enabled,
            eqFreqs = freqs,
            eqGains = gains,
            eqQs = qs,
            eqTypes = types,
            lowPassEnabled = safe.filters.lowPassEnabled,
            lowPassHz = safe.filters.lowPassHz,
            highPassEnabled = safe.filters.highPassEnabled,
            highPassHz = safe.filters.highPassHz,
            notchEnabled = safe.filters.notchEnabled,
            notchHz = safe.filters.notchHz,
            satEnabled = safe.saturation.enabled,
            satMode = safe.saturation.mode.code,
            satDrive = safe.saturation.drive,
            satWarmth = safe.saturation.warmth,
            satMix = safe.saturation.mix,
            stereoEnabled = safe.stereo.enabled,
            stereoWidth = safe.stereo.width,
            monoCompatBass = safe.stereo.monoCompatBass,
            reverbEnabled = safe.reverb.enabled,
            reverbMode = safe.reverb.mode.code,
            reverbSize = safe.reverb.size,
            reverbDamping = safe.reverb.damping,
            reverbMix = safe.reverb.mix,
            compEnabled = safe.compression.enabled,
            compThresholdDb = safe.compression.thresholdDb,
            compRatio = safe.compression.ratio,
            compAttackMs = safe.compression.attackMs,
            compReleaseMs = safe.compression.releaseMs,
            compMakeupDb = safe.compression.makeupGainDb,
            vinylEnabled = safe.vinyl.enabled,
            vinylNoise = safe.vinyl.noiseLevel,
            vinylCrackle = safe.vinyl.crackleAmount,
            limiterEnabled = safe.limiter.enabled,
            limiterCeilingDb = safe.limiter.ceilingDb,
            immediate = immediate
        )
    }

    fun readMetering(handle: Long): MeteringData {
        if (!isAvailable || handle == 0L) return MeteringData()
        val metrics = FloatArray(6)
        nativeGetMetering(handle, metrics)
        return MeteringData(
            inputPeakDb = metrics[0],
            outputPeakDb = metrics[1],
            outputRmsDb = metrics[2],
            gainReductionDb = metrics[3],
            stereoCorrelation = metrics[4],
            limiterActive = metrics[5] > 0.5f
        )
    }
}
