package com.fable.audio.audio.dsp

import com.fable.audio.audio.transitions.PresetInterpolator
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.FilterType
import com.fable.audio.domain.models.MeteringData
import com.fable.audio.domain.models.ReverbMode
import com.fable.audio.domain.models.SaturationMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure Kotlin real-time DSP engine mirroring native/dsp_core exactly.
 *
 * Dual purpose:
 *  1. Runs the exact same mathematical signal chain inside JVM unit tests.
 *  2. Serves as a fully functional fallback inside FableDspAudioProcessor when libfable_dsp.so
 *     is not compiled (e.g. local builds without CMake installed).
 *
 * Also computes analytical frequency-response curves for the EQ screen!
 */
class KotlinDspEngine(
    sampleRateHz: Float = 48000f,
    channels: Int = 2
) {
    private var sampleRate: Float = sampleRateHz.coerceIn(8000f, 192000f)
    private var channelCount: Int = channels.coerceIn(1, 2)

    private val eqFilters = Array(10) { Biquad() }
    private val lowPass = Biquad()
    private val highPass = Biquad()
    private val notch = Biquad()

    private val satWarmthState = FloatArray(2)
    private var sideBassState = 0f
    private var compEnv = 0f
    private var compGrDb = 0f
    private var limiterEnv = 1f
    private var limiterActive = false
    private var currentPreampLin = 1f
    private var currentOutputLin = 1f
    private var corrNum = 0f
    private var corrL2 = 1e-6f
    private var corrR2 = 1e-6f
    private var correlation = 1f

    // Reverb state (preallocated Schroeder combs + allpasses)
    private var combsL = Array(4) { Comb(1) }
    private var combsR = Array(4) { Comb(1) }
    private var allPassL = Array(2) { AllPass(1) }
    private var allPassR = Array(2) { AllPass(1) }

    // Vinyl PRNG state
    private var rng = 0x13572468
    private var vinylHp = 0f

    // Smooth preset transition state
    @Volatile private var pendingPreset: AudioPreset? = null
    @Volatile private var pendingIntensity: Float = 0.85f
    @Volatile private var pendingBypass: Boolean = false
    @Volatile private var pendingTransitionMs: Float = 250f
    @Volatile private var pendingImmediate: Boolean = false
    @Volatile private var hasPending: Boolean = false

    private var startPreset: AudioPreset = BuiltInPresets.findById("studio_reference")
    private var targetPreset: AudioPreset = BuiltInPresets.findById("studio_reference")
    private var activePreset: AudioPreset = BuiltInPresets.findById("studio_reference")
    private var startIntensity = 1f
    private var targetIntensity = 1f
    private var activeIntensity = 1f
    private var activeBypass = false
    private var transitionProgress = 1f
    private var transitionStep = 0.1f

    // Analysis ring buffer
    private val analysisRing = FloatArray(2048)
    @Volatile private var writePos = 0

    // Metering snapshot
    @Volatile var metering: MeteringData = MeteringData()
        private set

    // FFT scratch buffers (UI thread only)
    private val fftWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)

    init {
        prepare(sampleRate, channelCount)
    }

    fun prepare(sampleRateHz: Float, channels: Int) {
        sampleRate = sampleRateHz.coerceIn(8000f, 192000f)
        channelCount = channels.coerceIn(1, 2)
        val scale = sampleRate / 44100f
        val combDelays = intArrayOf(1116, 1277, 1422, 1617)
        val apDelays = intArrayOf(225, 556)
        combsL = Array(4) { i -> Comb((combDelays[i] * scale).toInt().coerceAtLeast(1)) }
        combsR = Array(4) { i -> Comb(((combDelays[i] + 23) * scale).toInt().coerceAtLeast(1)) }
        allPassL = Array(2) { i -> AllPass((apDelays[i] * scale).toInt().coerceAtLeast(1)) }
        allPassR = Array(2) { i -> AllPass(((apDelays[i] + 23) * scale).toInt().coerceAtLeast(1)) }
        reset()
        applyResolved(activePreset, activeIntensity, activeBypass)
    }

    fun reset() {
        eqFilters.forEach { it.reset() }
        lowPass.reset()
        highPass.reset()
        notch.reset()
        satWarmthState.fill(0f)
        sideBassState = 0f
        compEnv = 0f
        compGrDb = 0f
        limiterEnv = 1f
        limiterActive = false
        corrNum = 0f
        corrL2 = 1e-6f
        corrR2 = 1e-6f
        correlation = 1f
        combsL.forEach { it.clear() }
        combsR.forEach { it.clear() }
        allPassL.forEach { it.clear() }
        allPassR.forEach { it.clear() }
        vinylHp = 0f
    }

    fun updateConfig(
        preset: AudioPreset,
        intensity: Float,
        bypass: Boolean,
        transitionMs: Float = 250f,
        immediate: Boolean = false
    ) {
        pendingPreset = preset.validated()
        pendingIntensity = intensity.coerceIn(0f, 1f)
        pendingBypass = bypass
        pendingTransitionMs = transitionMs.coerceIn(50f, 1000f)
        pendingImmediate = immediate
        hasPending = true
    }

    private fun applyResolved(preset: AudioPreset, intensity: Float, bypass: Boolean) {
        activePreset = preset
        activeIntensity = intensity
        activeBypass = bypass
        val inten = if (bypass) 0f else intensity.coerceIn(0f, 1f)

        val eqOn = preset.equalizer.enabled && !bypass && inten > 0.0001f
        for (i in 0 until 10) {
            val band = preset.equalizer.bands.getOrElse(i) { AudioPreset.defaultEqBands()[i] }
            val gain = if (eqOn && band.enabled) band.gainDb * inten else 0f
            eqFilters[i].configure(band.type, sampleRate, band.frequencyHz, gain, band.q)
        }

        if (!bypass && preset.filters.lowPassEnabled && inten > 0.001f) {
            val lpFreq = PresetInterpolator.logLerp(sampleRate * 0.48f, preset.filters.lowPassHz, inten)
            lowPass.configure(FilterType.LOW_PASS, sampleRate, lpFreq, 0f, preset.filters.lowPassQ)
        } else {
            lowPass.bypass()
        }

        if (!bypass && preset.filters.highPassEnabled && inten > 0.001f) {
            val hpFreq = PresetInterpolator.logLerp(16f, preset.filters.highPassHz, inten)
            highPass.configure(FilterType.HIGH_PASS, sampleRate, hpFreq, 0f, preset.filters.highPassQ)
        } else {
            highPass.bypass()
        }

        if (!bypass && preset.filters.notchEnabled && inten > 0.001f) {
            notch.configure(FilterType.NOTCH, sampleRate, preset.filters.notchHz, 0f, preset.filters.notchQ)
        } else {
            notch.bypass()
        }

        val modeBiasFb = when (preset.reverb.mode) {
            ReverbMode.ROOM -> 0f
            ReverbMode.HALL -> 0.12f
            ReverbMode.PLATE -> 0.08f
            ReverbMode.AMBIENT -> 0.18f
        }
        val modeBiasDamp = when (preset.reverb.mode) {
            ReverbMode.ROOM -> 0.15f
            ReverbMode.HALL -> 0.05f
            ReverbMode.PLATE -> -0.10f
            ReverbMode.AMBIENT -> 0.20f
        }
        val fb = (0.68f + preset.reverb.size * 0.22f + modeBiasFb).coerceIn(0.45f, 0.92f)
        val damp = (preset.reverb.damping * 0.65f + modeBiasDamp).coerceIn(0.08f, 0.85f)
        for (i in 0 until 4) {
            combsL[i].feedback = fb; combsL[i].damp1 = damp; combsL[i].damp2 = 1f - damp
            combsR[i].feedback = fb; combsR[i].damp1 = damp; combsR[i].damp2 = 1f - damp
        }
    }

    fun processInterleaved(buffer: FloatArray, numFrames: Int, numChannels: Int) {
        if (numFrames <= 0) return
        val ch = if (numChannels <= 1) 1 else 2

        if (hasPending) {
            val next = pendingPreset
            if (next != null) {
                hasPending = false
                if (pendingImmediate || pendingTransitionMs <= 5f) {
                    startPreset = next
                    targetPreset = next
                    startIntensity = pendingIntensity
                    targetIntensity = pendingIntensity
                    transitionProgress = 1f
                    applyResolved(next, pendingIntensity, pendingBypass)
                } else {
                    startPreset = activePreset
                    targetPreset = next
                    startIntensity = activeIntensity
                    targetIntensity = pendingIntensity
                    transitionProgress = 0f
                    val totalSamples = (pendingTransitionMs * 0.001f * sampleRate).coerceAtLeast(1f)
                    transitionStep = (numFrames / totalSamples).coerceIn(0.01f, 0.5f)
                }
            }
        }

        if (transitionProgress < 1f) {
            transitionProgress = (transitionProgress + transitionStep).coerceAtMost(1f)
            val blended = PresetInterpolator.morph(startPreset, targetPreset, transitionProgress)
            val blendedInten = PresetInterpolator.lerp(
                startIntensity, targetIntensity, PresetInterpolator.smoothStep(transitionProgress)
            )
            applyResolved(blended, blendedInten, pendingBypass)
        }

        val cfg = activePreset
        val inten = if (activeBypass) 0f else activeIntensity.coerceIn(0f, 1f)
        val targetPreampLin = dbToLin(cfg.preampDb * inten)
        val targetOutputLin = dbToLin(cfg.outputGainDb)
        val rampFactor = (3f / numFrames.coerceAtLeast(1)).coerceAtMost(1f)

        val satOn = !activeBypass && cfg.saturation.enabled && cfg.saturation.mode != SaturationMode.OFF && cfg.saturation.mix * inten > 0.001f
        val satDrive = cfg.saturation.drive * inten
        val satWarmth = cfg.saturation.warmth * inten
        val satMix = cfg.saturation.mix * inten
        val warmthAlpha = (1f - exp(-2f * PI.toFloat() * 5500f / sampleRate)).coerceIn(0.05f, 0.95f)

        val stereoWidth = 1f + (cfg.stereo.width - 1f) * inten
        val midGain = dbToLin(cfg.stereo.midGainDb * inten)
        val sideGain = dbToLin(cfg.stereo.sideGainDb * inten)
        val bassAlpha = (1f - exp(-2f * PI.toFloat() * 120f / sampleRate)).coerceIn(0.001f, 0.2f)
        val corrCoeff = (1f - exp(-1f / (sampleRate * 0.12f))).coerceIn(0.0001f, 0.05f)

        val revMix = if (!activeBypass && cfg.reverb.enabled) (cfg.reverb.mix * inten).coerceIn(0f, 0.75f) else 0f
        val compOn = !activeBypass && cfg.compression.enabled && inten > 0.001f
        val compRatio = 1f + (cfg.compression.ratio - 1f) * inten
        val compAtk = 1f - exp(-1f / (sampleRate * cfg.compression.attackMs * 0.001f))
        val compRel = 1f - exp(-1f / (sampleRate * cfg.compression.releaseMs * 0.001f))
        val compMakeup = dbToLin(cfg.compression.makeupGainDb * inten)

        val vinylOn = !activeBypass && cfg.vinyl.enabled && inten > 0.001f
        val vNoise = if (vinylOn) cfg.vinyl.noiseLevel * inten * 0.008f else 0f
        val vCrackle = if (vinylOn) cfg.vinyl.crackleAmount * inten * 0.055f else 0f

        val limEnabled = cfg.limiter.enabled
        val limCeil = dbToLin(cfg.limiter.ceilingDb)
        val limRel = 1f - exp(-1f / (sampleRate * cfg.limiter.releaseMs * 0.001f))

        var inPeak = 0f
        var outPeak = 0f
        var sumSq = 0f
        var wp = writePos

        for (i in 0 until numFrames) {
            currentPreampLin += (targetPreampLin - currentPreampLin) * rampFactor
            currentOutputLin += (targetOutputLin - currentOutputLin) * rampFactor

            var l = sanitize(buffer[i * ch])
            var r = if (ch == 2) sanitize(buffer[i * ch + 1]) else l
            inPeak = max(inPeak, max(abs(l), abs(r)))

            if (!activeBypass) {
                l *= currentPreampLin
                r *= currentPreampLin

                // 10-band EQ
                for (b in 0 until 10) {
                    l = eqFilters[b].process(l, 0)
                    r = eqFilters[b].process(r, 1)
                }

                // Tone filters
                l = highPass.process(l, 0); r = highPass.process(r, 1)
                l = lowPass.process(l, 0); r = lowPass.process(r, 1)
                l = notch.process(l, 0); r = notch.process(r, 1)

                // Saturation
                if (satOn) {
                    val wl = shapeSat(l, cfg.saturation.mode, satDrive)
                    val wr = shapeSat(r, cfg.saturation.mode, satDrive)
                    satWarmthState[0] += warmthAlpha * (wl - satWarmthState[0])
                    satWarmthState[1] += warmthAlpha * (wr - satWarmthState[1])
                    val fl = wl * (1f - satWarmth * 0.45f) + satWarmthState[0] * (satWarmth * 0.45f)
                    val fr = wr * (1f - satWarmth * 0.45f) + satWarmthState[1] * (satWarmth * 0.45f)
                    l = sanitize(l * (1f - satMix) + fl * satMix)
                    r = sanitize(r * (1f - satMix) + fr * satMix)
                }

                // Stereo M/S processing
                if (cfg.stereo.enabled) {
                    val mid = 0.5f * (l + r) * midGain
                    var side = 0.5f * (l - r) * sideGain * stereoWidth
                    if (cfg.stereo.monoCompatBass) {
                        sideBassState += bassAlpha * (side - sideBassState)
                        side -= sideBassState
                    }
                    l = sanitize(mid + side)
                    r = sanitize(mid - side)
                }

                // Stereo correlation meter
                corrNum += corrCoeff * ((l * r) - corrNum)
                corrL2 += corrCoeff * ((l * l) - corrL2)
                corrR2 += corrCoeff * ((r * r) - corrR2)
                correlation = (corrNum / sqrt((corrL2 * corrR2).coerceAtLeast(1e-12f))).coerceIn(-1f, 1f)

                // Reverb
                if (revMix > 0.001f) {
                    val revIn = (l + r) * 0.015f
                    var rl = 0f; var rr = 0f
                    for (c in 0 until 4) {
                        rl += combsL[c].process(revIn)
                        rr += combsR[c].process(revIn)
                    }
                    for (a in 0 until 2) {
                        rl = allPassL[a].process(rl)
                        rr = allPassR[a].process(rr)
                    }
                    val dryGain = 1f - revMix * 0.35f
                    l = sanitize(l * dryGain + rl * revMix)
                    r = sanitize(r * dryGain + rr * revMix)
                }

                // Compressor
                if (compOn && compRatio > 1.001f) {
                    val peak = max(abs(l), abs(r))
                    compEnv += (if (peak > compEnv) compAtk else compRel) * (peak - compEnv)
                    val over = linToDb(compEnv) - cfg.compression.thresholdDb
                    val knee = 3f
                    val gr = when {
                        over > knee * 0.5f -> over * (1f - 1f / compRatio)
                        over > -knee * 0.5f -> {
                            val t = over + knee * 0.5f
                            (1f - 1f / compRatio) * (t * t) / (2f * knee)
                        }
                        else -> 0f
                    }
                    compGrDb = gr
                    val gain = dbToLin(-gr) * compMakeup
                    l = sanitize(l * gain)
                    r = sanitize(r * gain)
                } else {
                    compGrDb = 0f
                }

                // Vinyl texture
                if (vinylOn) {
                    val white = nextNoise()
                    vinylHp = white - 0.92f * vinylHp
                    val crackle = if (white > 0.9992f) (white - 0.9992f) * 240f * vCrackle else 0f
                    val tex = vinylHp * vNoise + crackle
                    l += tex
                    r += tex * 0.95f
                }
            }

            l *= currentOutputLin
            r *= currentOutputLin

            // Final Safety Limiter
            if (limEnabled) {
                val peak = max(abs(l), abs(r))
                val targetGain = if (peak > limCeil && peak > 1e-6f) limCeil / peak else 1f
                if (targetGain < limiterEnv) limiterEnv = targetGain
                else limiterEnv += limRel * (targetGain - limiterEnv)
                l = (sanitize(l * limiterEnv)).coerceIn(-limCeil, limCeil)
                r = (sanitize(r * limiterEnv)).coerceIn(-limCeil, limCeil)
                limiterActive = limiterEnv < 0.995f
            } else {
                limiterActive = false
            }

            buffer[i * ch] = l
            if (ch == 2) buffer[i * ch + 1] = r

            val mono = 0.5f * (l + r)
            outPeak = max(outPeak, max(abs(l), abs(r)))
            sumSq += mono * mono
            analysisRing[wp] = mono
            wp = (wp + 1) and (analysisRing.size - 1)
        }

        writePos = wp
        metering = MeteringData(
            inputPeakDb = linToDb(inPeak),
            outputPeakDb = linToDb(outPeak),
            outputRmsDb = linToDb(sqrt(sumSq / numFrames)),
            gainReductionDb = compGrDb,
            stereoCorrelation = correlation,
            limiterActive = limiterActive
        )
    }

    fun copyWaveform(out: FloatArray) {
        val end = writePos
        val n = min(out.size, analysisRing.size)
        var start = end - n
        if (start < 0) start += analysisRing.size
        for (i in 0 until n) {
            out[i] = analysisRing[(start + i) and (analysisRing.size - 1)]
        }
    }

    fun computeSpectrum(outBins: FloatArray) {
        val n = FFT_SIZE
        val end = writePos
        var start = end - n
        if (start < 0) start += analysisRing.size
        for (i in 0 until n) {
            fftReal[i] = analysisRing[(start + i) and (analysisRing.size - 1)] * fftWindow[i]
            fftImag[i] = 0f
        }

        // Bit-reversal
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = fftReal[i]; fftReal[i] = fftReal[j]; fftReal[j] = tr
                val ti = fftImag[i]; fftImag[i] = fftImag[j]; fftImag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = (-2.0 * PI / len).toFloat()
            val wLenR = cos(angle)
            val wLenI = sin(angle)
            var i = 0
            while (i < n) {
                var wR = 1f; var wI = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uR = fftReal[i + k]
                    val uI = fftImag[i + k]
                    val vR = fftReal[i + k + half] * wR - fftImag[i + k + half] * wI
                    val vI = fftReal[i + k + half] * wI + fftImag[i + k + half] * wR
                    fftReal[i + k] = uR + vR
                    fftImag[i + k] = uI + vI
                    fftReal[i + k + half] = uR - vR
                    fftImag[i + k + half] = uI - vI
                    val nextR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextR
                }
                i += len
            }
            len = len shl 1
        }

        val fMin = 25f
        val fMax = min(18000f, sampleRate * 0.48f)
        val logRatio = ln(fMax / fMin)
        val normScale = 2f / n
        val numBins = outBins.size
        for (b in 0 until numBins) {
            val f0 = fMin * exp(logRatio * b / numBins)
            val f1 = fMin * exp(logRatio * (b + 1) / numBins)
            val bin0 = floor(f0 * n / sampleRate).toInt().coerceIn(1, n / 2 - 1)
            val bin1 = ceil(f1 * n / sampleRate).toInt().coerceIn(bin0 + 1, n / 2)
            var maxMag = 0f
            for (k in bin0 until bin1) {
                val mag = sqrt(fftReal[k] * fftReal[k] + fftImag[k] * fftImag[k]) * normScale
                if (mag > maxMag) maxMag = mag
            }
            outBins[b] = ((linToDb(maxMag) + 66f) / 63f).coerceIn(0f, 1f)
        }
    }

    private fun shapeSat(x: Float, mode: SaturationMode, drive: Float): Float {
        val k = 1f + drive * 5f
        return when (mode) {
            SaturationMode.TAPE -> {
                val norm = tanh(k.toDouble()).toFloat()
                if (norm > 1e-4f) tanh((x * k).toDouble()).toFloat() / norm else x
            }
            SaturationMode.TUBE -> {
                val shifted = x + 0.08f * drive * x * x
                val norm = tanh((k * 0.9f).toDouble()).toFloat()
                if (norm > 1e-4f) tanh((shifted * k * 0.9f).toDouble()).toFloat() / norm else x
            }
            SaturationMode.SOFT_CLIP -> {
                val d = x * (1f + drive * 2.5f)
                d / (1f + abs(d))
            }
            SaturationMode.OFF -> x
        }
    }

    private fun nextNoise(): Float {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return ((x and 0x00FFFFFF).toFloat() / 0x00800000.toFloat()) - 1f
    }

    class Biquad {
        private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
        private var a1 = 0f; private var a2 = 0f
        private val z1 = FloatArray(2)
        private val z2 = FloatArray(2)
        private var bypassed = true

        fun reset() { z1.fill(0f); z2.fill(0f) }

        fun bypass() {
            b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
            bypassed = true
        }

        fun configure(type: FilterType, sampleRate: Float, frequencyHz: Float, gainDb: Float, q: Float) {
            val sr = sampleRate.coerceIn(8000f, 192000f)
            val freq = frequencyHz.coerceIn(15f, sr * 0.495f)
            val safeQ = q.coerceIn(0.1f, 18f)
            val g = gainDb.coerceIn(-18f, 18f)
            if ((type == FilterType.PEAKING || type == FilterType.LOW_SHELF || type == FilterType.HIGH_SHELF) && abs(g) < 0.02f) {
                bypass()
                return
            }
            val w = 2f * PI.toFloat() * freq / sr
            val sinW = sin(w)
            val cosW = cos(w)
            val alpha = sinW / (2f * safeQ)
            val a = 10f.pow(g / 40f)
            val sqrtA = sqrt(a)
            val twoSqrtAA = 2f * sqrtA * alpha

            val tb0: Float; val tb1: Float; val tb2: Float
            val ta0: Float; val ta1: Float; val ta2: Float
            when (type) {
                FilterType.PEAKING -> {
                    tb0 = 1f + alpha * a; tb1 = -2f * cosW; tb2 = 1f - alpha * a
                    ta0 = 1f + alpha / a; ta1 = -2f * cosW; ta2 = 1f - alpha / a
                }
                FilterType.LOW_SHELF -> {
                    tb0 = a * ((a + 1f) - (a - 1f) * cosW + twoSqrtAA)
                    tb1 = 2f * a * ((a - 1f) - (a + 1f) * cosW)
                    tb2 = a * ((a + 1f) - (a - 1f) * cosW - twoSqrtAA)
                    ta0 = (a + 1f) + (a - 1f) * cosW + twoSqrtAA
                    ta1 = -2f * ((a - 1f) + (a + 1f) * cosW)
                    ta2 = (a + 1f) + (a - 1f) * cosW - twoSqrtAA
                }
                FilterType.HIGH_SHELF -> {
                    tb0 = a * ((a + 1f) + (a - 1f) * cosW + twoSqrtAA)
                    tb1 = -2f * a * ((a - 1f) + (a + 1f) * cosW)
                    tb2 = a * ((a + 1f) + (a - 1f) * cosW - twoSqrtAA)
                    ta0 = (a + 1f) - (a - 1f) * cosW + twoSqrtAA
                    ta1 = 2f * ((a - 1f) - (a + 1f) * cosW)
                    ta2 = (a + 1f) - (a - 1f) * cosW - twoSqrtAA
                }
                FilterType.LOW_PASS -> {
                    tb0 = (1f - cosW) * 0.5f; tb1 = 1f - cosW; tb2 = (1f - cosW) * 0.5f
                    ta0 = 1f + alpha; ta1 = -2f * cosW; ta2 = 1f - alpha
                }
                FilterType.HIGH_PASS -> {
                    tb0 = (1f + cosW) * 0.5f; tb1 = -(1f + cosW); tb2 = (1f + cosW) * 0.5f
                    ta0 = 1f + alpha; ta1 = -2f * cosW; ta2 = 1f - alpha
                }
                FilterType.BAND_PASS -> {
                    tb0 = alpha; tb1 = 0f; tb2 = -alpha
                    ta0 = 1f + alpha; ta1 = -2f * cosW; ta2 = 1f - alpha
                }
                FilterType.NOTCH -> {
                    tb0 = 1f; tb1 = -2f * cosW; tb2 = 1f
                    ta0 = 1f + alpha; ta1 = -2f * cosW; ta2 = 1f - alpha
                }
            }
            if (abs(ta0) < 1e-9f) { bypass(); return }
            val inv = 1f / ta0
            b0 = tb0 * inv; b1 = tb1 * inv; b2 = tb2 * inv
            a1 = ta1 * inv; a2 = ta2 * inv
            bypassed = !isStable()
        }

        fun process(x: Float, ch: Int): Float {
            if (bypassed) return x
            val y = b0 * x + z1[ch]
            z1[ch] = b1 * x - a1 * y + z2[ch]
            z2[ch] = b2 * x - a2 * y
            return sanitize(y)
        }

        fun magnitudeDbAt(freqHz: Float, sr: Float): Float {
            if (bypassed) return 0f
            val w = 2f * PI.toFloat() * freqHz.coerceIn(1f, sr * 0.499f) / sr
            val cw = cos(w); val c2w = cos(2f * w)
            val sw = sin(w); val s2w = sin(2f * w)
            val numR = b0 + b1 * cw + b2 * c2w
            val numI = -(b1 * sw + b2 * s2w)
            val denR = 1f + a1 * cw + a2 * c2w
            val denI = -(a1 * sw + a2 * s2w)
            val mag = sqrt((numR * numR + numI * numI) / (denR * denR + denI * denI).coerceAtLeast(1e-12f))
            return linToDb(mag)
        }

        fun isStable(): Boolean = b0.isFinite() && a1.isFinite() && a2.isFinite() &&
            abs(a2) < 0.99999f && abs(a1) < (1f + a2)
    }

    private class Comb(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(1))
        private var idx = 0
        private var store = 0f
        var feedback = 0.5f; var damp1 = 0.2f; var damp2 = 0.8f
        fun clear() { buf.fill(0f); idx = 0; store = 0f }
        fun process(input: Float): Float {
            val out = buf[idx]
            store = out * damp2 + store * damp1
            buf[idx] = sanitize(input + store * feedback)
            if (++idx >= buf.size) idx = 0
            return out
        }
    }

    private class AllPass(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(1))
        private var idx = 0
        fun clear() { buf.fill(0f); idx = 0 }
        fun process(input: Float): Float {
            val bo = buf[idx]
            val out = -input + bo
            buf[idx] = sanitize(input + bo * 0.5f)
            if (++idx >= buf.size) idx = 0
            return out
        }
    }

    companion object {
        const val FFT_SIZE = 1024

        fun dbToLin(db: Float): Float = 10f.pow(db * 0.05f)
        fun linToDb(lin: Float): Float = 20f * log10(lin.coerceAtLeast(1e-6f))
        fun sanitize(s: Float): Float = when {
            !s.isFinite() -> 0f
            abs(s) < 1e-20f -> 0f
            else -> s.coerceIn(-8f, 8f)
        }

        /** Computes exact analytical EQ frequency-response curve (in dB) for UI plotting. */
        fun computeEqCurveDb(
            preset: AudioPreset,
            intensity: Float,
            frequenciesHz: FloatArray,
            sampleRate: Float = 48000f
        ): FloatArray {
            val inten = intensity.coerceIn(0f, 1f)
            val result = FloatArray(frequenciesHz.size)
            val biquads = preset.equalizer.bands.map { band ->
                Biquad().apply {
                    val g = if (preset.equalizer.enabled && band.enabled) band.gainDb * inten else 0f
                    configure(band.type, sampleRate, band.frequencyHz, g, band.q)
                }
            }
            val lp = Biquad().apply {
                if (preset.filters.lowPassEnabled && inten > 0.001f) {
                    val lpF = PresetInterpolator.logLerp(sampleRate * 0.48f, preset.filters.lowPassHz, inten)
                    configure(FilterType.LOW_PASS, sampleRate, lpF, 0f, preset.filters.lowPassQ)
                }
            }
            val hp = Biquad().apply {
                if (preset.filters.highPassEnabled && inten > 0.001f) {
                    val hpF = PresetInterpolator.logLerp(16f, preset.filters.highPassHz, inten)
                    configure(FilterType.HIGH_PASS, sampleRate, hpF, 0f, preset.filters.highPassQ)
                }
            }
            for (i in frequenciesHz.indices) {
                var db = 0f
                val f = frequenciesHz[i]
                for (bq in biquads) db += bq.magnitudeDbAt(f, sampleRate)
                db += lp.magnitudeDbAt(f, sampleRate)
                db += hp.magnitudeDbAt(f, sampleRate)
                result[i] = db.coerceIn(-16f, 16f)
            }
            return result
        }
    }
}
