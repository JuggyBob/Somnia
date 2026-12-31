# Somnia

Somnia is an Android sound mixer for sleep, focus, and relaxation built with Kotlin and Jetpack Compose. Combine locally synthesized color noises, nature soundscapes, cozy indoor and travel ambiences, meditative harmonics, stereo binaural beats, and audio files from your device—with an offline-first audio core, no user accounts, and no analytics.

## Screenshots

<!-- Add your 6 screenshots to docs/screenshots/ using the filenames below (or update the paths). -->

| Mix | Add Sound | Binaural Beats |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-mix.png" alt="Somnia Mix screen" width="240" /> | <img src="docs/screenshots/02-add-sound.png" alt="Somnia Add Sound screen" width="240" /> | <img src="docs/screenshots/03-binaural-beats.png" alt="Somnia Binaural Beats screen" width="240" /> |
| **Sleep Timer** | **Mix Presets** | **Appearance & Languages** |
| <img src="docs/screenshots/04-sleep-timer.png" alt="Somnia Sleep Timer sheet" width="240" /> | <img src="docs/screenshots/05-presets.png" alt="Somnia Presets screen" width="240" /> | <img src="docs/screenshots/06-appearance.png" alt="Somnia Appearance and Language settings" width="240" /> |

## Features

- **Real-time procedural audio mixer (`AmbientSynthesizer` + `ClassicAmbientVoices` + `AmbientDspVoices` + `SleepDspVoices`) — 82 sound types across 6 categories**
  - **12 color & sleep noises:** White, Pink, Brown, Blue, Violet, Gray, Green, plus 5 sleep-tuned noises (**Pulsed Pink Noise**, **Deep Brown Rumble**, **Soft Velvet Noise**, **Warm Amber Noise**, and **Sleep Fan Noise**) — each with **Tone character** and adjustable **Stereo width** controls (where applicable).
  - **31 nature & weather soundscapes:** Steady Rain, Light Rain, Rain on Roof, Rain on Tent, Rain on Leaves, Rain on Window, Heavy Downpour, Distant Thunder, Rolling Storm (multi-stage spatial rolling thunder with delayed horizon echoes & optional thunder toggle), Ocean Waves, Gentle Surf, Flowing Stream, Glacier Stream, Waterfall, Misty Waterfall, Underwater Drift, Wind Through Trees, Blizzard Wind, Mountain Breeze, Desert Wind, Cedar Grove, Rustling Leaves, Forest Morning, Night Forest, Evening Meadow, Snowfall Night, Cave Dripping (with 3-tap echoed stone drops), Night Ambience, Pond Frogs, Summer Cicadas, and Campfire Night.
  - **23 cozy, home & travel ambiences:** Fireplace, Pellet Stove (organic auger hum + dropping pellet clicks), Fan Hum, Bedroom Box Fan, Air Purifier, Soft Humidifier, Washing Machine, Clock Tick, Heartbeat (45–80 BPM with subtle HRV variation), Womb Ambience, Cat Purring, Vinyl Crackle, Cozy Cafe, Quiet Library, Steam Radiator, Train Cabin, Sleeper Train, Night Subway, Airplane Cabin, Car in Rain, Sailboat Hull, Distant Harbor, and Spaceship Hum.
  - **14 meditative & harmonic textures:** Singing Bowl, Wind Chimes, Warm Drone Pad, Glass Harp, Soft Flute Drone, Temple Bells, Delta Isochronic, Theta Isochronic, Schumann Resonance, Breath Wave Pacer, Cello Drone, Tanpura Drone, Low Om Hum, and Solfeggio Drift.
  - **Tones & binaural beats:** Stereo-isolated left/right frequency synthesis (40–600 Hz, 0.5–40 Hz beat) with built-in & user-saved binaural presets (with 2×2 horizontal paging when more than 4 presets exist) and fine-grained Hz controls.
  - **Organic, non-repeating spatial synthesis:** Event-driven sounds (thunder, birds, crickets, frogs, temple bells, singing bowls, wind chimes, cave drips, clock ticks, pellet stove, sailboat creaks, cafe clinks, distant harbor foghorns, owl calls, page rustles) randomize timing, pitch, timbre, intensity, stereo panning, and start offsets so nothing feels rigidly looped overnight.
  - **Mix-level & per-layer shaping:** Per-layer volume, mute/unmute, stereo L/R panning, **Breath Sync** modulation, sound-specific controls, interactive **Preview sound event** triggers for sparse/event sounds, active layer wave indicators, drag-reactive value pills, and global **Mix Tone** controls (**Master Warmth** low-pass warmth and **Organic Drift** subtle variation) with soft-clipping stereo output and optional smooth preset crossfades.
  - **Sound search, favorites & "Surprise me" mixes:** Filter all 82 sounds from **Add Sound**, star favorite sounds into a pinned top section, or generate cohesive 2- to 3-layer mixes in one tap with Snackbar **Undo**.
- **Local device audio:** Browse downloaded audio with search/sort controls or pick a single track via the Android system document picker without broad storage permissions, mixed cleanly alongside procedural layers with stereo panning and Breath Sync support.
- **Separate mix & binaural presets + JSON & QR code sharing:**
  - Built-in (`5`) and user-saved full-mix presets (`MixPreset`) plus standalone binaural-only frequency presets (`BinauralPreset`) stored locally in Room.
  - Tag presets (`General`, `Sleep`, `Study`, `Relax`), filter by tag, pin favorites to the top (the top pinned/featured presets surface directly on the home-screen widgets), and export/import or share backups via `somnia-presets-v1` JSON.
  - **Offline QR Code Sharing (`PresetQrCodec` + `PresetQrDialog`):** Render high-contrast, share-ready preset QR poster cards (via ZXing) to share with friends or import shared presets from saved QR images using the zero-permission Android Photo Picker (`PickVisualMedia`).
- **Sleep Timer, Staged Sleep Schedules, Focus / Pomodoro Mode & Guided Breathing:**
  - **Sleep Timer & Staged Sleep:** Quick presets (`15`, `30`, `45`, `60`, `90 min`) or custom `1–480 min` countdown with smooth configurable fade-out, plus two-stage **Staged Sleep Schedules** that automatically transition after falling asleep to another mix or binaural wave band (Delta, Theta, Alpha, or custom Hz) with timed fade-out or continuous **Hold** playback.
  - **Focus / Pomodoro Timer:** Configurable focus/break intervals (`2`, `4`, `6`, or continuous cycles), optional transition chimes, break pause or dedicated break preset with automatic restoration of your custom mix when returning to focus, and foreground service support across screen-off breaks.
  - **Guided Breathing:** Visual breathing orb (`4-7-8 Relax`, `4-4-4-4 Box`, `5-5 Calm`) with optional gentle phase chimes and live **Breath Sync** amplitude modulation for synced sound layers.
- **Floating Draggable Navigation & Simple Onboarding:**
  - **Suspended floating bottom navbar (`FloatingBottomNavBar`):** Pill-shaped floating navigation bar with animated active-tab highlighting, haptics, and continuous finger-drag scrubbing (drag across tabs and release to jump straight to that screen), paired with an adaptive `NavigationRail` on wide screens (`600.dp+`).
  - **First-launch onboarding (`OnboardingScreen`):** Clean, animated 3-page introduction with **Skip**, **Previous**, and **Next** / **Get Started** controls introducing sound mixing, timers/QR sharing, and battery-efficient overnight playback.
- **Bedside Night Clock, Sunrise Wake-Up, Bedtime Wind-Down & Insights:**
  - **Bedside Night Clock:** Fullscreen `#000000` AMOLED nightstand view from the Mix overflow menu with auto-hiding controls, `Amber`/`Red`/`Sage` tint presets, window brightness dimmer, timer/stage badge, and play/pause toggle.
  - **Sunrise Wake-Up & Bedtime Reminders:** Scheduled daily Bedtime wind-down reminders and **Sunrise Wake-Up** morning fade-in alarms (`30–300s` with selectable soundscape preset), automatically rescheduled across device reboots and time/timezone changes.
  - **Offline Sleep & Focus Insights:** Accessible directly from the Mix screen top bar with zero accounts or cloud telemetry—showing weekly totals, active day streak, 7-day stacked sleep/focus chart, top soundscapes, and recent session history.
- **Android Quick Settings Tile & Paginated Resizable Home-Screen Widgets:**
  - Play/pause or open Somnia from the Quick Settings shade, or use two event-driven, fully resizable home-screen widgets (**Somnia Mix** `2×1`–`4×3+` and **Somnia Presets** `2×2`–`4×3+`) with active-preset highlighting, per-widget preset pagination (`Prev`/`Next` across any number of presets without clipping), **Play/Pause**, **Surprise Mix**, and **Stop** controls.
- **Rock-Solid Screen-Off Playback & Overnight Power Efficiency:**
  - Foreground `mediaPlayback` service with `MediaSession` lockscreen/notification controls, audio focus handling, automatic pause on headphone disconnect, dedicated non-reference-counted partial wake lock inside the synth thread (`Somnia:SynthWakeLock`), `AudioTrack.PERFORMANCE_MODE_POWER_SAVING` (`24 kHz` default with `44.1 kHz` fallback), OEM deep-buffer fallback detection, `8192`-frame (`~341 ms`) streaming blocks inside a `~2.4 s` buffer, and screen-off notification countdown suppression.
  - Slot-major `256`-frame sub-block DSP architecture with compact per-voice methods (`≤ 1.6 KB` bytecode) unlocking full native JIT/ART compilation—**29.4× faster** across all 81 generated sounds and **54–65× faster** on 5-layer overnight sleep mixes compared to the unoptimized engine.
- **Optional GitHub Releases Update Checker:** Check manually or automatically on launch under **Settings → About → Updates** against `api.github.com/repos/JuggyBob/Somnia/releases/latest` (404 / no releases handled quietly as up-to-date; newer versions present Markdown release notes and launch the APK/release link in an external handler).
- **10-language in-app localization:** Switch between System default and English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, or Русский under **Settings → Appearance → Language** (`740` string keys with verified parity across all 10 locales), bundled vector flag icons, and Android 13+ system App Language sync.
- **Personalization & accessibility:**
  - Light, Dark, AMOLED true-black, and Follow-system themes with preset or custom accent colors.
  - **15 bundled offline fonts** (Plus Jakarta Sans default, Poppins, JetBrains Mono, Inter, Roboto, Lato, Montserrat, Nunito, Open Sans, Source Sans 3, DM Sans, Manrope, Merriweather, Lora, and Work Sans) with automatic per-glyph script fallback and CJK/Devanagari spacing tuning.
  - Calm Material 3 transitions that honor both the in-app animations setting and Android's reduced-motion setting.

## Architecture & Project Structure

For a detailed module, DSP, persistence, and lifecycle breakdown, see [ARCHITECTURE.md](ARCHITECTURE.md).

```text
app/src/main/java/com/example/
├── audio/          # Compact block-rendered stereo PCM DSP (81 generated voices: ClassicAmbientVoices, AmbientDspVoices, SleepDspVoices), curated mix generator, MediaPlayer mixing, timers, schedulers & service
├── data/           # Room v4 database, mix/binaural preset & session history repos, JSON & ZXing QR codecs, DataStore settings, updates, locale & MediaStore
├── model/          # Sound layers (82 types, pan & breathSync), mix & binaural presets, staged sleep, insights, language/font catalogs, settings models
├── system/         # Android Quick Settings TileService & paginated resizable Somnia Mix / Somnia Presets home-screen widgets
└── ui/
    ├── components/   # Shared rows, sliders, horizontally paged binaural preset grid, update & save dialogs
    ├── mix/          # Mix screen, layer detail sheet, mix tone sheet, breathing guide, sleep/staged/focus timer sheet, Night Clock & Insights sheet
    ├── navigation/   # Navigation Compose shell, suspended draggable FloatingBottomNavBar & adaptive NavigationRail
    ├── onboarding/   # Animated 3-page first-launch OnboardingScreen (Skip / Previous / Next)
    ├── presets/      # Built-in & user full-mix presets, tags, pinning, JSON backup import/export & PresetQrDialog
    ├── settings/     # Settings overview, Appearance, Font picker, Playback (Bedtime & Sunrise), Audio (Crossfade), Support, About & Updates
    ├── soundbrowser/ # Category chooser, sound-category subscreens, binaural presets VM, local audio browser
    └── theme/        # Dynamic/custom Material 3 color schemes, script-aware typography, motion tokens
```

## Tech Stack

- **Language:** Kotlin (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`)
- **UI:** Jetpack Compose, Material 3, Navigation Compose (`kotlinx.serialization` routes)
- **Persistence:** Room + KSP (`version = 4`, mix & binaural presets, offline session history), Jetpack DataStore Preferences (settings, onboarding flag & active mix snapshot)
- **Sharing & QR:** `kotlinx.serialization` JSON (`somnia-presets-v1`) + ZXing Core (`com.google.zxing:core`) with Android Photo Picker (`PickVisualMedia`)
- **System Integration:** Foreground `mediaPlayback` Service + `MediaSession`, `TileService`, paginated `AppWidgetProvider`, `AlarmManager` + `BOOT_COMPLETED` receiver
- **Build:** Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, JDK 17+

## Building & Running Tests

> Note: The repository is configured for Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`). You can run `gradle` directly if installed on your `PATH`, or `./gradlew` in environments where the wrapper script is provisioned. On a fresh clone, decode `debug.keystore.base64` once so `debugConfig` signing can locate `debug.keystore`.

```bash
# Decode the debug keystore on a fresh clone (gitignored)
base64 -d debug.keystore.base64 > debug.keystore

# Build debug APK
gradle :app:assembleDebug

# Run pure-JVM unit tests (DSP, optimization regression, timers, presets, QR/localization & benchmarks)
gradle :app:testDebugUnitTest --tests com.example.SomniaDspUnitTest --tests com.example.SomniaDspOptimizationTest --tests com.example.ExampleUnitTest

# Run the DSP synthesis benchmark (prints ms per 10s of 24 kHz stereo audio)
gradle :app:testDebugUnitTest --tests com.example.SomniaEngineBenchmarkTest --info
```

If running all 65 unit & Robolectric tests in an environment with Maven Central access for Robolectric SDK artifacts:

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
