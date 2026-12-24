# CYMRA — Architecture & Technical Specification

**Tagline:** *Feel Every Frequency.*
**Primary Target:** Android 10+ (`minSdk 29`, `compileSdk 35`, `targetSdk 35`), optimized for **Nothing Phone (2a)** (`arm64-v8a`, MediaTek Dimensity 7200 Pro, stereo speakers, USB-C / Bluetooth 5.3, no 3.5 mm jack).

## 1. System Architecture

```mermaid
flowchart TD
    UI["Jetpack Compose UI (6 Screens)\nHome • Explore • Studio • Details • Builder • Settings"] --> VM["FableViewModel (StateFlow)"]
    VM --> REPO["PresetRepository (Room + JSON Codec)"]
    VM --> PREFS["PreferencesStore (DataStore)"]
    VM --> CTRL["FableAudioController"]
    VM --> COMPAT["AudioSourceCompatibilityManager"]

    CTRL --> EXO["Media3 ExoPlayer (Local / SAF Files)"]
    CTRL --> SYNTH["ReferenceSynthPlayer (48 kHz Live Demo)"]
    EXO --> PROC["FableDspAudioProcessor"]
    PROC -->|JNI arm64-v8a| CPP["libfable_dsp.so (C++17 dsp_core)"]
    PROC -->|JVM/No-CMake Fallback| KT["KotlinDspEngine (Exact Mirror)"]
    CPP --> OUT["Audio Output (Speakers / BT / USB-C DAC)"]
    KT --> OUT
    CPP --> FFT["FftAnalyzer (1024-pt Hann Radix-2)"]
    FFT --> VIS["FableVisualizer (5 Real-Audio Modes)"]
```

## 2. Modular Real-Time DSP Signal Chain (`native/dsp_core`)

1. **Input Validation & Sanitization** — NaN/Inf/denormal protection (`|s| < 1e-20 -> 0`).
2. **Pre-Gain** — Sample-accurate gain ramping scaled by preset intensity.
3. **10-Band Parametric / Graphic EQ** — RBJ Transposed Direct Form II biquads (Peaking, Low Shelf, High Shelf), Jury stability verified.
4. **Tone Shaping Filters** — High-pass, Low-pass, Band-pass, and Notch filters with logarithmic frequency interpolation.
5. **Saturation** — Tape (`tanh`), Tube (asymmetric even-harmonic), Soft Clip, plus one-pole warmth filter.
6. **Stereo Processing** — Mid/Side width control, mid/side trim, mono-compatible sub-120 Hz bass, and phase correlation meter.
7. **Reverb (Optional)** — Preallocated stereo Schroeder/Freeverb comb + allpass network (Room, Hall, Plate, Ambient).
8. **Compressor (Optional)** — Soft-knee (3 dB) peak/envelope compressor with attack, release, ratio, threshold, and makeup gain.
9. **Vinyl Texture (Optional)** — Lock-free xorshift32 subtle surface hiss + crackle generator.
10. **Safety Limiter** — Instantaneous-attack ceiling limiter (`-0.3 dBFS` default) with exponential release.
11. **Output Gain & Metering** — Atomic peak, RMS, gain reduction, and limiter-active snapshots.

## 3. Seamless Preset Transition Engine

- UI updates write to a double-buffered non-blocking config mailbox (`configSpin_` sequence guard).
- No mutexes, no allocations, and no file I/O occur inside `processInterleaved()`.
- Configurable **150–500 ms** smoothstep interpolation with logarithmic frequency ramping and sample-accurate gain smoothing eliminates clicks, pops, and abrupt loudness jumps.

## 4. Cross-Platform Path

`native/dsp_core/` has **zero Android UI dependencies** and compiles directly as a portable C++17 library for future targets:
- **Android:** Kotlin + Jetpack Compose + JNI (`libfable_dsp.so`)
- **Windows / macOS:** Reuse `native/dsp_core` directly with native host audio backends (WASAPI / CoreAudio)
- **iOS:** Wrap `DspEngine` inside an `AVAudioSourceNode` / Audio Unit v3
