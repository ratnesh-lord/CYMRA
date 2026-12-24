#include "BiquadFilter.h"
#include <cmath>

namespace fable::dsp {

void BiquadFilter::reset() {
    z1_.fill(0.0f);
    z2_.fill(0.0f);
}

void BiquadFilter::setCoefficients(float b0, float b1, float b2, float a1, float a2) {
    b0_ = b0;
    b1_ = b1;
    b2_ = b2;
    a1_ = a1;
    a2_ = a2;
    bypassed_ = false;
}

void BiquadFilter::configure(
    FilterType type,
    float sampleRate,
    float frequencyHz,
    float gainDb,
    float q
) {
    const float sr = clampf(sampleRate, kMinSampleRate, kMaxSampleRate);
    const float nyquist = sr * 0.495f;
    const float freq = clampf(frequencyHz, 15.0f, nyquist);
    const float safeQ = clampf(q, 0.1f, 18.0f);
    const float clampedGain = clampf(gainDb, -18.0f, 18.0f);

    if ((type == FilterType::Peaking || type == FilterType::LowShelf || type == FilterType::HighShelf) &&
        std::abs(clampedGain) < 0.02f) {
        b0_ = 1.0f; b1_ = 0.0f; b2_ = 0.0f; a1_ = 0.0f; a2_ = 0.0f;
        bypassed_ = true;
        return;
    }

    const float omega = kTwoPi * freq / sr;
    const float sinW = std::sin(omega);
    const float cosW = std::cos(omega);
    const float alpha = sinW / (2.0f * safeQ);
    const float A = std::pow(10.0f, clampedGain / 40.0f);
    const float sqrtA = std::sqrt(A);

    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a0 = 1.0f, a1 = 0.0f, a2 = 0.0f;

    switch (type) {
        case FilterType::Peaking:
            b0 = 1.0f + alpha * A;
            b1 = -2.0f * cosW;
            b2 = 1.0f - alpha * A;
            a0 = 1.0f + alpha / A;
            a1 = -2.0f * cosW;
            a2 = 1.0f - alpha / A;
            break;

        case FilterType::LowShelf: {
            const float twoSqrtAAlpha = 2.0f * sqrtA * alpha;
            b0 = A * ((A + 1.0f) - (A - 1.0f) * cosW + twoSqrtAAlpha);
            b1 = 2.0f * A * ((A - 1.0f) - (A + 1.0f) * cosW);
            b2 = A * ((A + 1.0f) - (A - 1.0f) * cosW - twoSqrtAAlpha);
            a0 = (A + 1.0f) + (A - 1.0f) * cosW + twoSqrtAAlpha;
            a1 = -2.0f * ((A - 1.0f) + (A + 1.0f) * cosW);
            a2 = (A + 1.0f) + (A - 1.0f) * cosW - twoSqrtAAlpha;
            break;
        }

        case FilterType::HighShelf: {
            const float twoSqrtAAlpha = 2.0f * sqrtA * alpha;
            b0 = A * ((A + 1.0f) + (A - 1.0f) * cosW + twoSqrtAAlpha);
            b1 = -2.0f * A * ((A - 1.0f) + (A + 1.0f) * cosW);
            b2 = A * ((A + 1.0f) + (A - 1.0f) * cosW - twoSqrtAAlpha);
            a0 = (A + 1.0f) - (A - 1.0f) * cosW + twoSqrtAAlpha;
            a1 = 2.0f * ((A - 1.0f) - (A + 1.0f) * cosW);
            a2 = (A + 1.0f) - (A - 1.0f) * cosW - twoSqrtAAlpha;
            break;
        }

        case FilterType::LowPass:
            b0 = (1.0f - cosW) * 0.5f;
            b1 = 1.0f - cosW;
            b2 = (1.0f - cosW) * 0.5f;
            a0 = 1.0f + alpha;
            a1 = -2.0f * cosW;
            a2 = 1.0f - alpha;
            break;

        case FilterType::HighPass:
            b0 = (1.0f + cosW) * 0.5f;
            b1 = -(1.0f + cosW);
            b2 = (1.0f + cosW) * 0.5f;
            a0 = 1.0f + alpha;
            a1 = -2.0f * cosW;
            a2 = 1.0f - alpha;
            break;

        case FilterType::BandPass:
            b0 = alpha;
            b1 = 0.0f;
            b2 = -alpha;
            a0 = 1.0f + alpha;
            a1 = -2.0f * cosW;
            a2 = 1.0f - alpha;
            break;

        case FilterType::Notch:
            b0 = 1.0f;
            b1 = -2.0f * cosW;
            b2 = 1.0f;
            a0 = 1.0f + alpha;
            a1 = -2.0f * cosW;
            a2 = 1.0f - alpha;
            break;
    }

    if (std::abs(a0) < 1e-9f) {
        b0_ = 1.0f; b1_ = 0.0f; b2_ = 0.0f; a1_ = 0.0f; a2_ = 0.0f;
        bypassed_ = true;
        return;
    }

    const float invA0 = 1.0f / a0;
    b0_ = b0 * invA0;
    b1_ = b1 * invA0;
    b2_ = b2 * invA0;
    a1_ = a1 * invA0;
    a2_ = a2 * invA0;
    bypassed_ = !isStable();
}

float BiquadFilter::magnitudeResponseAt(float frequencyHz, float sampleRate) const {
    if (bypassed_) return 1.0f;
    const float w = kTwoPi * clampf(frequencyHz, 1.0f, sampleRate * 0.499f) / sampleRate;
    const float cw = std::cos(w);
    const float c2w = std::cos(2.0f * w);
    const float sw = std::sin(w);
    const float s2w = std::sin(2.0f * w);

    const float numR = b0_ + b1_ * cw + b2_ * c2w;
    const float numI = -(b1_ * sw + b2_ * s2w);
    const float denR = 1.0f + a1_ * cw + a2_ * c2w;
    const float denI = -(a1_ * sw + a2_ * s2w);

    const float numMag = numR * numR + numI * numI;
    const float denMag = std::max(denR * denR + denI * denI, 1e-12f);
    return std::sqrt(numMag / denMag);
}

bool BiquadFilter::isStable() const {
    // Jury stability criterion for 2nd-order digital filter: |a2| < 1 and |a1| < 1 + a2
    return std::isfinite(b0_) && std::isfinite(a1_) && std::isfinite(a2_) &&
           std::abs(a2_) < 0.99999f &&
           std::abs(a1_) < (1.0f + a2_);
}

} // namespace fable::dsp
