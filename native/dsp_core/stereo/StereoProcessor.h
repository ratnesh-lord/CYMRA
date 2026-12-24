#pragma once

#include "../DspTypes.h"

namespace fable::dsp {

class StereoProcessor {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const StereoParams& params, float intensity);
    void processSample(float& left, float& right);
    float correlation() const { return correlation_; }

private:
    bool enabled_ = true;
    float width_ = 1.0f;
    float midGain_ = 1.0f;
    float sideGain_ = 1.0f;
    bool monoCompatBass_ = true;
    float bassAlpha_ = 0.015f;
    float sideBassState_ = 0.0f;

    float corrNum_ = 0.0f;
    float corrL2_ = 1e-6f;
    float corrR2_ = 1e-6f;
    float correlation_ = 1.0f;
    float corrCoeff_ = 0.001f;
};

} // namespace fable::dsp
