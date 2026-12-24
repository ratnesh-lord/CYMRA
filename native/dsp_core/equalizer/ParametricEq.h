#pragma once

#include "../DspTypes.h"
#include "../biquad/BiquadFilter.h"

namespace fable::dsp {

class ParametricEq {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const std::array<EqBandParams, kMaxEqBands>& bands, bool enabled, float intensity);
    void processSample(float& left, float& right);
    float combinedMagnitudeDbAt(float frequencyHz) const;

private:
    float sampleRate_ = 48000.0f;
    bool enabled_ = true;
    std::array<BiquadFilter, kMaxEqBands> filters_{};
};

} // namespace fable::dsp
