#include "StereoProcessor.h"
#include <cmath>

namespace fable::dsp {

void StereoProcessor::prepare(float sampleRate) {
    const float sr = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    // Low-pass side channel at ~120 Hz for mono-compatible bass
    bassAlpha_ = clampf(1.0f - std::exp(-kTwoPi * 120.0f / sr), 0.001f, 0.2f);
    corrCoeff_ = clampf(1.0f - std::exp(-1.0f / (sr * 0.12f)), 0.0001f, 0.05f);
    reset();
}

void StereoProcessor::reset() {
    sideBassState_ = 0.0f;
    corrNum_ = 0.0f;
    corrL2_ = 1e-6f;
    corrR2_ = 1e-6f;
    correlation_ = 1.0f;
}

void StereoProcessor::update(const StereoParams& params, float intensity) {
    const float inten = clampf(intensity, 0.0f, 1.0f);
    enabled_ = params.enabled;
    width_ = 1.0f + (clampf(params.width, 0.0f, 2.0f) - 1.0f) * inten;
    midGain_ = dbToLinear(clampf(params.midGainDb, -6.0f, 6.0f) * inten);
    sideGain_ = dbToLinear(clampf(params.sideGainDb, -6.0f, 6.0f) * inten);
    monoCompatBass_ = params.monoCompatBass;
}

void StereoProcessor::processSample(float& left, float& right) {
    if (enabled_) {
        float mid = 0.5f * (left + right) * midGain_;
        float side = 0.5f * (left - right) * sideGain_ * width_;

        if (monoCompatBass_) {
            sideBassState_ += bassAlpha_ * (side - sideBassState_);
            side -= sideBassState_;
        }

        left = sanitizeSample(mid + side);
        right = sanitizeSample(mid - side);
    }

    // Running stereo phase correlation meter (-1 .. +1)
    corrNum_ += corrCoeff_ * ((left * right) - corrNum_);
    corrL2_ += corrCoeff_ * ((left * left) - corrL2_);
    corrR2_ += corrCoeff_ * ((right * right) - corrR2_);
    const float denom = std::sqrt(std::max(corrL2_ * corrR2_, 1e-12f));
    correlation_ = clampf(corrNum_ / denom, -1.0f, 1.0f);
}

} // namespace fable::dsp
