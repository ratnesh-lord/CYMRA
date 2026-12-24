#pragma once

#include "../DspTypes.h"

namespace fable::dsp {

/**
 * Safety peak limiter with soft saturation knee above ceiling - 1.5 dB
 * so digital output never clips dangerously even on extreme EQ boosts.
 */
class Limiter {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const LimiterParams& params);
    void processSample(float& left, float& right);
    bool isActive() const { return active_; }
    float gainReductionDb() const { return gainReductionDb_; }

private:
    float sampleRate_ = 48000.0f;
    bool enabled_ = true;
    float ceilingLin_ = 0.966f; // -0.3 dBFS
    float releaseCoeff_ = 0.002f;
    float envelope_ = 1.0f;
    float gainReductionDb_ = 0.0f;
    bool active_ = false;
};

} // namespace fable::dsp
