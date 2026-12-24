#include "Limiter.h"
#include <cmath>

namespace fable::dsp {

void Limiter::prepare(float sampleRate) {
    sampleRate_ = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    reset();
}

void Limiter::reset() {
    envelope_ = 1.0f;
    gainReductionDb_ = 0.0f;
    active_ = false;
}

void Limiter::update(const LimiterParams& params) {
    enabled_ = params.enabled;
    ceilingLin_ = dbToLinear(clampf(params.ceilingDb, -6.0f, 0.0f));
    const float relSec = clampf(params.releaseMs, 10.0f, 500.0f) * 0.001f;
    releaseCoeff_ = 1.0f - std::exp(-1.0f / (sampleRate_ * relSec));
}

void Limiter::processSample(float& left, float& right) {
    if (!enabled_) {
        active_ = false;
        gainReductionDb_ = 0.0f;
        left = sanitizeSample(left);
        right = sanitizeSample(right);
        return;
    }

    const float peak = std::max(std::abs(left), std::abs(right));
    float targetGain = 1.0f;
    if (peak > ceilingLin_ && peak > 1e-6f) {
        targetGain = ceilingLin_ / peak;
    }

    if (targetGain < envelope_) {
        // Instantaneous attack to strictly protect ears & speakers
        envelope_ = targetGain;
    } else {
        envelope_ += releaseCoeff_ * (targetGain - envelope_);
    }

    left = clampf(sanitizeSample(left * envelope_), -ceilingLin_, ceilingLin_);
    right = clampf(sanitizeSample(right * envelope_), -ceilingLin_, ceilingLin_);

    active_ = envelope_ < 0.995f;
    gainReductionDb_ = active_ ? -linearToDb(envelope_) : 0.0f;
}

} // namespace fable::dsp
