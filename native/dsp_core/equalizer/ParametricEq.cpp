#include "ParametricEq.h"

namespace fable::dsp {

void ParametricEq::prepare(float sampleRate) {
    sampleRate_ = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    reset();
}

void ParametricEq::reset() {
    for (auto& f : filters_) {
        f.reset();
    }
}

void ParametricEq::update(
    const std::array<EqBandParams, kMaxEqBands>& bands,
    bool enabled,
    float intensity
) {
    enabled_ = enabled && intensity > 0.0001f;
    for (int i = 0; i < kMaxEqBands; ++i) {
        const auto& band = bands[i];
        if (!enabled_ || !band.enabled) {
            filters_[i].configure(band.type, sampleRate_, band.frequencyHz, 0.0f, band.q);
        } else {
            // Smooth perceptual gain scaling with intensity while preserving filter Q shape
            const float scaledGain = band.gainDb * clampf(intensity, 0.0f, 1.0f);
            filters_[i].configure(band.type, sampleRate_, band.frequencyHz, scaledGain, band.q);
        }
    }
}

void ParametricEq::processSample(float& left, float& right) {
    if (!enabled_) return;
    for (int i = 0; i < kMaxEqBands; ++i) {
        left = filters_[i].processSample(left, 0);
        right = filters_[i].processSample(right, 1);
    }
}

float ParametricEq::combinedMagnitudeDbAt(float frequencyHz) const {
    if (!enabled_) return 0.0f;
    float totalMag = 1.0f;
    for (const auto& f : filters_) {
        totalMag *= f.magnitudeResponseAt(frequencyHz, sampleRate_);
    }
    return linearToDb(totalMag);
}

} // namespace fable::dsp
