package com.fable.audio.dsp

import com.fable.audio.audio.dsp.KotlinDspEngine
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.FilterType
import com.fable.audio.domain.models.LimiterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DspEngineTest {

    @Test
    fun `biquad peaking filter is stable and matches target gain at 44_1k and 48k`() {
        listOf(44100f, 48000f).forEach { sr ->
            val bq = KotlinDspEngine.Biquad()
            bq.configure(FilterType.PEAKING, sr, 1000f, 6f, 1.0f)
            assertTrue("Filter must be Jury-stable at $sr Hz", bq.isStable())
            assertEquals(6f, bq.magnitudeDbAt(1000f, sr), 0.15f)
            assertEquals(0f, bq.magnitudeDbAt(60f, sr), 0.25f)
        }
    }

    @Test
    fun `low pass filter strongly attenuates high frequencies`() {
        val bq = KotlinDspEngine.Biquad()
        bq.configure(FilterType.LOW_PASS, 48000f, 1000f, 0f, 0.707f)
        assertTrue(bq.isStable())
        assertTrue(bq.magnitudeDbAt(8000f, 48000f) < -30f)
    }

    @Test
    fun `safety limiter prevents clipping under extreme boost`() {
        val engine = KotlinDspEngine(48000f, 2)
        val extreme = BuiltInPresets.findById("deep_bass").copy(
            preampDb = 12f,
            outputGainDb = 6f,
            limiter = LimiterConfig(enabled = true, ceilingDb = -0.3f)
        )
        engine.updateConfig(extreme, intensity = 1f, bypass = false, immediate = true)

        val frames = 4800
        val buf = FloatArray(frames * 2) { i ->
            val f = i / 2
            (0.9 * sin(2.0 * PI * 62.0 * f / 48000.0)).toFloat()
        }
        engine.processInterleaved(buf, frames, 2)

        val maxAllowed = KotlinDspEngine.dbToLin(-0.3f) + 0.002f
        val peak = buf.maxOf { abs(it) }
        assertTrue("Output peak $peak must stay below ceiling $maxAllowed", peak <= maxAllowed)
        assertTrue("All output samples must be finite", buf.all { it.isFinite() })
        assertTrue("Limiter active flag should be true", engine.metering.limiterActive)
    }

    @Test
    fun `intensity zero preserves original audio closely`() {
        val engine = KotlinDspEngine(48000f, 2)
        val heavy = BuiltInPresets.findById("underwater").copy(preampDb = 8f, outputGainDb = 0f)
        engine.updateConfig(heavy, intensity = 0f, bypass = false, immediate = true)

        val frames = 512
        val dry = FloatArray(frames * 2) { i ->
            (0.25 * sin(2.0 * PI * 440.0 * (i / 2) / 48000.0)).toFloat()
        }
        val wet = dry.copyOf()
        engine.processInterleaved(wet, frames, 2)

        var maxErr = 0f
        for (i in dry.indices) maxErr = maxOf(maxErr, abs(wet[i] - dry[i]))
        assertTrue("Dry signal preservation error too high: $maxErr", maxErr < 0.01f)
    }

    @Test
    fun `smooth preset transition avoids abrupt sample clicks`() {
        val engine = KotlinDspEngine(48000f, 2)
        engine.updateConfig(BuiltInPresets.findById("warm_lofi"), intensity = 0.85f, bypass = false, immediate = true)
        engine.updateConfig(BuiltInPresets.findById("animated_epic"), intensity = 1.0f, bypass = false, transitionMs = 200f, immediate = false)

        var maxDelta = 0f
        var prev = 0f
        for (block in 0 until 40) {
            val frames = 256
            val buf = FloatArray(frames * 2) { i ->
                val f = block * frames + (i / 2)
                (0.35 * sin(2.0 * PI * 440.0 * f / 48000.0)).toFloat()
            }
            engine.processInterleaved(buf, frames, 2)
            for (f in 0 until frames) {
                val cur = buf[f * 2]
                if (block > 0 || f > 0) maxDelta = maxOf(maxDelta, abs(cur - prev))
                prev = cur
            }
        }
        assertTrue("Click detected during transition: maxDelta=$maxDelta", maxDelta < 0.08f)
    }

    @Test
    fun `fft analyzer locates 1kHz sine peak accurately`() {
        val engine = KotlinDspEngine(48000f, 2)
        engine.updateConfig(BuiltInPresets.findById("studio_reference"), intensity = 1f, bypass = true, immediate = true)
        val frames = 2048
        val buf = FloatArray(frames * 2) { i ->
            (0.5 * sin(2.0 * PI * 1000.0 * (i / 2) / 48000.0)).toFloat()
        }
        engine.processInterleaved(buf, frames, 2)

        val bins = FloatArray(64)
        engine.computeSpectrum(bins)
        val peakIdx = bins.indices.maxByOrNull { bins[it] } ?: 0
        assertTrue("FFT peak should be strong (${bins[peakIdx]})", bins[peakIdx] > 0.7f)
        assertTrue("1kHz peak bin ($peakIdx) should land in expected log band", peakIdx in 30..40)
    }
}
