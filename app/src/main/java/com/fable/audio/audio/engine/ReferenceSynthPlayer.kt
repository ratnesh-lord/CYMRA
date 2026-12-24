package com.fable.audio.audio.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.fable.audio.audio.dsp.KotlinDspEngine
import com.fable.audio.audio.dsp.NativeDspBridge
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.MeteringData
import com.fable.audio.domain.models.VisualizerSnapshot
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a warm, rich, harmonic stereo reference soundscape (pad chords + subtle bass pulse
 * + sparkling high-frequency harmonics) processed in real time by FABLE's exact DSP engine.
 *
 * Purpose: Lets users on Nothing Phone (2a) audition EVERY preset, EQ change, filter, saturation,
 * stereo width, reverb, vinyl crackle, and smooth transition IMMEDIATELY before importing audio files.
 */
class ReferenceSynthPlayer {
    @Volatile private var running = false
    private var worker: Thread? = null
    private var track: AudioTrack? = null

    private val sampleRate = 48000
    private val channels = 2
    private val framesPerBlock = 512

    private val useNative = NativeDspBridge.isAvailable
    @Volatile private var nativeHandle: Long = 0L
    private val kotlinEngine = KotlinDspEngine(sampleRate.toFloat(), channels)

    private var currentPreset: AudioPreset? = null
    private var currentIntensity: Float = 0.8f
    private var currentBypass: Boolean = false
    private var currentTransitionMs: Float = 250f

    private val spectrumScratch = FloatArray(64)
    private val waveformScratch = FloatArray(128)

    val isPlaying: Boolean get() = running

    @Synchronized
    fun start(preset: AudioPreset, intensity: Float, bypass: Boolean, transitionMs: Float) {
        if (running) return
        currentPreset = preset
        currentIntensity = intensity
        currentBypass = bypass
        currentTransitionMs = transitionMs

        if (useNative && nativeHandle == 0L) {
            nativeHandle = NativeDspBridge.nativeCreate(sampleRate.toFloat(), channels)
        }
        applyPreset(preset, intensity, bypass, transitionMs, immediate = true)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(framesPerBlock * channels * 4 * 4)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf)
            .build()

        track = audioTrack
        audioTrack.play()
        running = true

        worker = thread(name = "FableRefSynth", priority = Thread.MAX_PRIORITY) {
            renderLoop(audioTrack)
        }
    }

    @Synchronized
    fun stop() {
        running = false
        worker?.join(600)
        worker = null
        runCatching {
            track?.pause()
            track?.flush()
            track?.release()
        }
        track = null
    }

    fun release() {
        stop()
        val h = nativeHandle
        nativeHandle = 0L
        if (useNative && h != 0L) {
            NativeDspBridge.nativeDestroy(h)
        }
    }

    fun applyPreset(
        preset: AudioPreset,
        intensity: Float,
        bypass: Boolean,
        transitionMs: Float,
        immediate: Boolean = false
    ) {
        currentPreset = preset
        currentIntensity = intensity
        currentBypass = bypass
        currentTransitionMs = transitionMs
        if (useNative && nativeHandle != 0L) {
            NativeDspBridge.pushPreset(nativeHandle, preset, intensity, bypass, transitionMs, immediate)
        } else {
            kotlinEngine.updateConfig(preset, intensity, bypass, transitionMs, immediate)
        }
    }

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
        val bass = (0 until 14).map { spectrumScratch[it] }.average().toFloat()
        val mid = (14 until 42).map { spectrumScratch[it] }.average().toFloat()
        val treble = (42 until 64).map { spectrumScratch[it] }.average().toFloat()
        return VisualizerSnapshot(
            spectrumBins = spectrumScratch.copyOf(),
            waveform = waveformScratch.copyOf(),
            bassEnergy = bass,
            midEnergy = mid,
            trebleEnergy = treble,
            metering = metering,
            isRealAudioData = running
        )
    }

    private fun renderLoop(audioTrack: AudioTrack) {
        val buf = FloatArray(framesPerBlock * channels)
        // Warm cinematic progression: Am9 -> Fmaj7 -> Cmaj9 -> G6
        val chords = arrayOf(
            floatArrayOf(110.0f, 164.81f, 261.63f, 329.63f, 493.88f),
            floatArrayOf(87.31f, 174.61f, 261.63f, 329.63f, 392.00f),
            floatArrayOf(130.81f, 196.00f, 293.66f, 329.63f, 587.33f),
            floatArrayOf(98.00f, 196.00f, 246.94f, 329.63f, 440.00f)
        )
        var sampleIdx = 0L
        val twoPi = (2.0 * PI)
        val samplesPerChord = sampleRate * 4L

        while (running) {
            for (i in 0 until framesPerBlock) {
                val t = sampleIdx.toDouble() / sampleRate.toDouble()
                val chordIdx = ((sampleIdx / samplesPerChord) % chords.size).toInt()
                val chordPos = (sampleIdx % samplesPerChord).toDouble() / samplesPerChord.toDouble()
                val chord = chords[chordIdx]

                // Gentle attack/decay pad envelope
                val env = (sin(chordPos * PI)).coerceIn(0.0, 1.0).let { 0.45 + 0.55 * it }

                // Soft kick / sub pulse every 0.5s (120 BPM) so users feel bass presets immediately
                val beatPos = (t * 2.0) % 1.0
                val kickEnv = exp(-beatPos * 11.0)
                val kickFreq = 52.0 + 48.0 * exp(-beatPos * 35.0)
                val kick = sin(twoPi * kickFreq * (beatPos * 0.5)) * kickEnv * 0.24

                // Crisp hi-hat shimmer tick on off-beats so treble/LPF/Lo-Fi presets shine unmistakably
                val hatPos = ((t * 4.0) + 0.5) % 1.0
                val hatEnv = exp(-hatPos * 42.0)
                val hatNoise = sin(sampleIdx * 12.9898) * sin(sampleIdx * 78.233)
                val hat = hatNoise * hatEnv * 0.045

                var l = kick + hat
                var r = kick + hat * 0.92
                for (n in chord.indices) {
                    val f = chord[n].toDouble()
                    // Subtle stereo detune for rich width testing
                    val pan = (n.toDouble() / (chord.size - 1)) * 0.6 + 0.2
                    val oscL = sin(twoPi * (f * 0.9992) * t) + 0.22 * sin(twoPi * f * 2.0 * t)
                    val oscR = sin(twoPi * (f * 1.0008) * t) + 0.22 * sin(twoPi * f * 2.0 * t)
                    val voiceGain = 0.055 * env * (if (n == 0) 1.2 else 1.0)
                    l += oscL * voiceGain * (1.2 - pan)
                    r += oscR * voiceGain * (0.2 + pan)
                }

                buf[i * 2] = l.toFloat().coerceIn(-0.9f, 0.9f)
                buf[i * 2 + 1] = r.toFloat().coerceIn(-0.9f, 0.9f)
                sampleIdx++
            }

            if (useNative && nativeHandle != 0L) {
                NativeDspBridge.nativeProcessFloat(nativeHandle, buf, framesPerBlock, channels)
            } else {
                kotlinEngine.processInterleaved(buf, framesPerBlock, channels)
            }

            if (running) {
                val written = audioTrack.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
            }
        }
    }
}
