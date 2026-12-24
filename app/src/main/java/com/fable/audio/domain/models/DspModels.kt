package com.fable.audio.domain.models

enum class AudioQualityMode(val label: String, val description: String) {
    HIGH_QUALITY("High Quality", "Full 10-band DSP, reverb, saturation & 60 FPS FFT"),
    BATTERY_EFFICIENT("Battery Saver", "Lightweight EQ & limiter, 24 FPS visualizer")
}

enum class LatencyMode(val label: String, val bufferHintMs: Int) {
    LOW_LATENCY("Low Latency", 20),
    BALANCED("Balanced", 60),
    STABLE("Power Safe", 120)
}

enum class VisualizerMode(val label: String) {
    SPECTRUM_BARS("Spectrum"),
    CIRCULAR("Circular"),
    WAVEFORM("Waveform"),
    NEON_PULSE("Neon Pulse"),
    CINEMATIC("Cinematic")
}

enum class OutputDeviceType(val label: String) {
    PHONE_SPEAKER("Phone Speakers"),
    BLUETOOTH("Bluetooth Audio"),
    USB_AUDIO("USB-C DAC / Wired"),
    UNKNOWN("Audio Output")
}

data class MeteringData(
    val inputPeakDb: Float = -96f,
    val outputPeakDb: Float = -96f,
    val outputRmsDb: Float = -96f,
    val gainReductionDb: Float = 0f,
    val stereoCorrelation: Float = 1f,
    val limiterActive: Boolean = false
)

data class VisualizerSnapshot(
    val spectrumBins: FloatArray = FloatArray(64),
    val waveform: FloatArray = FloatArray(128),
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val trebleEnergy: Float = 0f,
    val metering: MeteringData = MeteringData(),
    val isRealAudioData: Boolean = false
) {
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}

data class DeviceAudioInfo(
    val modelName: String = "",
    val androidVersion: String = "",
    val nativeSampleRateHz: Int = 48000,
    val framesPerBuffer: Int = 256,
    val hasDynamicsProcessing: Boolean = true,
    val hasEqualizerApi: Boolean = true,
    val equalizerBandCount: Int = 0,
    val outputDeviceType: OutputDeviceType = OutputDeviceType.PHONE_SPEAKER,
    val outputDeviceName: String = "Nothing Phone Speakers",
    val nativeDspLoaded: Boolean = false
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val lastPresetId: String = "animated_epic",
    val defaultPresetId: String = "animated_epic",
    val globalIntensity: Float = 0.85f,
    val transitionDurationMs: Float = 250f,
    val processingEnabled: Boolean = true,
    val qualityMode: AudioQualityMode = AudioQualityMode.HIGH_QUALITY,
    val latencyMode: LatencyMode = LatencyMode.BALANCED,
    val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM_BARS,
    val reducedMotion: Boolean = false,
    val devicePresetMap: Map<String, String> = emptyMap()
)
