#pragma once

#include "../DspTypes.h"
#include <vector>

namespace fable::dsp {

/**
 * Lightweight stereo algorithmic reverb inspired by Schroeder / Freeverb topology.
 * All delay buffers are preallocated in prepare() — zero allocations in process().
 */
class ReverbProcessor {
public:
    void prepare(float sampleRate);
    void reset();
    void update(const ReverbParams& params, float intensity);
    void processSample(float& left, float& right);

private:
    struct Comb {
        std::vector<float> buf;
        int idx = 0;
        float filterStore = 0.0f;
        float feedback = 0.5f;
        float damp1 = 0.2f;
        float damp2 = 0.8f;

        void init(int size) {
            buf.assign(std::max(1, size), 0.0f);
            idx = 0;
            filterStore = 0.0f;
        }
        void clear() {
            std::fill(buf.begin(), buf.end(), 0.0f);
            idx = 0;
            filterStore = 0.0f;
        }
        inline float process(float input) {
            const float output = buf[idx];
            filterStore = output * damp2 + filterStore * damp1;
            buf[idx] = sanitizeSample(input + filterStore * feedback);
            if (++idx >= static_cast<int>(buf.size())) idx = 0;
            return output;
        }
    };

    struct AllPass {
        std::vector<float> buf;
        int idx = 0;
        float feedback = 0.5f;

        void init(int size) {
            buf.assign(std::max(1, size), 0.0f);
            idx = 0;
        }
        void clear() {
            std::fill(buf.begin(), buf.end(), 0.0f);
            idx = 0;
        }
        inline float process(float input) {
            const float bufOut = buf[idx];
            const float output = -input + bufOut;
            buf[idx] = sanitizeSample(input + bufOut * feedback);
            if (++idx >= static_cast<int>(buf.size())) idx = 0;
            return output;
        }
    };

    static constexpr int kNumCombs = 4;
    static constexpr int kNumAllPass = 2;

    std::array<Comb, kNumCombs> combsL_;
    std::array<Comb, kNumCombs> combsR_;
    std::array<AllPass, kNumAllPass> allPassL_;
    std::array<AllPass, kNumAllPass> allPassR_;

    bool enabled_ = false;
    float mix_ = 0.0f;
    float sampleRate_ = 48000.0f;
};

} // namespace fable::dsp
