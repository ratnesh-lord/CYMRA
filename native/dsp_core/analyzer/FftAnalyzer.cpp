#include "FftAnalyzer.h"
#include <cmath>

namespace fable::dsp {

FftAnalyzer::FftAnalyzer() {
    for (int i = 0; i < kFftSize; ++i) {
        window_[i] = 0.5f * (1.0f - std::cos(kTwoPi * i / (kFftSize - 1)));
    }
}

void FftAnalyzer::computeSpectrum(const float* monoSamples, int count, float sampleRate, float* outBinsDb) {
    const int n = kFftSize;
    real_.fill(0.0f);
    imag_.fill(0.0f);

    const int copyCount = std::min(count, n);
    for (int i = 0; i < copyCount; ++i) {
        real_[i] = monoSamples[i] * window_[i];
    }

    // Bit-reversal permutation
    int j = 0;
    for (int i = 1; i < n; ++i) {
        int bit = n >> 1;
        while (j & bit) {
            j ^= bit;
            bit >>= 1;
        }
        j ^= bit;
        if (i < j) {
            std::swap(real_[i], real_[j]);
            std::swap(imag_[i], imag_[j]);
        }
    }

    // Iterative Cooley-Tukey butterflies
    for (int len = 2; len <= n; len <<= 1) {
        const float angle = -kTwoPi / static_cast<float>(len);
        const float wLenR = std::cos(angle);
        const float wLenI = std::sin(angle);
        for (int i = 0; i < n; i += len) {
            float wR = 1.0f;
            float wI = 0.0f;
            const int half = len >> 1;
            for (int k = 0; k < half; ++k) {
                const float uR = real_[i + k];
                const float uI = imag_[i + k];
                const float vR = real_[i + k + half] * wR - imag_[i + k + half] * wI;
                const float vI = real_[i + k + half] * wI + imag_[i + k + half] * wR;
                real_[i + k] = uR + vR;
                imag_[i + k] = uI + vI;
                real_[i + k + half] = uR - vR;
                imag_[i + k + half] = uI - vI;
                const float nextR = wR * wLenR - wI * wLenI;
                wI = wR * wLenI + wI * wLenR;
                wR = nextR;
            }
        }
    }

    // Map linear FFT bins logarithmically from 25 Hz to min(18 kHz, Nyquist)
    const float sr = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    const float fMin = 25.0f;
    const float fMax = std::min(18000.0f, sr * 0.48f);
    const float logRatio = std::log(fMax / fMin);
    const float normScale = 2.0f / static_cast<float>(n);

    for (int b = 0; b < kNumBins; ++b) {
        const float f0 = fMin * std::exp(logRatio * static_cast<float>(b) / kNumBins);
        const float f1 = fMin * std::exp(logRatio * static_cast<float>(b + 1) / kNumBins);
        int bin0 = clampf(std::floor(f0 * n / sr), 1.0f, static_cast<float>(n / 2 - 1));
        int bin1 = clampf(std::ceil(f1 * n / sr), static_cast<float>(bin0 + 1), static_cast<float>(n / 2));

        float maxMag = 0.0f;
        for (int k = bin0; k < bin1; ++k) {
            const float mag = std::sqrt(real_[k] * real_[k] + imag_[k] * imag_[k]) * normScale;
            if (mag > maxMag) maxMag = mag;
        }
        // Normalize to 0.0 .. 1.0 across [-66 dB, -3 dB] range
        const float db = linearToDb(maxMag);
        outBinsDb[b] = clampf((db + 66.0f) / 63.0f, 0.0f, 1.0f);
    }
}

} // namespace fable::dsp
