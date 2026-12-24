package com.fable.audio.audio.engine

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.util.Log
import com.fable.audio.domain.models.AudioEngineResult
import com.fable.audio.domain.models.AudioPreset

/**
 * Android AudioEffect API wrapper for compatible external audio sessions ONLY.
 * Safely degrades when a device or session rejects DynamicsProcessing/Equalizer.
 */
class AndroidAudioEffectEngine {
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var attachedSessionId: Int = -1

    fun attachToSession(sessionId: Int): AudioEngineResult {
        if (sessionId <= 0) {
            return AudioEngineResult.Unavailable("No valid external audio session ID available.")
        }
        release()
        attachedSessionId = sessionId

        return runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 10,
                false, 0,
                false, 0,
                true
            ).build()
            dynamicsProcessing = DynamicsProcessing(0, sessionId, config).apply { enabled = true }
            AudioEngineResult.Success("DynamicsProcessing attached to session $sessionId")
        }.getOrElse { dpErr ->
            Log.w(TAG, "DynamicsProcessing unavailable, falling back to Equalizer", dpErr)
            runCatching {
                legacyEqualizer = Equalizer(0, sessionId).apply { enabled = true }
                AudioEngineResult.Success("Legacy Equalizer attached to session $sessionId")
            }.getOrElse { eqErr ->
                release()
                AudioEngineResult.Error("Audio effects unavailable for this session.", eqErr)
            }
        }
    }

    fun applyPreset(preset: AudioPreset, intensity: Float, enabled: Boolean): AudioEngineResult {
        val inten = if (enabled) intensity.coerceIn(0f, 1f) else 0f
        val dp = dynamicsProcessing
        if (dp != null) {
            return runCatching {
                dp.enabled = enabled
                dp.setInputGainAllChannelsTo(preset.preampDb * inten)
                preset.equalizer.bands.take(10).forEachIndexed { idx, band ->
                    dp.setPreEqBandAllChannelsTo(
                        idx,
                        DynamicsProcessing.EqBand(true, band.frequencyHz, band.gainDb * inten)
                    )
                }
                AudioEngineResult.Success()
            }.getOrElse { AudioEngineResult.Error("Failed updating DynamicsProcessing", it) }
        }

        val eq = legacyEqualizer ?: return AudioEngineResult.Unavailable("No active effect session.")
        return runCatching {
            eq.enabled = enabled
            val range = eq.bandLevelRange
            val count = eq.numberOfBands.toInt()
            for (i in 0 until count) {
                val mapped = (i * preset.equalizer.bands.size / count).coerceIn(0, preset.equalizer.bands.lastIndex)
                val targetMb = (preset.equalizer.bands[mapped].gainDb * inten * 100f).toInt()
                    .coerceIn(range[0].toInt(), range[1].toInt())
                eq.setBandLevel(i.toShort(), targetMb.toShort())
            }
            AudioEngineResult.Success()
        }.getOrElse { AudioEngineResult.Error("Failed updating Equalizer", it) }
    }

    fun release() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        attachedSessionId = -1
    }

    companion object {
        private const val TAG = "AndroidAudioEffectEng"
    }
}
