# Changelog

All notable changes to Somnia will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.1] - 2026-12-15\n\nPower and efficiency release — no UI changes. Audio synthesis now runs at a 24 kHz power-saving default (with automatic 44.1 kHz fallback), Android power-saving AudioTrack performance mode is enabled, and streaming buffers are enlarged (~170 ms blocks / ~512 ms ring buffer), cutting audio thread wakeups roughly 7×. Sound synthesis is much lighter: interpolated sine lookup table, Padé soft-clipping, inline XorShift32 noise, reusable per-block slots, silent-oscillator skips, and a fast zero-fill path when muted. Sleep/Focus timers poll at 1 second outside fade-out/transition windows, redundant gain/metadata IPCs are deduplicated, and 1 Hz notification countdown rebuilds pause while the screen is off.\n\n### Changed\n- **Power-saving audio output & deeper buffering:** 24 kHz default sample rate with 44.1 kHz fallback, PERFORMANCE_MODE_POWER_SAVING AudioTrack, ~170 ms blocks / ~512 ms ring buffer.\n- **Lighter synthesis:** sine LUT + interpolation, Padé soft-clip, XorShift32 noise (replacing per-sample sin/cos, tanh, Kotlin Random, and HashMap lookups), reusable slots, silent-skip and zero-fill fast paths.\n- **Fewer background wakeups:** 1 s timer polling outside transitions, deduplicated gain/MediaPlayer/metadata updates, screen-off notification rebuild suppression.\n\n## [1.1.0] - 2026-12-13

Release highlights since the earlier baseline (covering the expanded sound library, Add Sound search & favorites, curated "Surprise me" mixes, focus/sleep/breathing/system features, UI refinements, and bug fixes):

### Added
- **17 new procedural soundscapes (`AmbientSynthesizer`, `SoundType` — 36 total sounds, localized across all 10 languages):**
  - **Nature & Weather (+7, 14 total):** Rain on Roof, Heavy Downpour, Waterfall, Blizzard Wind, Rustling Leaves, Pond Frogs, and Summer Cicadas.
  - **Cozy, Home & Travel (+7 new, 10 total):** Pellet Stove (with periodic auger/blower hum and dropping pellet clicks), Washing Machine, Clock Tick, Heartbeat (with adjustable 45–80 BPM control), Airplane Cabin, Car in Rain, and Spaceship Hum.
  - **Meditative & Harmonic (+3, 3 total):** Singing Bowl, Wind Chimes, and Warm Drone Pad.
- **Mix Tone shaping (`MixToneSheet`):** Global **Master Warmth** low-pass warmth filter and **Organic Drift** subtle ambient modulation persisted via `SettingsRepository`.
- **Focus / Pomodoro Timer (`FocusTimerController`):** Configurable Focus/Break intervals, cycle counts (`2`, `4`, `6`, or continuous), optional phase transition chimes, and break pause or dedicated break preset selection.
- **Guided Breathing (`BreathingGuideSheet`):** Animated breathing orb with `4-7-8 Relax`, `4-4-4-4 Box`, and `5-5 Calm` patterns plus optional gentle inhale/hold/exhale chimes.
- **Bedtime Wind-Down & Gentle Fade-In (`BedtimeScheduler` & `BedtimeBootReceiver`):** Daily scheduled notification with a **Start Mix** gentle fade-in action (`5–120s`, `30s` default) using the active mix or a chosen preset, automatically rescheduled after device reboot, time/timezone changes, or app updates.
- **Preset Tags, Pinning & JSON Backup/Share (`PresetShareCodec` & `PresetsScreen`):** Tag full-mix presets (`General`, `Sleep`, `Study`, `Relax`), filter by tag, pin favorite built-in or user presets to the top, and export/import/share `somnia-presets-v1` JSON backups.
- **Android System Controls (`com.example.system`):** Quick Settings tile (`SomniaQuickSettingsTileService`) and interactive Home Screen widget (`SomniaMixWidgetProvider`) showing playback state, active timer badges, play/pause toggle, and top two pinned/featured presets.
- **GitHub Releases Update Checker (`AppUpdateRepository` & `UpdateReleaseDialog`):** Optional **Updates** section in **Settings → About** with manual **Check for updates** and a persisted **Check automatically** toggle querying `api.github.com/repos/JuggyBob/Somnia/releases/latest` (treating `404` / no releases as up-to-date, rendering Markdown release notes, and launching an external **Install update** intent).
- **Add Sound Search & Favorites (`AddSoundScreen`, `SettingsRepository`):** Instant cross-category sound search bar with clear action and calm empty state, sound-count badges per category, persisted star favorites (`favorite_sound_types` in DataStore), a dedicated **Favorites** section at the top of **Add Sound**, and one-tap favorite toggles on sound rows.
- **Curated "Surprise me" Mix Generator with Undo (`SurpriseMixGenerator`, `MixScreen`, `SomniaAudioEngine`):** Generates balanced, non-clashing 2- to 3-layer soundscapes from an inviting tonal button in the empty Mix state or the sparkle action in the active Mix top bar, paired with a Snackbar **Undo** action to restore the previous mix.
- **README Screenshot Layout:** Added a 6-slot screenshot gallery layout (`docs/screenshots/01-mix.png` – `06-appearance.png`) to `README.md`.

### Changed
- **Focus Timer & Save Preset Tag UI (`SleepTimerSheet` & `SavePresetDialog`):** Unified Focus Mode timer duration cards with the Sleep Timer visual style and upgraded the preset Category tag picker into a full-width bordered selector row with category icons.
- **Sound Browser Categories (`AddSoundScreen` & `NatureSoundsScreen`):** Reorganized synthetic categories from 2 lists (Color Noises + Nature) to 4 categories (**Color Noises**, **Nature & Weather**, **Cozy, Home & Travel**, and **Meditative & Harmonic**), moving Fireplace (`FIRE`), Fan Hum, and Train Cabin into **Cozy, Home & Travel**.
- **Room Database Schema (`SomniaDatabase`):** Upgraded database from version `2` to version `3` via non-destructive `MIGRATION_2_3`, adding `tag` and `isPinned` columns to `user_presets`, with built-in preset pin state stored in `SettingsRepository`.
- **Sleep Timer Sheet (`SleepTimerSheet`):** Expanded into a dual-mode sheet hosting both **Sleep Timer** (including custom `1–480 min` duration input) and **Focus Mode** tabs.
- **Playback Service, WakeLock & Audio Focus (`SomniaPlaybackService`, `AudioSessionCoordinator`):** Held a partial `WakeLock` and kept the foreground service active whenever audio is playing or a Focus timer session is running (including silent breaks), and resumed playback reliably after transient audio focus interruptions when enabled.
- **Local Audio Gain (`LocalAudioController`):** Switched per-layer `MediaPlayer` gain application to set clamped `layer.volume * masterGain` directly instead of stepping incrementally per sync.
- **Repository & Manifest Configuration:** Declared `RECEIVE_BOOT_COMPLETED` and unexported `BedtimeBootReceiver` in `AndroidManifest.xml`, and updated `README.md`, `ARCHITECTURE.md`, `SECURITY.md`, `CONTRIBUTING.md`, `THIRD_PARTY_LICENSES.md`, and `.github/PULL_REQUEST_TEMPLATE.md`.

### Fixed
- **Local audio playback volume cap:** Removed the single-step `0.45f` smoothing plateau and missing `onPrepared` gain sync in `LocalAudioController` so local device tracks play at their full target volume and master gain.
- **Cold-start restoration race conditions:** `SomniaAudioEngine` now awaits initial `PersistedMixSnapshot` restoration before starting Gentle Fade-In, Focus Timer sessions, Quick Settings tile toggles, or Home Screen widget updates, preventing saved mixes from being overwritten or ignored on cold start.
- **Focus Mode custom-mix preservation:** Choosing **Keep current mix** for Focus alongside a dedicated Break preset now snapshots and restores your custom mix when returning to Focus.
- **Foreground service & notification accuracy:** Promoted `SomniaPlaybackService` to foreground immediately on incoming commands to satisfy Android 8+ timing limits, synced foreground/paused state when audio focus is denied instead of showing a stuck "Playing" notification, and canceled any lingering notification when stopping playback.
- **Bedtime reminder permissions & locale formatting:** Added runtime `POST_NOTIFICATIONS` permission verification in `BedtimeReminderReceiver`, and replaced hardcoded `AM`/`PM` labels in **Settings → Playback** with device-locale `DateFormat.getTimeFormat()` formatting.
- **External controls refresh:** Renaming, tagging, pinning, deleting, or importing presets now triggers an immediate Home Screen widget and Quick Settings tile refresh.
- **Scrollable sheets/dialogs & binaural input errors:** Added vertical scrolling to `BreathingGuideSheet`, `MixToneSheet`, Playback settings dialogs, Preset tag/import dialogs, and `SavePresetDialog` for small screens/large fonts, and cleared stale numeric frequency errors whenever selecting a binaural preset.

## [Earlier Baseline]

### Added
- Complete in-app localization across 10 languages (English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, and Русский) plus System default under **Settings → Appearance → Language**, with bundled vector flag badges, Android 13+ `LocaleManager` integration, API 24–32 configuration wrapping, and script-aware typography tuning.
- Dedicated binaural-only preset storage (`binaural_presets` Room table + `MIGRATION_1_2`) separate from full-mix presets (`user_presets`), allowing users to save, apply, and long-press delete standalone binaural frequency presets without modifying or starting the current mix.
- Horizontal 2×2 paging (`HorizontalPager`) with page dots and accessible previous/next controls when more than 4 binaural presets exist.
- Selectable offline font library with 15 bundled fonts via **Settings → Appearance → Font**.
- Dedicated **Support** subscreen in Settings with full-row external links to the creator's YouTube channels, GitHub, and portfolio, plus graceful fallback when no link handler is installed.
- App-wide calm navigation transitions respecting both the in-app animation toggle and Android's reduced-motion system scale.
- Initial repository documentation (`ARCHITECTURE.md`, `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `THIRD_PARTY_LICENSES.md`), issue/PR templates, and GitHub Actions `Android CI` workflow.

### Fixed
- **Settings → Appearance** rows (**Language**, **Theme**, **Accent color**, and **Font**) share consistent row height, alignment, and narrow-screen/large-text reflow across all languages and fonts.
- Saving or selecting a binaural preset in binaural settings no longer saves the full mix, adds a binaural layer, or changes playback state.
- Explicit playback **Stop** cleanly cancels active sleep timers and fades without delayed callbacks, and prevents subsequent playback from resuming a canceled timer.
- Deleting the currently loaded mix preset clears its preset badge immediately and on relaunch without interrupting active audio playback.
- Local audio picker sort controls use a compact dropdown trigger instead of awkward multi-line wrapping on narrow screens.
- Sleep timer duration presets (`15`, `30`, `45`, `60`, `90 min`) align in a single balanced row on standard widths and switch to a balanced 3+2 grid on narrow phones or large font scales.
- Monospace typography tuning (`JetBrains Mono`) and complex-script line height/spacing adjusted across Material 3 text styles for clean fit without clipping.
