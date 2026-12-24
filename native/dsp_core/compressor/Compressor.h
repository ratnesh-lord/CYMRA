#pragma once

#include "../DspTypes.h"

namespace fable::dsp {

class Compressor {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const CompressorParams& params, float intensity);
    void processSample(float& left, float& right);
    float gainReductionDb() const { return lastGainReductionDb_; }

private:
    float sampleRate_ = 48000.0f;
    bool enabled_ = false;
    float thresholdDb_ = -18.0f;
    float ratio_ = 2.0f;
    float attackCoeff_ = 0.01f;
    float releaseCoeff_ = 0.001f;
    float makeupLin_ = 1.0f;
    float envelope_ = 0.0f;
    float lastGainReductionDb_ = 0.0f;
};

} // namespace fable::dsp
