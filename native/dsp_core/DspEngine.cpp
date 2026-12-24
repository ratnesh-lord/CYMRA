#include "DspEngine.h"
#include <cmath>

namespace fable::dsp {

namespace {
inline float lerpf(float a, float b, float t) {
    return a + (b - a) * t;
}

inline float logLerpf(float a, float b, float t) {
    const float sa = std::max(a, 1.0f);
    const float sb = std::max(b, 1.0f);
    return sa * std::pow(sb / sa, t);
}

inline float smoothStep(float t) {
    const float c = clampf(t, 0.0f, 1.0f);
    return c * c * (3.0f - 2.0f * c);
}
} // namespace

DspEngine::DspEngine() {
    constexpr float defaultFreqs[kMaxEqBands] = {
        31.0f, 62.0f, 125.0f, 250.0f, 500.0f,
        1000.0f, 2000.0f, 4000.0f, 8000.0f, 16000.0f
    };
    for (int i = 0; i < kMaxEqBands; ++i) {
        activeConfig_.eqBands[i].frequencyHz = defaultFreqs[i];
        activeConfig_.eqBands[i].type = (i == 0) ? FilterType::LowShelf
            : (i == kMaxEqBands - 1) ? FilterType::HighShelf
            : FilterType::Peaking;
        activeConfig_.eqBands[i].q = (i == 0 || i == kMaxEqBands - 1) ? 0.707f : 1.0f;
    }
    startConfig_ = activeConfig_;
    targetConfig_ = activeConfig_;
    prepare(48000.0f, 2);
}

void DspEngine::prepare(float sampleRate, int channels) {
    sampleRate_ = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    channels_ = (channels <= 1) ? 1 : 2;
    eq_.prepare(sampleRate_);
    saturation_.prepare(sampleRate_);
    stereo_.prepare(sampleRate_);
    reverb_.prepare(sampleRate_);
    compressor_.prepare(sampleRate_);
    limiter_.prepare(sampleRate_);
    analysisRing_.fill(0.0f);
    analysisWritePos_.store(0, std::memory_order_relaxed);
    reset();
    applyResolvedConfig(activeConfig_);
}

void DspEngine::reset() {
    eq_.reset();
    lowPass_.reset();
    highPass_.reset();
    bandPass_.reset();
    notch_.reset();
    saturation_.reset();
    stereo_.reset();
    reverb_.reset();
    compressor_.reset();
    limiter_.reset();
    vinylNoiseHp_ = 0.0f;
}

void DspEngine::setConfig(const DspConfig& config, bool immediate) {
    // Non-blocking sequence guard for single UI writer vs audio reader
    configSpin_.fetch_add(1, std::memory_order_acq_rel);
    pendingConfig_ = config;
    pendingImmediate_.store(immediate, std::memory_order_relaxed);
    configSpin_.fetch_add(1, std::memory_order_release);
    hasPendingConfig_.store(true, std::memory_order_release);
}

DspConfig DspEngine::interpolateConfig(const DspConfig& a, const DspConfig& b, float rawT) {
    const float t = smoothStep(rawT);
    DspConfig out = b;
    out.bypass = b.bypass;
    out.intensity = lerpf(a.intensity, b.intensity, t);
    out.preampDb = lerpf(a.preampDb, b.preampDb, t);
    out.outputGainDb = lerpf(a.outputGainDb, b.outputGainDb, t);
    out.eqEnabled = a.eqEnabled || b.eqEnabled;

    for (int i = 0; i < kMaxEqBands; ++i) {
        out.eqBands[i].frequencyHz = logLerpf(a.eqBands[i].frequencyHz, b.eqBands[i].frequencyHz, t);
        out.eqBands[i].q = lerpf(a.eqBands[i].q, b.eqBands[i].q, t);
        const float ga = (a.eqEnabled && a.eqBands[i].enabled) ? a.eqBands[i].gainDb : 0.0f;
        const float gb = (b.eqEnabled && b.eqBands[i].enabled) ? b.eqBands[i].gainDb : 0.0f;
        out.eqBands[i].gainDb = lerpf(ga, gb, t);
        out.eqBands[i].type = b.eqBands[i].type;
        out.eqBands[i].enabled = a.eqBands[i].enabled || b.eqBands[i].enabled;
    }

    // Tone filters use logarithmic interpolation for frequency
    out.filters.lowPassHz = logLerpf(a.filters.lowPassHz, b.filters.lowPassHz, t);
    out.filters.highPassHz = logLerpf(a.filters.highPassHz, b.filters.highPassHz, t);
    out.filters.bandPassHz = logLerpf(a.filters.bandPassHz, b.filters.bandPassHz, t);
    out.filters.notchHz = logLerpf(a.filters.notchHz, b.filters.notchHz, t);

    // Saturation wet/dry ramp
    out.saturation.drive = lerpf(a.saturation.enabled ? a.saturation.drive : 0.0f,
                                 b.saturation.enabled ? b.saturation.drive : 0.0f, t);
    out.saturation.mix = lerpf(a.saturation.enabled ? a.saturation.mix : 0.0f,
                               b.saturation.enabled ? b.saturation.mix : 0.0f, t);
    out.saturation.warmth = lerpf(a.saturation.enabled ? a.saturation.warmth : 0.0f,
                                  b.saturation.enabled ? b.saturation.warmth : 0.0f, t);
    out.saturation.enabled = (a.saturation.enabled || b.saturation.enabled) && out.saturation.mix > 0.001f;

    // Stereo width ramp
    out.stereo.width = lerpf(a.stereo.width, b.stereo.width, t);
    out.stereo.midGainDb = lerpf(a.stereo.midGainDb, b.stereo.midGainDb, t);
    out.stereo.sideGainDb = lerpf(a.stereo.sideGainDb, b.stereo.sideGainDb, t);

    // Reverb mix ramp
    out.reverb.mix = lerpf(a.reverb.enabled ? a.reverb.mix : 0.0f,
                           b.reverb.enabled ? b.reverb.mix : 0.0f, t);
    out.reverb.size = lerpf(a.reverb.size, b.reverb.size, t);
    out.reverb.damping = lerpf(a.reverb.damping, b.reverb.damping, t);
    out.reverb.enabled = (a.reverb.enabled || b.reverb.enabled) && out.reverb.mix > 0.001f;

    // Compressor ramp
    out.compressor.thresholdDb = lerpf(a.compressor.thresholdDb, b.compressor.thresholdDb, t);
    out.compressor.ratio = lerpf(a.compressor.enabled ? a.compressor.ratio : 1.0f,
                                 b.compressor.enabled ? b.compressor.ratio : 1.0f, t);
    out.compressor.makeupGainDb = lerpf(a.compressor.enabled ? a.compressor.makeupGainDb : 0.0f,
                                        b.compressor.enabled ? b.compressor.makeupGainDb : 0.0f, t);
    out.compressor.enabled = (a.compressor.enabled || b.compressor.enabled) && out.compressor.ratio > 1.01f;

    // Vinyl noise ramp
    out.vinyl.noiseLevel = lerpf(a.vinyl.enabled ? a.vinyl.noiseLevel : 0.0f,
                                 b.vinyl.enabled ? b.vinyl.noiseLevel : 0.0f, t);
    out.vinyl.crackleAmount = lerpf(a.vinyl.enabled ? a.vinyl.crackleAmount : 0.0f,
                                    b.vinyl.enabled ? b.vinyl.crackleAmount : 0.0f, t);
    out.vinyl.enabled = out.vinyl.noiseLevel > 0.001f || out.vinyl.crackleAmount > 0.001f;

    return out;
}

void DspEngine::applyResolvedConfig(const DspConfig& cfg) {
    activeConfig_ = cfg;
    const float inten = cfg.bypass ? 0.0f : clampf(cfg.intensity, 0.0f, 1.0f);

    eq_.update(cfg.eqBands, cfg.eqEnabled && !cfg.bypass, inten);

    if (!cfg.bypass && cfg.filters.lowPassEnabled && inten > 0.001f) {
        const float lpFreq = logLerpf(sampleRate_ * 0.48f, cfg.filters.lowPassHz, inten);
        lowPass_.configure(FilterType::LowPass, sampleRate_, lpFreq, 0.0f, cfg.filters.lowPassQ);
    } else {
        lowPass_.configure(FilterType::Peaking, sampleRate_, 1000.0f, 0.0f, 1.0f);
    }

    if (!cfg.bypass && cfg.filters.highPassEnabled && inten > 0.001f) {
        const float hpFreq = logLerpf(16.0f, cfg.filters.highPassHz, inten);
        highPass_.configure(FilterType::HighPass, sampleRate_, hpFreq, 0.0f, cfg.filters.highPassQ);
    } else {
        highPass_.configure(FilterType::Peaking, sampleRate_, 1000.0f, 0.0f, 1.0f);
    }

    if (!cfg.bypass && cfg.filters.bandPassEnabled && inten > 0.001f) {
        bandPass_.configure(FilterType::BandPass, sampleRate_, cfg.filters.bandPassHz, 0.0f, cfg.filters.bandPassQ);
    } else {
        bandPass_.configure(FilterType::Peaking, sampleRate_, 1000.0f, 0.0f, 1.0f);
    }

    if (!cfg.bypass && cfg.filters.notchEnabled && inten > 0.001f) {
        notch_.configure(FilterType::Notch, sampleRate_, cfg.filters.notchHz, 0.0f, cfg.filters.notchQ);
    } else {
        notch_.configure(FilterType::Peaking, sampleRate_, 1000.0f, 0.0f, 1.0f);
    }

    saturation_.update(cfg.saturation, inten);
    stereo_.update(cfg.stereo, inten);
    reverb_.update(cfg.reverb, inten);
    compressor_.update(cfg.compressor, inten);
    limiter_.update(cfg.limiter);
}

float DspEngine::nextNoise() {
    uint32_t x = rngState_;
    x ^= x << 13;
    x ^= x >> 17;
    x ^= x << 5;
    rngState_ = x;
    return (static_cast<float>(x & 0x00FFFFFFu) / static_cast<float>(0x00800000u)) - 1.0f;
}

float DspEngine::nextCrackle() {
    const float r = nextNoise();
    if (r > 0.9992f) {
        return (r - 0.9992f) * 240.0f;
    }
    return 0.0f;
}

void DspEngine::processInterleaved(float* buffer, int numFrames, int numChannels) {
    if (!buffer || numFrames <= 0) return;
    const int ch = (numChannels <= 1) ? 1 : 2;

    // 1. Check lock-free config mailbox
    if (hasPendingConfig_.load(std::memory_order_acquire)) {
        const uint32_t seq1 = configSpin_.load(std::memory_order_acquire);
        if ((seq1 & 1u) == 0u) {
            DspConfig incoming = pendingConfig_;
            const bool immediate = pendingImmediate_.load(std::memory_order_relaxed);
            const uint32_t seq2 = configSpin_.load(std::memory_order_acquire);
            if (seq1 == seq2) {
                hasPendingConfig_.store(false, std::memory_order_release);
                if (immediate || incoming.transitionMs <= 5.0f) {
                    startConfig_ = incoming;
                    targetConfig_ = incoming;
                    transitionProgress_ = 1.0f;
                    applyResolvedConfig(incoming);
                } else {
                    startConfig_ = activeConfig_;
                    targetConfig_ = incoming;
                    transitionProgress_ = 0.0f;
                    const float durationSec = clampf(incoming.transitionMs, 50.0f, 1000.0f) * 0.001f;
                    const float totalSamples = std::max(1.0f, durationSec * sampleRate_);
                    transitionStepPerBlock_ = clampf(static_cast<float>(numFrames) / totalSamples, 0.01f, 0.5f);
                }
            }
        }
    }

    // 2. Advance smooth preset transition (block-level parameter interpolation)
    if (transitionProgress_ < 1.0f) {
        transitionProgress_ = std::min(1.0f, transitionProgress_ + transitionStepPerBlock_);
        const DspConfig blended = interpolateConfig(startConfig_, targetConfig_, transitionProgress_);
        applyResolvedConfig(blended);
    }

    const float inten = activeConfig_.bypass ? 0.0f : clampf(activeConfig_.intensity, 0.0f, 1.0f);
    const float targetPreampLin = dbToLinear(clampf(activeConfig_.preampDb, -12.0f, 12.0f) * inten);
    const float targetOutputLin = dbToLinear(clampf(activeConfig_.outputGainDb, -12.0f, 6.0f));
    const float gainRampStep = 1.0f / static_cast<float>(std::max(numFrames, 1));

    const bool vinylOn = !activeConfig_.bypass && activeConfig_.vinyl.enabled && inten > 0.001f;
    const float vinylNoiseAmt = vinylOn ? activeConfig_.vinyl.noiseLevel * inten * 0.008f : 0.0f;
    const float vinylCrackleAmt = vinylOn ? activeConfig_.vinyl.crackleAmount * inten * 0.055f : 0.0f;

    float inPeak = 0.0f;
    float outPeak = 0.0f;
    float sumSq = 0.0f;
    int writePos = analysisWritePos_.load(std::memory_order_relaxed);

    for (int i = 0; i < numFrames; ++i) {
        // Sample-accurate gain ramping (eliminates zipper noise & clicks)
        currentPreampLin_ += (targetPreampLin - currentPreampLin_) * std::min(1.0f, gainRampStep * 3.0f);
        currentOutputLin_ += (targetOutputLin - currentOutputLin_) * std::min(1.0f, gainRampStep * 3.0f);

        float left = sanitizeSample(buffer[i * ch]);
        float right = (ch == 2) ? sanitizeSample(buffer[i * ch + 1]) : left;

        const float frameInPeak = std::max(std::abs(left), std::abs(right));
        if (frameInPeak > inPeak) inPeak = frameInPeak;

        if (!activeConfig_.bypass) {
            // Pre-Gain
            left *= currentPreampLin_;
            right *= currentPreampLin_;

            // 10-band Parametric / Graphic EQ
            eq_.processSample(left, right);

            // Tone shaping filters
            left = highPass_.processSample(left, 0);
            right = highPass_.processSample(right, 1);
            left = lowPass_.processSample(left, 0);
            right = lowPass_.processSample(right, 1);
            if (activeConfig_.filters.bandPassEnabled && inten > 0.001f) {
                const float bpL = bandPass_.processSample(left, 0);
                const float bpR = bandPass_.processSample(right, 1);
                left = lerpf(left, bpL, inten);
                right = lerpf(right, bpR, inten);
            }
            left = notch_.processSample(left, 0);
            right = notch_.processSample(right, 1);

            // Saturation
            saturation_.processSample(left, right);

            // Stereo M/S Processing
            stereo_.processSample(left, right);

            // Reverb (optional)
            reverb_.processSample(left, right);

            // Compression (optional)
            compressor_.processSample(left, right);

            // Vinyl texture (optional subtle hiss + crackle)
            if (vinylOn) {
                const float white = nextNoise();
                vinylNoiseHp_ = white - 0.92f * vinylNoiseHp_;
                const float crackle = nextCrackle() * vinylCrackleAmt;
                const float tex = vinylNoiseHp_ * vinylNoiseAmt + crackle;
                left += tex;
                right += tex * 0.95f;
            }
        }

        // Output Gain
        left *= currentOutputLin_;
        right *= currentOutputLin_;

        // Final Safety Limiter (always protects ears & hardware)
        limiter_.processSample(left, right);

        buffer[i * ch] = left;
        if (ch == 2) buffer[i * ch + 1] = right;

        const float mono = 0.5f * (left + right);
        const float frameOutPeak = std::max(std::abs(left), std::abs(right));
        if (frameOutPeak > outPeak) outPeak = frameOutPeak;
        sumSq += mono * mono;

        analysisRing_[writePos] = mono;
        if (++writePos >= kAnalysisBufferSize) writePos = 0;
    }

    analysisWritePos_.store(writePos, std::memory_order_release);
    inputPeakDb_.store(linearToDb(inPeak), std::memory_order_relaxed);
    outputPeakDb_.store(linearToDb(outPeak), std::memory_order_relaxed);
    outputRmsDb_.store(linearToDb(std::sqrt(sumSq / static_cast<float>(numFrames))), std::memory_order_relaxed);
    compGainReductionDb_.store(compressor_.gainReductionDb(), std::memory_order_relaxed);
    stereoCorr_.store(stereo_.correlation(), std::memory_order_relaxed);
    limiterActive_.store(limiter_.isActive(), std::memory_order_relaxed);
}

MeteringSnapshot DspEngine::getMetering() const {
    MeteringSnapshot snap;
    snap.inputPeakDb = inputPeakDb_.load(std::memory_order_relaxed);
    snap.outputPeakDb = outputPeakDb_.load(std::memory_order_relaxed);
    snap.outputRmsDb = outputRmsDb_.load(std::memory_order_relaxed);
    snap.gainReductionDb = compGainReductionDb_.load(std::memory_order_relaxed);
    snap.stereoCorrelation = stereoCorr_.load(std::memory_order_relaxed);
    snap.limiterActive = limiterActive_.load(std::memory_order_relaxed);
    return snap;
}

int DspEngine::copyAnalysisSamples(float* outMono, int maxCount) const {
    if (!outMono || maxCount <= 0) return 0;
    const int n = std::min(maxCount, kAnalysisBufferSize);
    const int end = analysisWritePos_.load(std::memory_order_acquire);
    int start = end - n;
    if (start < 0) start += kAnalysisBufferSize;
    for (int i = 0; i < n; ++i) {
        outMono[i] = analysisRing_[(start + i) % kAnalysisBufferSize];
    }
    return n;
}

void DspEngine::computeSpectrum(float* outBins, int numBins) {
    if (!outBins || numBins <= 0) return;
    float mono[FftAnalyzer::kFftSize];
    copyAnalysisSamples(mono, FftAnalyzer::kFftSize);
    float bins[FftAnalyzer::kNumBins];
    fft_.computeSpectrum(mono, FftAnalyzer::kFftSize, sampleRate_, bins);
    const int copyN = std::min(numBins, FftAnalyzer::kNumBins);
    for (int i = 0; i < copyN; ++i) {
        outBins[i] = bins[i];
    }
}

float DspEngine::combinedEqMagnitudeDbAt(float frequencyHz) const {
    return eq_.combinedMagnitudeDbAt(frequencyHz);
}

} // namespace fable::dsp
