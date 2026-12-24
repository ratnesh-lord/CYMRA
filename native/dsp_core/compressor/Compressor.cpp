#include "Compressor.h"
#include <cmath>

namespace fable::dsp {

void Compressor::prepare(float sampleRate) {
    sampleRate_ = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    reset();
}

void Compressor::reset() {
    envelope_ = 0.0f;
    lastGainReductionDb_ = 0.0f;
}

void Compressor::update(const CompressorParams& params, float intensity) {
    const float inten = clampf(intensity, 0.0f, 1.0f);
    enabled_ = params.enabled && inten > 0.001f;
    thresholdDb_ = clampf(params.thresholdDb, -48.0f, 0.0f);
    // Blend ratio smoothly toward 1:1 as intensity moves toward 0
    ratio_ = 1.0f + (clampf(params.ratio, 1.0f, 12.0f) - 1.0f) * inten;
    const float attackSec = clampf(params.attackMs, 1.0f, 200.0f) * 0.001f;
    const float releaseSec = clampf(params.releaseMs, 10.0f, 1000.0f) * 0.001f;
    attackCoeff_ = 1.0f - std::exp(-1.0f / (sampleRate_ * attackSec));
    releaseCoeff_ = 1.0f - std::exp(-1.0f / (sampleRate_ * releaseSec));
    makeupLin_ = dbToLinear(clampf(params.makeupGainDb, -6.0f, 12.0f) * inten);
}

void Compressor::processSample(float& left, float& right) {
    if (!enabled_ || ratio_ <= 1.001f) {
        lastGainReductionDb_ = 0.0f;
        return;
    }

    const float peak = std::max(std::abs(left), std::abs(right));
    const float coeff = peak > envelope_ ? attackCoeff_ : releaseCoeff_;
    envelope_ += coeff * (peak - envelope_);

    const float envDb = linearToDb(envelope_);
    float grDb = 0.0f;
    constexpr float kneeDb = 3.0f;
    const float over = envDb - thresholdDb_;

    if (over > kneeDb * 0.5f) {
        grDb = over * (1.0f - 1.0f / ratio_);
    } else if (over > -kneeDb * 0.5f) {
        const float t = over + kneeDb * 0.5f;
        grDb = (1.0f - 1.0f / ratio_) * (t * t) / (2.0f * kneeDb);
    }

    lastGainReductionDb_ = grDb;
    const float gain = dbToLinear(-grDb) * makeupLin_;
    left = sanitizeSample(left * gain);
    right = sanitizeSample(right * gain);
}

} // namespace fable::dsp
