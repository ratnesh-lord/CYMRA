#include "Saturation.h"
#include <cmath>

namespace fable::dsp {

void Saturation::prepare(float sampleRate) {
    const float sr = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    // Gentle warmth tone roll-off around ~5.5 kHz
    lpAlpha_ = clampf(1.0f - std::exp(-kTwoPi * 5500.0f / sr), 0.05f, 0.95f);
    reset();
}

void Saturation::reset() {
    warmthState_.fill(0.0f);
}

void Saturation::update(const SaturationParams& params, float intensity) {
    const float inten = clampf(intensity, 0.0f, 1.0f);
    enabled_ = params.enabled && params.mode != SaturationMode::Off && inten > 0.001f;
    mode_ = params.mode;
    drive_ = clampf(params.drive * inten, 0.0f, 1.0f);
    warmth_ = clampf(params.warmth * inten, 0.0f, 1.0f);
    mix_ = clampf(params.mix * inten, 0.0f, 1.0f);
}

float Saturation::shape(float x, SaturationMode mode, float driveAmount) const {
    const float k = 1.0f + driveAmount * 5.0f;
    switch (mode) {
        case SaturationMode::Tape: {
            // Symmetric tanh saturation with gentle level compensation
            const float norm = std::tanh(k);
            return norm > 1e-4f ? std::tanh(x * k) / norm : x;
        }
        case SaturationMode::Tube: {
            // Subtle asymmetric even-harmonic tube warmth
            const float shifted = x + 0.08f * driveAmount * x * x;
            const float norm = std::tanh(k * 0.9f);
            return norm > 1e-4f ? std::tanh(shifted * k * 0.9f) / norm : x;
        }
        case SaturationMode::SoftClip: {
            const float driven = x * (1.0f + driveAmount * 2.5f);
            return driven / (1.0f + std::abs(driven));
        }
        case SaturationMode::Off:
        default:
            return x;
    }
}

void Saturation::processSample(float& left, float& right) {
    if (!enabled_ || mix_ <= 0.0001f) return;

    float dry[2] = {left, right};
    for (int ch = 0; ch < 2; ++ch) {
        float wet = shape(dry[ch], mode_, drive_);
        if (warmth_ > 0.001f) {
            warmthState_[ch] += lpAlpha_ * (wet - warmthState_[ch]);
            wet = wet * (1.0f - warmth_ * 0.45f) + warmthState_[ch] * (warmth_ * 0.45f);
        }
        const float out = sanitizeSample(dry[ch] * (1.0f - mix_) + wet * mix_);
        if (ch == 0) left = out; else right = out;
    }
}

} // namespace fable::dsp
