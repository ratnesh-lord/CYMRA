#include "../DspEngine.h"
#include <cassert>
#include <cmath>
#include <iostream>
#include <vector>

using namespace fable::dsp;

static void expectNear(float actual, float expected, float tol, const char* label) {
    if (std::abs(actual - expected) > tol) {
        std::cerr << "FAIL [" << label << "]: actual=" << actual
                  << " expected=" << expected << " tol=" << tol << std::endl;
        std::exit(1);
    }
    std::cout << "PASS [" << label << "]: " << actual << " (expected " << expected << ")" << std::endl;
}

static void expectTrue(bool cond, const char* label) {
    if (!cond) {
        std::cerr << "FAIL [" << label << "]" << std::endl;
        std::exit(1);
    }
    std::cout << "PASS [" << label << "]" << std::endl;
}

int main() {
    // 1. Biquad stability & gain accuracy across sample rates
    for (float sr : {44100.0f, 48000.0f}) {
        BiquadFilter peak;
        peak.configure(FilterType::Peaking, sr, 1000.0f, 6.0f, 1.0f);
        expectTrue(peak.isStable(), "Peaking filter stable");
        expectNear(linearToDb(peak.magnitudeResponseAt(1000.0f, sr)), 6.0f, 0.15f, "Peaking +6dB @1kHz");
        expectNear(linearToDb(peak.magnitudeResponseAt(60.0f, sr)), 0.0f, 0.25f, "Peaking neutral @60Hz");

        BiquadFilter lp;
        lp.configure(FilterType::LowPass, sr, 1000.0f, 0.0f, 0.707f);
        expectTrue(lp.isStable(), "LowPass filter stable");
        expectTrue(linearToDb(lp.magnitudeResponseAt(8000.0f, sr)) < -30.0f, "LowPass attenuates 8kHz");
    }

    // 2. Safety limiter prevents clipping under extreme +12 dB preamp + EQ
    DspEngine engine;
    engine.prepare(48000.0f, 2);
    DspConfig extreme{};
    extreme.intensity = 1.0f;
    extreme.preampDb = 12.0f;
    extreme.outputGainDb = 6.0f;
    extreme.limiter.enabled = true;
    extreme.limiter.ceilingDb = -0.3f;
    extreme.eqEnabled = true;
    extreme.eqBands[1] = {62.0f, 12.0f, 0.8f, FilterType::Peaking, true};
    engine.setConfig(extreme, true);

    std::vector<float> buf(4800 * 2, 0.0f);
    for (int i = 0; i < 4800; ++i) {
        const float s = 0.85f * std::sin(kTwoPi * 62.0f * i / 48000.0f);
        buf[i * 2] = s;
        buf[i * 2 + 1] = s;
    }
    engine.processInterleaved(buf.data(), 4800, 2);
    const float maxAllowed = dbToLinear(-0.3f) + 0.001f;
    float maxOut = 0.0f;
    for (float s : buf) {
        expectTrue(std::isfinite(s), "Output finite");
        maxOut = std::max(maxOut, std::abs(s));
    }
    expectTrue(maxOut <= maxAllowed, "Safety limiter enforces ceiling");
    expectTrue(engine.getMetering().limiterActive, "Limiter active flag reported");

    // 3. Smooth preset transition (no abrupt clicks/jumps)
    DspConfig lofi{};
    lofi.intensity = 0.85f;
    lofi.transitionMs = 200.0f;
    lofi.eqEnabled = true;
    lofi.eqBands[9] = {9000.0f, -6.0f, 0.7f, FilterType::HighShelf, true};
    lofi.saturation = {true, SaturationMode::Tape, 0.35f, 0.4f, 0.25f};
    engine.setConfig(lofi, true);

    DspConfig epic{};
    epic.intensity = 1.0f;
    epic.transitionMs = 200.0f;
    epic.eqEnabled = true;
    epic.eqBands[9] = {10000.0f, 3.0f, 0.7f, FilterType::HighShelf, true};
    epic.stereo = {true, 1.15f, 0.0f, 0.0f, true};
    engine.setConfig(epic, false);

    float maxDelta = 0.0f;
    float prev = 0.0f;
    for (int block = 0; block < 40; ++block) {
        std::vector<float> sineBlock(256 * 2);
        for (int i = 0; i < 256; ++i) {
            const float s = 0.35f * std::sin(kTwoPi * 440.0f * (block * 256 + i) / 48000.0f);
            sineBlock[i * 2] = s;
            sineBlock[i * 2 + 1] = s;
        }
        engine.processInterleaved(sineBlock.data(), 256, 2);
        for (int i = 0; i < 256; ++i) {
            const float cur = sineBlock[i * 2];
            if (block > 0 || i > 0) {
                maxDelta = std::max(maxDelta, std::abs(cur - prev));
            }
            prev = cur;
        }
    }
    std::cout << "INFO max sample-to-sample delta during LoFi->Epic transition: " << maxDelta << std::endl;
    expectTrue(maxDelta < 0.08f, "Click-free smooth preset transition");

    // 4. FFT analyzer detects 1 kHz peak higher than distant bands
    std::vector<float> tone1k(2048 * 2);
    for (int i = 0; i < 2048; ++i) {
        const float s = 0.5f * std::sin(kTwoPi * 1000.0f * i / 48000.0f);
        tone1k[i * 2] = s;
        tone1k[i * 2 + 1] = s;
    }
    DspConfig clean{};
    clean.bypass = true;
    engine.setConfig(clean, true);
    engine.processInterleaved(tone1k.data(), 2048, 2);
    float bins[FftAnalyzer::kNumBins]{};
    engine.computeSpectrum(bins, FftAnalyzer::kNumBins);
    int peakBin = 0;
    for (int i = 1; i < FftAnalyzer::kNumBins; ++i) {
        if (bins[i] > bins[peakBin]) peakBin = i;
    }
    std::cout << "INFO FFT peak bin for 1kHz sine: " << peakBin << " (val=" << bins[peakBin] << ")" << std::endl;
    expectTrue(bins[peakBin] > 0.7f, "FFT detects strong peak");
    expectTrue(peakBin >= 30 && peakBin <= 40, "FFT 1kHz bin in expected log range");

    // 5. Intensity 0% preserves dry signal closely
    DspConfig zeroInten = extreme;
    zeroInten.preampDb = 6.0f;
    zeroInten.intensity = 0.0f;
    zeroInten.outputGainDb = 0.0f;
    engine.reset();
    engine.setConfig(zeroInten, true);
    std::vector<float> dry(512 * 2), proc(512 * 2);
    for (int i = 0; i < 512; ++i) {
        const float s = 0.2f * std::sin(kTwoPi * 440.0f * i / 48000.0f);
        dry[i * 2] = dry[i * 2 + 1] = s;
        proc[i * 2] = proc[i * 2 + 1] = s;
    }
    engine.processInterleaved(proc.data(), 512, 2);
    float maxErr = 0.0f;
    for (int i = 0; i < 512 * 2; ++i) maxErr = std::max(maxErr, std::abs(proc[i] - dry[i]));
    expectTrue(maxErr < 0.01f, "Intensity 0% preserves original audio");

    std::cout << "ALL C++ DSP CORE TESTS PASSED!" << std::endl;
    return 0;
}
