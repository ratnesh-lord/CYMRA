# CYMRA — Feel Every Frequency

A modern, privacy-first Android audio enhancement application built with **Kotlin, Jetpack Compose, Material 3, Media3/ExoPlayer, Room, DataStore, Hilt, and a portable C++17 DSP engine (`native/dsp_core`)** — designed to be simple, fast, and great on the **Nothing Phone (2a)**.

## Highlights

- **Genuine Real-Time DSP Engine** — Full 10-band parametric/graphic EQ (RBJ biquads), Low/High/Notch filters, Tape/Tube/Soft-Clip saturation, Mid/Side stereo width with mono-safe bass, Schroeder/Freeverb-style stereo reverb (Room/Hall/Plate/Ambient), soft-knee compressor, optional vinyl texture, and a `-0.3 dBFS` safety limiter.
- **Portable Native C++17 Core** — `native/dsp_core/` compiles via NDK/CMake into `libfable_dsp.so` (`arm64-v8a` verified cleanly with NDK 28.2) with a mirrored pure-Kotlin fallback engine for JVM tests and CMake-less environments.
- **Zero-Click Preset Transitions** — Lock-free double-buffered mailbox with configurable **150–500 ms** smoothstep + logarithmic frequency interpolation.
- **22 Professionally Tuned Presets** across 4 categories:
  - *Cinematic:* Animated Epic, Animated Epic: Battle, Animated Epic: Emotional, Epic Orchestra, Heroic Atmosphere
  - *Lo-Fi:* Warm Lo-Fi, Vinyl Dreams, Rainy Afternoon
  - *Music Enhancement:* Vocal Clarity, Deep Bass, Acoustic Warmth, Studio Reference, Live Concert, Balanced Listening, Night Listening, Rock Arena
  - *Experimental:* Dreamscape, Underwater, Retro Tape, Midnight Drive, Cosmic Space, Dark Cinema
- **Instant Sound Demo** — Tap **Sound Demo** on Home to audition every preset immediately through a live 48 kHz harmonic chord synth — no MP3 import required.
- **6 Polished Screens** — Home, Explore Presets, Audio Studio (Simple DJ Rotary Knobs + A→B Preset Morphing **and** Pro 10-Band EQ + Analytical Curve + Effects), Preset Details, Custom Preset Builder, and Settings (Device Profiles, Compatibility Matrix, JSON Export/Import).
- **Real FFT Visualizer** — 5 modes (Spectrum Bars, Circular, Waveform, Neon Pulse, Cinematic) powered by a 1024-point Hann-windowed radix-2 FFT.
- **Honest Compliance** — Never fakes EQ processing on DRM-protected apps like Spotify, Apple Music, or Amazon Music. See [docs/COMPATIBILITY_MATRIX.md](docs/COMPATIBILITY_MATRIX.md).

## Build & Download APK Using GitHub Actions (Nothing Phone 2a)

1. Push this folder to a GitHub repository (`main` branch).
2. Open the **Actions** tab → **Build CYMRA Android APK**.
3. The workflow automatically:
   - Installs Android SDK 35, CMake 3.22.1, and NDK 27.0.12077973.
   - Compiles and runs the **C++ DSP Core unit tests**.
   - Runs the **Android JVM unit tests**.
   - Builds a **signed release APK** if you add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in **Settings → Secrets and variables → Actions** (otherwise builds `CYMRA-latest-debug.apk`).
   - Publishes the APK directly to your repository's **Releases → Latest** page and uploads it as an Actions artifact.
4. Download the APK directly from **Releases** on your **Nothing Phone (2a)** and install.

### About Google Play Protect Warnings
Sideloaded APKs built outside Google Play (especially debug builds) commonly trigger a Play Protect "unrecognized app" prompt. Adding release keystore secrets above removes the `debuggable` flag and keeps updates signed with a consistent identity. For zero Play Protect prompts on personal installs, distribute the signed release build through a Google Play Internal Testing track.

## Local Build & Tests

```bash
# Run Android unit tests (uses Kotlin DSP mirror if CMake is absent)
gradle testDebugUnitTest

# Build APK with native C++ DSP (requires Android SDK CMake 3.22.1 + NDK)
gradle assembleDebug -PenableNativeDsp=true
```

## Documentation

- [Architecture & DSP Specification](docs/ARCHITECTURE.md)
- [Audio Source Compatibility Matrix](docs/COMPATIBILITY_MATRIX.md)
