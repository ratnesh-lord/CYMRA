#pragma once

#include "DspTypes.h"
#include "equalizer/ParametricEq.h"
#include "biquad/BiquadFilter.h"
#include "saturation/Saturation.h"
#include "stereo/StereoProcessor.h"
#include "reverb/ReverbProcessor.h"
#include "compressor/Compressor.h"
#include "limiter/Limiter.h"
#include "analyzer/FftAnalyzer.h"
#include <atomic>

namespace fable::dsp {

/**
 * Lock-free, allocation-free modular real-time DSP engine.
 *
 * Signal chain:
 *   Input -> Validation -> Pre-Gain -> 10-band Parametric EQ
 *   -> Tone Filters (HP / LP / Band / Notch) -> Saturation
 *   -> Stereo Processing (M/S + mono-safe bass) -> Reverb
 *   -> Compression -> Vinyl Texture -> Safety Limiter -> Output Gain
 *
 * Preset transitions use smooth parameter interpolation (150-500 ms configurable)
 * to eliminate clicks, pops, and abrupt gain jumps without restarting playback.
 */
class DspEngine {
public:
    static constexpr int kAnalysisBufferSize = 2048;

    DspEngine();
    void prepare(float sampleRate, int channels);
    void reset();

    // Thread-safe config update from UI/control thread (uses atomic snapshot swap).
    void setConfig(const DspConfig& config, bool immediate = false);

    // Real-time audio callback (no allocations, no locks, no I/O).
    void processInterleaved(float* buffer, int numFrames, int numChannels);

    // Read-only snapshots for visualization & meters (called from UI thread).
    MeteringSnapshot getMetering() const;
    int copyAnalysisSamples(float* outMono, int maxCount) const;
    void computeSpectrum(float* outBins, int numBins);
    float combinedEqMagnitudeDbAt(float frequencyHz) const;

    float sampleRate() const { return sampleRate_; }

private:
    static DspConfig interpolateConfig(const DspConfig& a, const DspConfig& b, float t);
    void applyResolvedConfig(const DspConfig& cfg);
    float nextNoise();
    float nextCrackle();

    float sampleRate_ = 48000.0f;
    int channels_ = 2;

    // Double-buffered lock-free config mailbox
    DspConfig pendingConfig_{};
    std::atomic<bool> hasPendingConfig_{false};
    std::atomic<bool> pendingImmediate_{false};
    std::atomic<uint32_t> configSpin_{0}; // lightweight non-blocking writer sequence check

    DspConfig startConfig_{};
    DspConfig targetConfig_{};
    DspConfig activeConfig_{};
    float transitionProgress_ = 1.0f;
    float transitionStepPerBlock_ = 0.1f;

    float currentPreampLin_ = 1.0f;
    float currentOutputLin_ = 1.0f;

    ParametricEq eq_;
    BiquadFilter lowPass_;
    BiquadFilter highPass_;
    BiquadFilter bandPass_;
    BiquadFilter notch_;
    Saturation saturation_;
    StereoProcessor stereo_;
    ReverbProcessor reverb_;
    Compressor compressor_;
    Limiter limiter_;
    FftAnalyzer fft_;

    // Vinyl pseudo-random generator state (xorshift32 — deterministic, fast, lock-free)
    uint32_t rngState_ = 0x13572468u;
    float vinylNoiseHp_ = 0.0f;

    // Analysis ring buffer (single-producer audio thread, best-effort reader UI thread)
    std::array<float, kAnalysisBufferSize> analysisRing_{};
    std::atomic<int> analysisWritePos_{0};

    // Atomic meters
    std::atomic<float> inputPeakDb_{-96.0f};
    std::atomic<float> outputPeakDb_{-96.0f};
    std::atomic<float> outputRmsDb_{-96.0f};
    std::atomic<float> compGainReductionDb_{0.0f};
    std::atomic<float> stereoCorr_{1.0f};
    std::atomic<bool> limiterActive_{false};
};

} // namespace fable::dsp
