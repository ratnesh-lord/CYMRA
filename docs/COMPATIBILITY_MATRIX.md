# CYMRA — Audio Source Feasibility & Compliance Matrix

FABLE strictly respects DRM, Android security boundaries, and music-service terms of service. It **never** uses root, Accessibility Services, hidden APIs, or unauthorized audio interception.

| Audio Source | Official API Availability | Playback Control | Raw Audio Access | Third-Party DSP Permitted | DRM Restricted | Status in FABLE |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **FABLE Local Player** (MP3, FLAC, WAV, AAC, OGG) | Media3 / ExoPlayer + MediaStore | Full | Yes (in-app PCM) | Yes | No | **Full FABLE DSP** (10-band EQ, filters, saturation, stereo, reverb, compressor, vinyl, limiter, live FFT) |
| **Built-in Sound Demo** | `AudioTrack` PCM Float | Full | Yes (in-app PCM) | Yes | No | **Full FABLE DSP** (48 kHz live harmonic pad loop for instant testing) |
| **Imported User Audio** (SAF Picker) | Storage Access Framework + Media3 | Full | Yes (in-app PCM) | Yes | No | **Full FABLE DSP** |
| **Compatible External Apps** (e.g. VLC exporting session) | `ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION` + `DynamicsProcessing` / `Equalizer` | Via MediaSession (optional) | No | Device & app dependent | Usually No | **Session EQ Only** (degrades gracefully if unsupported) |
| **Spotify** (`com.spotify.music`) | Web API / App Remote SDK | Metadata / remote control only | **No** | **No** | **Yes** | **Unsupported** (Notification Listener omitted for privacy & Play Protect safety) |
| **Apple Music** (`com.apple.android.music`) | MusicKit | Metadata / catalog / control only | **No** | **No** | **Yes** | **Detection Only** |
| **Amazon Music** (`com.amazon.mp3`) | No public raw-audio DSP API | Limited | **No** | **No** | **Yes** | **Detection Only** |
| **YouTube Music** | No public raw-audio DSP API | Limited | **No** | **No** | **Yes** | **Detection Only** |

## Key Android Platform Limits

1. **`AudioPlaybackCapture` (Android 10+):** Requires user consent AND the target app opting in (`ALLOW_CAPTURE_BY_ALL`). Major DRM streaming apps restrict or disable capture.
2. **Global Audio Session `0`:** Deprecated/unreliable on modern Android OEM pipelines and bypassed by native low-latency renderers (Oboe/AAudio) and direct USB DAC paths.
3. **Nothing Phone (2a) Routing:** Has stereo speakers, Bluetooth 5.3 (SBC/AAC/aptX/LDAC), and USB-C audio (no 3.5 mm jack). `AudioDeviceCallback` detects output changes dynamically and applies user-linked device presets.
