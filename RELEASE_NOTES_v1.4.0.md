# Somnia v1.4.0

A major sound quality, sleep science, UX, reliability, and overnight battery-life update following [v1.3.0](https://github.com/JuggyBob/Somnia/releases/tag/v1.3.0).

## Highlights

- **30 New Sleep-Focused Sounds (82 Total):** Expanded the offline procedural engine from 52 to 82 sounds across all 6 categories, grounded in acoustic sleep research (pulsed/velvet/amber noises, soft rain textures, cozy hums, isochronic tones, Schumann resonance, breath pacing, and harmonic drones).
- **Organic, Non-Repeating Spatial Audio:** Rebuilt sparse event sounds—especially **Distant Thunder** and **Rolling Storm**—so every strike varies naturally in timing, pitch, timbre, start offset, and left/right earbud placement using dual-voice ITD/head-shadow spatialization.
- **Huge Overnight Battery Optimization (29.4×–64.7× Faster DSP):** Refactored the synthesis engine into compact sub-block voices with control-rate modulation and deeper buffers, dramatically reducing CPU time and wakeups on multi-layer mixes while preserving crisp stereo sound.
- **Screen-Off Playback Fix:** Resolved multi-layer stuttering that occurred ~10 seconds after turning the screen off by adding a dedicated synthesis partial wake lock, deeper `AudioTrack` buffers, and OEM deep-buffer fallback handling.
- **QR Preset Sharing, Floating Navbar, Onboarding & Paginated Widgets:** Share/import presets offline as QR cards, drag your finger across a new suspended floating bottom navbar to jump between tabs, welcome first-time users with a skippable 3-page animated onboarding flow, and browse large preset libraries directly inside resized home-screen widgets.
- **Complete 10-Language Localization:** Added 95 new strings (**740** total keys) translated across all 10 supported languages.

---

## What's New

### 30 New Sleep-Focused Soundscapes (82 Total)
- **Color Noises (+5, 12 total):** Pulsed Pink Noise, Deep Brown Rumble, Soft Velvet Noise, Warm Amber Noise, and Sleep Fan Noise.
- **Nature & Weather (+10, 31 total):** Rain on Leaves, Rain on Window, Misty Waterfall, Glacier Stream, Gentle Surf, Night Forest, Desert Wind, Cedar Grove, Evening Meadow, and Snowfall Night.
- **Cozy, Home & Travel (+7, 23 total):** Womb Ambience, Bedroom Box Fan, Air Purifier, Soft Humidifier, Quiet Library, Sleeper Train, and Distant Harbor.
- **Meditative & Harmonic (+8, 14 total):** Delta Isochronic, Theta Isochronic, Schumann Resonance, Breath Wave Pacer, Cello Drone, Tanpura Drone, Low Om Hum, and Solfeggio Drift.

### Organic Non-Repeating Spatial Synthesis
- **No more predictable waiting:** Sparse event sounds now randomize their initial start delay, inter-event spacing, pitch, and tonal character every time they fire so sleep mixes feel genuinely natural instead of looping.
- **True stereo placement across earbuds:** Added dual-voice spatial thunder with interaural time difference (ITD) and head-shadow filtering so distant rumbles and rolling storms drift organically across the stereo field.

### UI/UX, Sharing & Widgets
- **Offline QR Preset Sharing (`PresetQrCodec`, `PresetQrDialog`):** Export any preset as a clean, shareable QR code card PNG using ZXing (`com.google.zxing:core`) and `FileProvider`, and import QR cards using Android's zero-permission Photo Picker—no camera or broad storage permissions needed.
- **Suspended Floating Bottom Navbar (`FloatingBottomNavBar`):** Pill-shaped floating navigation bar with a spring-animated active highlight, subtle haptics, and RTL-aware finger drag-scrubbing to release directly onto your destination tab.
- **Simple Animated Onboarding (`OnboardingScreen`):** 3-page welcome experience with clear **Skip**, **Previous**, **Next**, and **Get Started** controls, expressive icons, and smooth transitions (remembered via DataStore).
- **Paginated Home-Screen Widgets (`SomniaMixWidgetProvider`, `SomniaPresetsWidgetProvider`):** Browse large preset collections smoothly across pages directly from **Somnia Mix** and **Somnia Presets** without overflowing or breaking widget layouts.

---

## Performance Benchmarks

Measured as milliseconds required to synthesize **10 seconds of 24 kHz stereo audio** on JVM (`SomniaEngineBenchmarkTest`):

| Benchmark | Before (v1.3.0 baseline) | After (v1.4.0) | Speedup |
| --- | ---: | ---: | ---: |
| All 81 procedural sounds (total) | `49,266.236 ms` | **`1,677.333 ms`** | **29.4×** |
| Single sound average | `608.225 ms` | **`20.708 ms`** | **29.4×** |
| `MIX_STORM_5L` (5-layer storm) | `3,865.469 ms` | **`70.929 ms`** | **54.5×** |
| `MIX_NATURE_5L` (5-layer nature) | `3,057.614 ms` | **`48.667 ms`** | **62.8×** |
| `MIX_WINDS_CAFE_5L` (5-layer cozy) | `6,485.621 ms` | **`100.167 ms`** | **64.7×** |
| `MIX_PEAK_EVENTS_5L` (peak events) | `5,157.261 ms` | **`87.900 ms`** | **58.7×** |
| `THUNDERSTORM` | `723.134 ms` | **`33.239 ms`** | **21.8×** |

Key engine changes behind the speedup:
- Split oversized render methods into 256-frame slot-major sub-blocks dispatching to compact per-voice methods (`ClassicAmbientVoices`, `AmbientDspVoices`, `SleepDspVoices` — down from `10.5–22.7 KB` to `≤ 1.6 KB` each) for optimal ART/JIT native compilation.
- Added `32`/`64`-sample control-rate modulation, branchless `organicDrift` fast path (drift + warmth overhead dropped from `9.1%` to `~0%`), precomputed reciprocal brown-noise steps, cached event pan gains/phase increments, and hoisted `ThunderVoice` locals with safe recycle bailout.
- Doubled `AudioTrack` block size from `4096` (~170 ms) to `8192` frames (~341 ms) inside a ~2.4 s ring buffer, cutting audio-thread wakeups and JNI writes in half (~2.9/s).

---

## Bug Fixes
- **Screen-off intermittent stuttering:** Fixed multi-layer audio drop-outs after turning the screen off by holding a dedicated non-reference-counted partial wake lock (`Somnia:SynthWakeLock`) on the synth thread, increasing block/ring buffer depth, and adding an OEM deep-buffer fallback.
- **Repetitive event cadence & centered thunder:** Fixed sparse event sounds repeating identically at uniform intervals and fixed thunder playing from the same stereo position.
- **Widget preset overflow:** Added per-widget pagination so users with many saved presets can page cleanly inside both home-screen widgets.

---

## Localization & Testing
- **10-Language Support:** Expanded from 645 to **740** localized strings across English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, and Русский with matching key parity.
- **65 Automated Tests (passing):** Covers 51 DSP synthesis tests (`SomniaDspUnitTest`), 6 DSP optimization verification tests (`SomniaDspOptimizationTest`), 5 Robolectric feature tests (`SomniaNewFeaturesRobolectricTest`), 1 engine benchmark (`SomniaEngineBenchmarkTest`), plus baseline unit and Robolectric tests.

---

## Upgrade Notes
- **Fully backward-compatible:** Existing Room database (`v4`), saved mix/binaural presets, session history, and settings migrate seamlessly with zero data loss.
- **Version metadata reminder:** `app/build.gradle.kts` is currently left untouched at `versionName = "1.3.0"` / `versionCode = 5`—bump to `versionName = "1.4.0"` and `versionCode = 6` before tagging and publishing the GitHub release.
- **Optional release optimization:** `isMinifyEnabled` is still `false` in `app/build.gradle.kts`; enabling `isMinifyEnabled = true` (with R8 keep-rule verification for Room/Kotlin Serialization/ZXing) is recommended for even smaller APKs and tighter release performance.

**Full Changelog:** https://github.com/JuggyBob/Somnia/compare/v1.3.0...v1.4.0
