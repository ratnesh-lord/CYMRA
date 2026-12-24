#pragma once

#include "DspTypes.h"

namespace fable::dsp {

/**
 * RBJ Audio EQ Cookbook second-order IIR biquad filter (Transposed Direct Form II).
 * Chosen for superior floating-point numerical stability at low frequencies.
 */
class BiquadFilter {
public:
    void reset();

    void configure(
        FilterType type,
        float sampleRate,
        float frequencyHz,
        float gainDb,
        float q
    );

    void setCoefficients(float b0, float b1, float b2, float a1, float a2);

    inline float processSample(float x, int channel) {
        if (bypassed_) return x;
        const float y = b0_ * x + z1_[channel];
        z1_[channel] = b1_ * x - a1_ * y + z2_[channel];
        z2_[channel] = b2_ * x - a2_ * y;
        return sanitizeSample(y);
    }

    float magnitudeResponseAt(float frequencyHz, float sampleRate) const;

    bool isStable() const;
    bool isBypassed() const { return bypassed_; }

private:
    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f;
    float a1_ = 0.0f, a2_ = 0.0f;
    std::array<float, kMaxChannels> z1_{0.0f, 0.0f};
    std::array<float, kMaxChannels> z2_{0.0f, 0.0f};
    bool bypassed_ = true;
};

} // namespace fable::dsp
