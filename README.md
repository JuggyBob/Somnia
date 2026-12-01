<div align="center">

<h1 align="center">Somnia</h1>

<a href="https://github.com/JuggyBob/Somnia/releases/latest">
  <img src="https://img.shields.io/github/v/release/JuggyBob/Somnia?label=Download&color=2ea44f&style=flat&logo=github" alt="Latest release" />
</a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat&logo=android&logoColor=white" alt="Android 7.0+" />
<img src="https://img.shields.io/badge/Target%20SDK-36-3DDC84?style=flat" alt="Target SDK 36" />
<img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat&logo=kotlin&logoColor=white" alt="Kotlin + Jetpack Compose" />
<img src="https://img.shields.io/badge/License-MIT-D22128?style=flat" alt="MIT License" />

</div>

Somnia is an offline Android sound mixer for sleep, focus, and relaxation built with Kotlin and Jetpack Compose. Combine locally synthesized color noises, ambient nature soundscapes, stereo binaural beats, and audio files from your device—without accounts, analytics, or internet connectivity.

## Screenshots

<!-- Add your 6 screenshots to docs/screenshots/ using the filenames below (or update the paths). -->

| Mix | Add Sound | Binaural Beats |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-mix.png" alt="Somnia Mix screen" width="240" /> | <img src="docs/screenshots/02-add-sound.png" alt="Somnia Add Sound screen" width="240" /> | <img src="docs/screenshots/03-binaural-beats.png" alt="Somnia Binaural Beats screen" width="240" /> |
| **Sleep Timer** | **Mix Presets** | **Appearance & Languages** |
| <img src="docs/screenshots/04-sleep-timer.png" alt="Somnia Sleep Timer sheet" width="240" /> | <img src="docs/screenshots/05-presets.png" alt="Somnia Presets screen" width="240" /> | <img src="docs/screenshots/06-appearance.png" alt="Somnia Appearance and Language settings" width="240" /> |

## Features

- **Real-time procedural audio mixer (`AmbientSynthesizer`)**
  - **7 color noises:** White, Pink, Brown, Blue, Violet, Gray, and Green noise.
  - **10 nature & ambient soundscapes:** Rain, Light Rain, Distant Thunder (with optional thunder events), Ocean Waves, Flowing Stream, Wind, Night Ambience, Fire, Fan Hum, and Train Cabin.
  - **Tones & binaural beats:** Stereo-isolated left/right frequency synthesis with starting & user-saved binaural presets (with 2×2 horizontal paging when more than 4 presets exist) and fine-grained Hz controls.
  - **Per-layer controls:** Volume, mute/unmute, and sound-specific shaping parameters with soft-clipping stereo output.
- **Local device audio:** Browse downloaded audio with responsive search/sort controls or pick a single track via the Android system document picker without broad storage permissions.
- **Separate mix & binaural presets:** Built-in and user-saved full-mix presets (`MixPreset`) plus standalone binaural-only frequency presets (`BinauralPreset`) stored locally with Room. Deleting an active mix preset clears its name from the Mix screen without interrupting playback.
- **Sleep timer & playback service:** Sleep timer with balanced preset durations (`15`, `30`, `45`, `60`, `90 min`) and smooth fade-out, foreground `mediaPlayback` service with `MediaSession` controls, audio focus handling, automatic pause on headphone disconnect, and clean timer cancellation on explicit Stop.
- **10-language in-app localization:** Switch between System default and English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, or Русский under **Settings → Appearance → Language**, with bundled vector flag icons and Android 13+ system App Language sync.
- **Personalization & accessibility:**
  - Light, Dark, AMOLED true-black, and Follow-system themes with preset or custom accent colors.
  - **15 bundled offline fonts** (Plus Jakarta Sans default, Poppins, JetBrains Mono, Inter, Roboto, Lato, Montserrat, Nunito, Open Sans, Source Sans 3, DM Sans, Manrope, Merriweather, Lora, and Work Sans) with automatic per-glyph script fallback and CJK/Devanagari spacing tuning.
  - Calm Material 3 transitions that honor both the in-app animations setting and Android's reduced-motion setting.

## Architecture & Project Structure

For a detailed module, DSP, persistence, and lifecycle breakdown, see [ARCHITECTURE.md](ARCHITECTURE.md).

```text
app/src/main/java/com/example/
├── audio/          # Procedural stereo PCM DSP, MediaPlayer mixing, sleep timer, foreground service
├── data/           # Room v2 database, mix/binaural preset repos, DataStore settings, locale & MediaStore
├── model/          # Sound layers, mix & binaural presets, language/font catalogs, settings models
└── ui/
    ├── components/ # Shared rows, sliders, horizontally paged binaural preset grid, dialogs
    ├── mix/        # Mix screen, layer detail sheet, and sleep timer sheet
    ├── navigation/ # Navigation Compose shell & adaptive NavigationBar / NavigationRail
    ├── presets/    # Built-in and user full-mix preset management
    ├── settings/   # Settings overview, Appearance, Font picker, Playback, Audio, Support, About
    ├── soundbrowser/ # Category chooser, focused sound-type subscreens, binaural presets VM
    └── theme/      # Dynamic/custom Material 3 color schemes, script-aware typography, motion tokens
```

## Tech Stack

- **Language:** Kotlin (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`)
- **UI:** Jetpack Compose, Material 3, Navigation Compose (`kotlinx.serialization` routes)
- **Persistence:** Room + KSP (`version = 2`, mix & binaural presets), Jetpack DataStore Preferences (settings & active mix snapshot)
- **Build:** Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, JDK 17+

## Building & Running Tests

> Note: This repository uses `gradle/wrapper/gradle-wrapper.properties` (Gradle `9.3.1`) without a checked-in `gradlew` script. Open the project in Android Studio or run with Gradle `9.3.1` installed on your `PATH`. On a fresh clone, decode `debug.keystore.base64` once so `debugConfig` signing can locate `debug.keystore`.

```bash
# Decode the debug keystore on a fresh clone (gitignored)
base64 -d debug.keystore.base64 > debug.keystore

# Build debug APK
gradle :app:assembleDebug

# Run pure-JVM unit tests (DSP, sleep timer, presets, localization, typography & support metadata)
gradle :app:testDebugUnitTest --tests com.example.SomniaDspUnitTest --tests com.example.ExampleUnitTest
```

If running all unit tests in an environment with Maven Central access for Robolectric SDK artifacts:

```bash
gradle :app:testDebugUnitTest
```

## Creator & Support

- Main YouTube channel: <https://www.youtube.com/@juggybob>
- Coding YouTube channel: <https://www.youtube.com/@JuggyCode>
- GitHub: <https://github.com/JuggyBob>
- Website / portfolio: <https://juggybob.github.io>

## Licenses

- Project source code is licensed under the [MIT License](LICENSE).
- Bundled offline fonts and third-party notices are documented in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
