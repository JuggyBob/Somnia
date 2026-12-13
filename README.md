# Somnia

Somnia is an Android sound mixer for sleep, focus, and relaxation built with Kotlin and Jetpack Compose. Combine locally synthesized color noises, nature soundscapes, cozy indoor and travel ambiences, meditative harmonics, stereo binaural beats, and audio files from your device—with an offline-first audio core, no user accounts, and no analytics.

## Screenshots

<!-- Screenshots captured from v1.1.0 on the SomniaAVD emulator (Android 16 / API 36, 1080x2400). -->

| Mix | Add Sound | Binaural Beats |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-mix.png" alt="Somnia Mix screen" width="240" /> | <img src="docs/screenshots/02-add-sound.png" alt="Somnia Add Sound screen" width="240" /> | <img src="docs/screenshots/03-binaural-beats.png" alt="Somnia Binaural Beats screen" width="240" /> |
| **Sleep Timer** | **Mix Presets** | **Appearance & Languages** |
| <img src="docs/screenshots/04-sleep-timer.png" alt="Somnia Sleep Timer sheet" width="240" /> | <img src="docs/screenshots/05-presets.png" alt="Somnia Presets screen" width="240" /> | <img src="docs/screenshots/06-appearance.png" alt="Somnia Appearance and Language settings" width="240" /> |

## Features

- **Real-time procedural audio mixer (`AmbientSynthesizer`) — 36 sound types across 6 categories**
  - **7 color noises:** White, Pink, Brown, Blue, Violet, Gray, and Green noise.
  - **14 nature & weather soundscapes:** Steady Rain, Light Rain, Rain on Roof, Heavy Downpour, Distant Thunder (with optional thunder events), Ocean Waves, Flowing Stream, Waterfall, Wind Through Trees, Blizzard Wind, Rustling Leaves, Night Ambience, Pond Frogs, and Summer Cicadas.
  - **10 cozy, home & travel ambiences:** Fireplace, Pellet Stove (periodic auger hum + dropping pellet clicks), Fan Hum, Washing Machine, Clock Tick, Heartbeat (45–80 BPM), Train Cabin, Airplane Cabin, Car in Rain, and Spaceship Hum.
  - **3 meditative & harmonic textures:** Singing Bowl, Wind Chimes, and Warm Drone Pad.
  - **Tones & binaural beats:** Stereo-isolated left/right frequency synthesis (40–600 Hz, 0.5–40 Hz beat) with built-in & user-saved binaural presets (with 2×2 horizontal paging when more than 4 presets exist) and fine-grained Hz controls.
  - **Mix-level & per-layer shaping:** Per-layer volume, mute/unmute, and sound-specific parameters plus global **Mix Tone** controls (**Master Warmth** low-pass warmth and **Organic Drift** subtle variation) with soft-clipping stereo output.
  - **Sound search, favorites & "Surprise me" mixes:** Filter all 36 sounds from **Add Sound**, star favorite sounds into a pinned top section, or generate cohesive 2- to 3-layer mixes in one tap with Snackbar **Undo**.
- **Local device audio:** Browse downloaded audio with search/sort controls or pick a single track via the Android system document picker without broad storage permissions, mixed cleanly alongside procedural layers.
- **Separate mix & binaural presets + backup/share:**
  - Built-in (`5`) and user-saved full-mix presets (`MixPreset`) plus standalone binaural-only frequency presets (`BinauralPreset`) stored locally in Room.
  - Tag presets (`General`, `Sleep`, `Study`, `Relax`), filter by tag, pin favorites to the top (the top two pinned/featured presets appear on the home screen widget), and export/import or share backups via `somnia-presets-v1` JSON.
- **Sleep Timer, Focus / Pomodoro Mode & Guided Breathing:**
  - **Sleep Timer:** Quick presets (`15`, `30`, `45`, `60`, `90 min`) or custom `1–480 min` countdown with smooth configurable fade-out and clean cancellation on explicit Stop.
  - **Focus / Pomodoro Timer:** Configurable focus/break intervals (`2`, `4`, `6`, or continuous cycles), optional transition chimes, break pause or dedicated break preset with automatic restoration of your custom mix when returning to focus, and foreground service support across screen-off breaks.
  - **Guided Breathing:** Visual breathing orb (`4-7-8 Relax`, `4-4-4-4 Box`, `5-5 Calm`) with optional gentle phase chimes.
- **Bedtime Wind-Down & System Controls:**
  - **Bedtime Reminder:** Daily scheduled notification with a **Start Mix** gentle fade-in action (`5–120s`, `30s` default) using your current mix or a chosen preset, automatically rescheduled across device reboots and time/timezone changes.
  - **Android Quick Settings Tile & Home Screen Widget:** Play/pause or open Somnia from the Quick Settings shade, or toggle playback, check active sleep/focus timers, and launch top presets from the home screen widget.
  - **Foreground Playback Service:** `mediaPlayback` service with `MediaSession` lockscreen/notification controls, audio focus handling, automatic pause on headphone disconnect, and partial wake lock during active playback or focus sessions.
- **Optional GitHub Releases Update Checker:** Check manually or automatically on launch under **Settings → About → Updates** against `api.github.com/repos/JuggyBob/Somnia/releases/latest` (404 / no releases handled quietly as up-to-date; newer versions present Markdown release notes and launch the APK/release link in an external handler).
- **10-language in-app localization:** Switch between System default and English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, or Русский under **Settings → Appearance → Language**, with bundled vector flag icons and Android 13+ system App Language sync.
- **Personalization & accessibility:**
  - Light, Dark, AMOLED true-black, and Follow-system themes with preset or custom accent colors.
  - **15 bundled offline fonts** (Plus Jakarta Sans default, Poppins, JetBrains Mono, Inter, Roboto, Lato, Montserrat, Nunito, Open Sans, Source Sans 3, DM Sans, Manrope, Merriweather, Lora, and Work Sans) with automatic per-glyph script fallback and CJK/Devanagari spacing tuning.
  - Calm Material 3 transitions that honor both the in-app animations setting and Android's reduced-motion setting.

## Architecture & Project Structure

For a detailed module, DSP, persistence, and lifecycle breakdown, see [ARCHITECTURE.md](ARCHITECTURE.md).

```text
app/src/main/java/com/example/
├── audio/          # Procedural stereo PCM DSP, curated mix generator, MediaPlayer mixing, timers, bedtime & foreground service
├── data/           # Room v3 database, mix/binaural preset repos, JSON backup codec, DataStore settings, updates, locale & MediaStore
├── model/          # Sound layers (36 types), mix & binaural presets, timers, language/font catalogs, settings models
├── system/         # Android Quick Settings TileService & AppWidgetProvider home screen widget
└── ui/
    ├── components/ # Shared rows, sliders, horizontally paged binaural preset grid, update & save dialogs
    ├── mix/        # Mix screen, layer detail sheet, mix tone sheet, breathing guide sheet, sleep/focus timer sheet
    ├── navigation/ # Navigation Compose shell & adaptive NavigationBar / NavigationRail
    ├── presets/    # Built-in & user full-mix presets, tags, pinning, and JSON backup import/export
    ├── settings/   # Settings overview, Appearance, Font picker, Playback & Bedtime, Audio, Support, About & Updates
    ├── soundbrowser/ # Category chooser, sound-category subscreens, binaural presets VM, local audio browser
    └── theme/      # Dynamic/custom Material 3 color schemes, script-aware typography, motion tokens
```

## Tech Stack

- **Language:** Kotlin (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`)
- **UI:** Jetpack Compose, Material 3, Navigation Compose (`kotlinx.serialization` routes)
- **Persistence:** Room + KSP (`version = 3`, mix & binaural presets), Jetpack DataStore Preferences (settings & active mix snapshot)
- **System Integration:** Foreground `mediaPlayback` Service + `MediaSession`, `TileService`, `AppWidgetProvider`, `AlarmManager` + `BOOT_COMPLETED` receiver
- **Build:** Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, JDK 17+

## Building & Running Tests

> Note: The repository is configured for Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`). You can run `gradle` directly if installed on your `PATH`, or `./gradlew` in environments where the wrapper script is provisioned. On a fresh clone, decode `debug.keystore.base64` once so `debugConfig` signing can locate `debug.keystore`.

```bash
# Decode the debug keystore on a fresh clone (gitignored)
base64 -d debug.keystore.base64 > debug.keystore

# Build debug APK
gradle :app:assembleDebug

# Run pure-JVM unit tests (DSP, timers, local mixing, presets, update comparator, localization, typography & support metadata)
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
