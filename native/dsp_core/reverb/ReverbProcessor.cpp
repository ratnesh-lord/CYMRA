#include "ReverbProcessor.h"
#include <cmath>

namespace fable::dsp {

void ReverbProcessor::prepare(float sampleRate) {
    sampleRate_ = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    const float scale = sampleRate_ / 44100.0f;

    // Prime-offset comb delays for lush, non-metallic stereo image
    constexpr int combDelays[kNumCombs] = {1116, 1277, 1422, 1617};
    constexpr int allPassDelays[kNumAllPass] = {225, 556};
    constexpr int stereoSpread = 23;

    for (int i = 0; i < kNumCombs; ++i) {
        combsL_[i].init(static_cast<int>(combDelays[i] * scale));
        combsR_[i].init(static_cast<int>((combDelays[i] + stereoSpread) * scale));
    }
    for (int i = 0; i < kNumAllPass; ++i) {
        allPassL_[i].init(static_cast<int>(allPassDelays[i] * scale));
        allPassR_[i].init(static_cast<int>((allPassDelays[i] + stereoSpread) * scale));
    }
}

void ReverbProcessor::reset() {
    for (auto& c : combsL_) c.clear();
    for (auto& c : combsR_) c.clear();
    for (auto& a : allPassL_) a.clear();
    for (auto& a : allPassR_) a.clear();
}

void ReverbProcessor::update(const ReverbParams& params, float intensity) {
    const float inten = clampf(intensity, 0.0f, 1.0f);
    mix_ = params.enabled ? clampf(params.mix * inten, 0.0f, 0.75f) : 0.0f;
    enabled_ = params.enabled && mix_ > 0.001f;

    float modeFeedbackBias = 0.0f;
    float modeDampBias = 0.0f;
    switch (params.mode) {
        case ReverbMode::Room:    modeFeedbackBias = 0.0f;  modeDampBias = 0.15f; break;
        case ReverbMode::Hall:    modeFeedbackBias = 0.12f; modeDampBias = 0.05f; break;
        case ReverbMode::Plate:   modeFeedbackBias = 0.08f; modeDampBias = -0.1f; break;
        case ReverbMode::Ambient: modeFeedbackBias = 0.18f; modeDampBias = 0.2f;  break;
    }

    const float feedback = clampf(0.68f + params.size * 0.22f + modeFeedbackBias, 0.45f, 0.92f);
    const float damp = clampf(params.damping * 0.65f + modeDampBias, 0.08f, 0.85f);

    for (int i = 0; i < kNumCombs; ++i) {
        combsL_[i].feedback = feedback;
        combsR_[i].feedback = feedback;
        combsL_[i].damp1 = damp;
        combsL_[i].damp2 = 1.0f - damp;
        combsR_[i].damp1 = damp;
        combsR_[i].damp2 = 1.0f - damp;
    }
}

void ReverbProcessor::processSample(float& left, float& right) {
    if (!enabled_) return;

    const float input = (left + right) * 0.015f;
    float outL = 0.0f;
    float outR = 0.0f;

    for (int i = 0; i < kNumCombs; ++i) {
        outL += combsL_[i].process(input);
        outR += combsR_[i].process(input);
    }
    for (int i = 0; i < kNumAllPass; ++i) {
        outL = allPassL_[i].process(outL);
        outR = allPassR_[i].process(outR);
    }

    const float dryGain = 1.0f - mix_ * 0.35f;
    left = sanitizeSample(left * dryGain + outL * mix_);
    right = sanitizeSample(right * dryGain + outR * mix_);
}

} // namespace fable::dsp
