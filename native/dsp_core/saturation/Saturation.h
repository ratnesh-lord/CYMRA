#pragma once

#include "../DspTypes.h"

namespace fable::dsp {

class Saturation {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const SaturationParams& params, float intensity);
    void processSample(float& left, float& right);

private:
    float shape(float x, SaturationMode mode, float driveAmount) const;

    bool enabled_ = false;
    SaturationMode mode_ = SaturationMode::Tape;
    float drive_ = 0.0f;
    float warmth_ = 0.0f;
    float mix_ = 0.0f;
    float lpAlpha_ = 0.35f;
    std::array<float, kMaxChannels> warmthState_{0.0f, 0.0f};
};

} // namespace fable::dsp
