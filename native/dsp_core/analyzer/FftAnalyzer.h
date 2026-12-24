#pragma once

#include "../DspTypes.h"
#include <vector>

namespace fable::dsp {

/**
 * Iterative radix-2 Cooley-Tukey FFT analyzer with Hann windowing.
 * Designed to run outside the real-time audio callback on ring-buffer snapshots.
 */
class FftAnalyzer {
public:
    static constexpr int kFftSize = 1024;
    static constexpr int kNumBins = 64;

    FftAnalyzer();
    void computeSpectrum(const float* monoSamples, int count, float sampleRate, float* outBinsDb);

private:
    std::array<float, kFftSize> window_{};
    std::array<float, kFftSize> real_{};
    std::array<float, kFftSize> imag_{};
};

} // namespace fable::dsp
