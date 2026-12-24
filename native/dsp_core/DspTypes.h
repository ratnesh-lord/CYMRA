#pragma once

#include <cstdint>
#include <array>
#include <cmath>
#include <algorithm>

namespace fable::dsp {

constexpr int kMaxEqBands = 10;
constexpr int kMaxChannels = 2;
constexpr float kMinSampleRate = 8000.0f;
constexpr float kMaxSampleRate = 192000.0f;
constexpr float kPi = 3.14159265358979323846f;
constexpr float kTwoPi = 6.28318530717958647692f;

inline float dbToLinear(float db) {
    return std::pow(10.0f, db * 0.05f);
}

inline float linearToDb(float lin) {
    const float safe = std::max(lin, 1e-6f);
    return 20.0f * std::log10(safe);
}

inline float clampf(float v, float lo, float hi) {
    return std::max(lo, std::min(hi, v));
}

inline float sanitizeSample(float s) {
    if (!std::isfinite(s)) return 0.0f;
    // Denormal protection
    if (std::abs(s) < 1e-20f) return 0.0f;
    return clampf(s, -8.0f, 8.0f);
}

enum class FilterType : int {
    Peaking = 0,
    LowShelf = 1,
    HighShelf = 2,
    LowPass = 3,
    HighPass = 4,
    BandPass = 5,
    Notch = 6
};

enum class SaturationMode : int {
    Off = 0,
    Tape = 1,
    Tube = 2,
    SoftClip = 3
};

enum class ReverbMode : int {
    Room = 0,
    Hall = 1,
    Plate = 2,
    Ambient = 3
};

struct EqBandParams {
    float frequencyHz = 1000.0f;
    float gainDb = 0.0f;
    float q = 1.0f;
    FilterType type = FilterType::Peaking;
    bool enabled = true;
};

struct ToneFilterParams {
    bool lowPassEnabled = false;
    float lowPassHz = 18000.0f;
    float lowPassQ = 0.707f;
    bool highPassEnabled = false;
    float highPassHz = 25.0f;
    float highPassQ = 0.707f;
    bool notchEnabled = false;
    float notchHz = 60.0f;
    float notchQ = 4.0f;
    bool bandPassEnabled = false;
    float bandPassHz = 1000.0f;
    float bandPassQ = 1.0f;
};

struct SaturationParams {
    bool enabled = false;
    SaturationMode mode = SaturationMode::Tape;
    float drive = 0.0f;     // 0.0 .. 1.0
    float warmth = 0.0f;    // 0.0 .. 1.0
    float mix = 0.0f;       // 0.0 .. 1.0
};

struct StereoParams {
    bool enabled = true;
    float width = 1.0f;     // 0.0 (mono) .. 2.0 (wide)
    float midGainDb = 0.0f;
    float sideGainDb = 0.0f;
    bool monoCompatBass = true; // Keep sub-120 Hz mono-safe
};

struct ReverbParams {
    bool enabled = false;
    ReverbMode mode = ReverbMode::Room;
    float size = 0.45f;     // 0.0 .. 1.0
    float damping = 0.5f;   // 0.0 .. 1.0
    float mix = 0.0f;       // 0.0 .. 1.0
};

struct CompressorParams {
    bool enabled = false;
    float thresholdDb = -18.0f;
    float ratio = 2.0f;     // 1.0 .. 12.0
    float attackMs = 20.0f;
    float releaseMs = 150.0f;
    float makeupGainDb = 0.0f;
};

struct VinylParams {
    bool enabled = false;
    float noiseLevel = 0.0f;    // 0.0 .. 1.0
    float crackleAmount = 0.0f; // 0.0 .. 1.0
};

struct LimiterParams {
    bool enabled = true;
    float ceilingDb = -0.3f;    // -6.0 .. 0.0 dBFS
    float releaseMs = 60.0f;
};

struct DspConfig {
    bool bypass = false;
    float intensity = 1.0f;          // 0.0 .. 1.0 global preset intensity
    float preampDb = 0.0f;           // -12.0 .. +12.0
    float outputGainDb = 0.0f;       // -12.0 .. +6.0
    float transitionMs = 250.0f;     // 150 .. 500 ms smooth morphing
    bool eqEnabled = true;
    std::array<EqBandParams, kMaxEqBands> eqBands{};
    ToneFilterParams filters{};
    SaturationParams saturation{};
    StereoParams stereo{};
    ReverbParams reverb{};
    CompressorParams compressor{};
    VinylParams vinyl{};
    LimiterParams limiter{};
};

struct MeteringSnapshot {
    float inputPeakDb = -96.0f;
    float outputPeakDb = -96.0f;
    float outputRmsDb = -96.0f;
    float gainReductionDb = 0.0f;
    float stereoCorrelation = 1.0f;
    bool limiterActive = false;
};

} // namespace fable::dsp
