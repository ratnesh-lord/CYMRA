package com.fable.audio.audio.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.MeteringData
import com.fable.audio.domain.models.VisualizerSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Media3 AudioProcessor connecting FABLE's real-time DSP engine directly into ExoPlayer's
 * PCM audio output pipeline. Automatically uses native C++17 libfable_dsp.so on ARM64 devices
 * (like Nothing Phone 2a) and falls back cleanly to the mirrored KotlinDspEngine if needed.
 */
@UnstableApi
@Singleton
class FableDspAudioProcessor @Inject constructor() : AudioProcessor {

    private var inputFormat: AudioFormat = AudioFormat.NOT_SET
    private var outputFormat: AudioFormat = AudioFormat.NOT_SET
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded: Boolean = false

    private var floatScratch: FloatArray = FloatArray(4096)
    private var sampleRate: Float = 48000f
    private var channelCount: Int = 2

    private val useNative: Boolean = NativeDspBridge.isAvailable
    @Volatile private var nativeHandle: Long = 0L
    private val kotlinEngine = KotlinDspEngine(48000f, 2)

    private var currentPreset: AudioPreset = BuiltInPresets.findById("animated_epic")
    private var currentIntensity: Float = 0.80f
    private var currentBypass: Boolean = false
    private var currentTransitionMs: Float = 250f

    private val spectrumScratch = FloatArray(64)
    private val waveformScratch = FloatArray(128)
    @Volatile private var hasProcessedAudio: Boolean = false

    val isUsingNativeEngine: Boolean
        get() = useNative && nativeHandle != 0L

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported || inputAudioFormat.channelCount !in 1..2) {
            return AudioFormat.NOT_SET
        }
        inputFormat = inputAudioFormat
        outputFormat = inputAudioFormat
        sampleRate = inputAudioFormat.sampleRate.toFloat()
        channelCount = inputAudioFormat.channelCount

        ensureEnginePrepared()
        pushCurrentConfig(immediate = true)
        return outputFormat
    }

    override fun isActive(): Boolean = inputFormat != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val encoding = inputFormat.encoding
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val totalSamples = remaining / bytesPerSample
        val numFrames = totalSamples / channelCount
        if (numFrames <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        if (floatScratch.size < totalSamples) {
            floatScratch = FloatArray(totalSamples)
        }

        val orderedInput = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until totalSamples) {
                floatScratch[i] = orderedInput.float
            }
        } else {
            for (i in 0 until totalSamples) {
                floatScratch[i] = orderedInput.short / 32768f
            }
        }

        // Process in-place through real-time DSP engine (native C++ or Kotlin fallback)
        if (useNative) {
            ensureEnginePrepared()
            NativeDspBridge.nativeProcessFloat(nativeHandle, floatScratch, numFrames, channelCount)
        } else {
            kotlinEngine.processInterleaved(floatScratch, numFrames, channelCount)
        }
        hasProcessedAudio = true

        if (outputBuffer.capacity() < remaining) {
            outputBuffer = ByteBuffer.allocateDirect(remaining).order(ByteOrder.LITTLE_ENDIAN)
        } else {
            outputBuffer.clear()
        }

        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until totalSamples) {
                outputBuffer.putFloat(floatScratch[i].coerceIn(-1f, 1f))
            }
        } else {
            for (i in 0 until totalSamples) {
                val pcm = (floatScratch[i] * 32767f).toInt().coerceIn(-32768, 32767)
                outputBuffer.putShort(pcm.toShort())
            }
        }
        outputBuffer.flip()
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        if (useNative && nativeHandle != 0L) {
            NativeDspBridge.nativeReset(nativeHandle)
        } else {
            kotlinEngine.reset()
        }
    }

    override fun reset() {
        flush()
        inputFormat = AudioFormat.NOT_SET
        outputFormat = AudioFormat.NOT_SET
        hasProcessedAudio = false
    }

    fun releaseNative() {
        val handle = nativeHandle
        nativeHandle = 0L
        if (useNative && handle != 0L) {
            NativeDspBridge.nativeDestroy(handle)
        }
    }

    @Synchronized
    fun applyPreset(
        preset: AudioPreset,
        intensity: Float,
        bypass: Boolean,
        transitionMs: Float = 250f,
        immediate: Boolean = false
    ) {
        currentPreset = preset.validated()
        currentIntensity = intensity.coerceIn(0f, 1f)
        currentBypass = bypass
        currentTransitionMs = transitionMs.coerceIn(50f, 1000f)
        pushCurrentConfig(immediate)
    }

    @Synchronized
    private fun ensureEnginePrepared() {
        if (useNative) {
            if (nativeHandle == 0L) {
                nativeHandle = NativeDspBridge.nativeCreate(sampleRate, channelCount)
            } else {
                NativeDspBridge.nativePrepare(nativeHandle, sampleRate, channelCount)
            }
        } else {
            kotlinEngine.prepare(sampleRate, channelCount)
        }
    }

    private fun pushCurrentConfig(immediate: Boolean) {
        if (useNative && nativeHandle != 0L) {
            NativeDspBridge.pushPreset(
                handle = nativeHandle,
                preset = currentPreset,
                intensity = currentIntensity,
                bypass = currentBypass,
                transitionMs = currentTransitionMs,
                immediate = immediate
            )
        } else {
            kotlinEngine.updateConfig(
                preset = currentPreset,
                intensity = currentIntensity,
                bypass = currentBypass,
                transitionMs = currentTransitionMs,
                immediate = immediate
            )
        }
    }

    /**
     * Reads real FFT spectrum, waveform, band energies, and output meters
     * outside the real-time audio callback.
     */
    fun snapshotVisualizer(): VisualizerSnapshot {
        val metering: MeteringData
        if (useNative && nativeHandle != 0L) {
            NativeDspBridge.nativeGetSpectrum(nativeHandle, spectrumScratch)
            NativeDspBridge.nativeGetWaveform(nativeHandle, waveformScratch)
            metering = NativeDspBridge.readMetering(nativeHandle)
        } else {
            kotlinEngine.computeSpectrum(spectrumScratch)
            kotlinEngine.copyWaveform(waveformScratch)
            metering = kotlinEngine.metering
        }

        val bass = averageRange(spectrumScratch, 0, 14)
        val mid = averageRange(spectrumScratch, 14, 42)
        val treble = averageRange(spectrumScratch, 42, 64)
        val hasSignal = hasProcessedAudio && (metering.outputPeakDb > -80f || waveformScratch.any { abs(it) > 0.0005f })

        return VisualizerSnapshot(
            spectrumBins = spectrumScratch.copyOf(),
            waveform = waveformScratch.copyOf(),
            bassEnergy = bass,
            midEnergy = mid,
            trebleEnergy = treble,
            metering = metering,
            isRealAudioData = hasSignal
        )
    }

    private fun averageRange(arr: FloatArray, start: Int, endExclusive: Int): Float {
        if (arr.isEmpty() || endExclusive <= start) return 0f
        var sum = 0f
        val safeEnd = endExclusive.coerceAtMost(arr.size)
        for (i in start until safeEnd) sum += arr[i]
        return (sum / (safeEnd - start)).coerceIn(0f, 1f)
    }
}
