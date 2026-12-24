package com.fable.audio.audio.sources

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import com.fable.audio.audio.dsp.NativeDspBridge
import com.fable.audio.domain.models.AudioSourceInfo
import com.fable.audio.domain.models.DeviceAudioInfo
import com.fable.audio.domain.models.OutputDeviceType
import com.fable.audio.domain.models.ProcessingSupportLevel
import com.fable.audio.domain.models.SourceType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Evaluates legal and technical processing capabilities honestly.
 * NEVER fakes processing on DRM-protected or closed third-party streaming apps.
 */
@Singleton
class AudioSourceCompatibilityManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun getCompatibilityMatrix(): List<AudioSourceInfo> = listOf(
        AudioSourceInfo(
            type = SourceType.LOCAL_FILE,
            displayName = "CYMRA Local Player",
            supportLevel = ProcessingSupportLevel.FULL_NATIVE_DSP,
            explanation = "Plays MP3, FLAC, WAV, AAC, and OGG files from your Nothing Phone (2a) through CYMRA's complete real-time DSP engine.",
            officialApiNotes = "AndroidX Media3 ExoPlayer + custom AudioProcessor + C++17 libfable_dsp.so.",
            drmRestricted = false
        ),
        AudioSourceInfo(
            type = SourceType.TEST_GENERATOR,
            displayName = "Built-in Sound Demo",
            supportLevel = ProcessingSupportLevel.FULL_NATIVE_DSP,
            explanation = "Synthesizes a lush stereo harmonic chord loop in real time so you can audition every preset immediately without importing files.",
            officialApiNotes = "AudioTrack PCM Float 48 kHz processed in-place by CYMRA DSP.",
            drmRestricted = false
        ),
        AudioSourceInfo(
            type = SourceType.IMPORTED_AUDIO,
            displayName = "Imported User Audio",
            supportLevel = ProcessingSupportLevel.FULL_NATIVE_DSP,
            explanation = "Files chosen via Android's document picker (SAF) run through the full 10-band EQ, saturation, reverb, stereo, and limiter chain.",
            officialApiNotes = "Storage Access Framework + Media3 AudioProcessor.",
            drmRestricted = false
        ),
        AudioSourceInfo(
            type = SourceType.EXTERNAL_COMPATIBLE_SESSION,
            displayName = "Compatible Audio Sessions (e.g. VLC)",
            supportLevel = ProcessingSupportLevel.SESSION_EFFECTS_ONLY,
            explanation = "Apps that broadcast ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION can receive DynamicsProcessing / Equalizer effects when permitted by the device.",
            officialApiNotes = "Android android.media.audiofx.DynamicsProcessing / Equalizer (session-bound; device-dependent).",
            drmRestricted = false,
            fallbackRecommendation = "For full CYMRA effects (saturation, reverb, vinyl texture, transitions), play local audio inside CYMRA."
        ),
        AudioSourceInfo(
            type = SourceType.SPOTIFY,
            displayName = "Spotify",
            packageName = "com.spotify.music",
            supportLevel = ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED,
            explanation = "Audio playback can be detected via optional Notification Access, but Spotify does not expose raw PCM audio for third-party DSP processing.",
            officialApiNotes = "Spotify Web API / App Remote offer metadata and playback control only — no raw audio stream access.",
            drmRestricted = true,
            fallbackRecommendation = "Use CYMRA Local Player for full DSP processing, or use Spotify's built-in equalizer."
        ),
        AudioSourceInfo(
            type = SourceType.APPLE_MUSIC,
            displayName = "Apple Music",
            packageName = "com.apple.android.music",
            supportLevel = ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED,
            explanation = "Apple Music streams are DRM-protected and use a closed playback pipeline. Third-party apps cannot process its raw audio legally.",
            officialApiNotes = "MusicKit provides catalog and playback control only; decoded audio buffers are unavailable.",
            drmRestricted = true,
            fallbackRecommendation = "Play owned local files in CYMRA Local Player for full enhancement."
        ),
        AudioSourceInfo(
            type = SourceType.AMAZON_MUSIC,
            displayName = "Amazon Music",
            packageName = "com.amazon.mp3",
            supportLevel = ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED,
            explanation = "Amazon Music does not provide a public raw-audio processing API and protects streams with DRM.",
            officialApiNotes = "No public AudioEffect session export or raw PCM API on Android.",
            drmRestricted = true,
            fallbackRecommendation = "Play owned audio files inside CYMRA Local Player."
        ),
        AudioSourceInfo(
            type = SourceType.YOUTUBE_MUSIC,
            displayName = "YouTube Music",
            packageName = "com.google.android.apps.youtube.music",
            supportLevel = ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED,
            explanation = "Playback can be detected when Notification Access is enabled, but direct full-chain DSP processing is not guaranteed or exposed.",
            officialApiNotes = "Playback capture policies and native renderers restrict third-party processing.",
            drmRestricted = true,
            fallbackRecommendation = "Use CYMRA Local Player for guaranteed, seamless DSP processing."
        )
    )

    fun evaluateExternalPackage(packageName: String, title: String?, artist: String?, isPlaying: Boolean): AudioSourceInfo {
        val known = getCompatibilityMatrix().firstOrNull { it.packageName == packageName }
        if (known != null) {
            return known.copy(trackTitle = title, artistName = artist, isPlaying = isPlaying)
        }
        return AudioSourceInfo(
            type = SourceType.OTHER_APP,
            displayName = packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() },
            packageName = packageName,
            trackTitle = title,
            artistName = artist,
            isPlaying = isPlaying,
            supportLevel = ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED,
            explanation = "Audio playback detected. Direct equalizer processing is unavailable for this source unless it exports a compatible audio session.",
            officialApiNotes = "Android restricts universal audio interception and global session 0 effects.",
            drmRestricted = false,
            fallbackRecommendation = "Switch to CYMRA Local Player or Built-in Sound Demo for full DSP processing."
        )
    }

    fun detectDeviceAudioInfo(): DeviceAudioInfo {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val sr = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val fpb = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256

        val descriptors = AudioEffect.queryEffects() ?: emptyArray()
        val hasDp = descriptors.any { it.type == DynamicsProcessing.EFFECT_TYPE_DYNAMICS_PROCESSING }
        val hasEq = descriptors.any { it.type == Equalizer.EFFECT_TYPE_EQUALIZER }

        var eqBands = 0
        if (hasEq) {
            runCatching {
                val eq = Equalizer(0, 0)
                eqBands = eq.numberOfBands.toInt()
                eq.release()
            }
        }

        val (outType, outName) = detectCurrentOutputDevice(audioManager)
        return DeviceAudioInfo(
            modelName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            nativeSampleRateHz = sr,
            framesPerBuffer = fpb,
            hasDynamicsProcessing = hasDp,
            hasEqualizerApi = hasEq,
            equalizerBandCount = eqBands,
            outputDeviceType = outType,
            outputDeviceName = outName,
            nativeDspLoaded = NativeDspBridge.isAvailable
        )
    }

    fun detectCurrentOutputDevice(audioManager: AudioManager): Pair<OutputDeviceType, String> {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bt != null) {
            val name = bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Headphones"
            return OutputDeviceType.BLUETOOTH to name
        }

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        if (usb != null) {
            val name = usb.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB-C / Wired Audio"
            return OutputDeviceType.USB_AUDIO to name
        }

        val spk = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val spkName = spk?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: "${Build.MODEL} Stereo Speakers"
        return OutputDeviceType.PHONE_SPEAKER to spkName
    }
}
