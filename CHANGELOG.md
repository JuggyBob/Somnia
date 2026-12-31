# Changelog

All notable changes to Somnia will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.4.0] - 2026-12-31

Release highlights expanding Somnia to 82 offline sounds (+30 scientifically grounded sleep soundscapes), rebuilding sparse event synthesis to be organic and non-repeating with spatial stereo motion, adding QR preset sharing, a finger-draggable suspended bottom navbar, animated onboarding, paginated home-screen widgets, fixing screen-off playback stuttering, and delivering a 29.4×–64.7× DSP engine battery optimization:

### Added
- **30 new sleep-focused procedural sounds (`SleepDspVoices`, `SoundType` — 82 total across 6 categories):**
  - **Color Noises (+5, 12 total):** Pulsed Pink Noise, Deep Brown Rumble, Soft Velvet Noise, Warm Amber Noise, and Sleep Fan Noise.
  - **Nature & Weather (+10, 31 total):** Rain on Leaves, Rain on Window, Misty Waterfall, Glacier Stream, Gentle Surf, Night Forest, Desert Wind, Cedar Grove, Evening Meadow, and Snowfall Night.
  - **Cozy, Home & Travel (+7, 23 total):** Womb Ambience, Bedroom Box Fan, Air Purifier, Soft Humidifier, Quiet Library, Sleeper Train, and Distant Harbor.
  - **Meditative & Harmonic (+8, 14 total):** Delta Isochronic, Theta Isochronic, Schumann Resonance, Breath Wave Pacer, Cello Drone, Tanpura Drone, Low Om Hum, and Solfeggio Drift.
- **Offline QR Preset Sharing (`PresetQrCodec`, `PresetQrDialog`):** Encode any preset into a shareable QR code card PNG under app cache `qr_shares/` via ZXing (`com.google.zxing:core`) and `FileProvider`, and import presets via the zero-permission Android Photo Picker (`PickVisualMedia`, downsampled with `MAX_DECODE_DIMENSION = 1280`)—requiring zero camera or broad storage permissions.
- **Suspended Floating Bottom Navigation Bar (`FloatingBottomNavBar`):** Pill-shaped floating bottom navbar with spring-animated active capsule highlight, tactile haptics, and RTL-aware finger drag-scrubbing (`resolveNavIndexForX`) that launches whichever destination you release on.
- **Animated App Onboarding (`OnboardingScreen`, `SettingsRepository`):** Clean 3-page welcome flow with expressive icons, animations, Skip button, Previous/Next controls, and Get Started action persisted via the `has_completed_onboarding` DataStore key.
- **Paginated Multi-Preset Widgets (`SomniaMixWidgetProvider`, `SomniaPresetsWidgetProvider`):** Added per-widget preset pagination (`ACTION_PAGE_PREV`, `ACTION_PAGE_NEXT`, `somnia_widget_prefs`, `WidgetPageSlice`, `computePageSlice`, `stepPage`) so large preset libraries browse cleanly across pages without overflowing or breaking widget layouts.
- **DSP Optimization & Feature Tests (`SomniaDspOptimizationTest`, `SomniaEngineBenchmarkTest`, `SomniaNewFeaturesRobolectricTest`):** Expanded test coverage to **65** `@Test` methods across 6 files (including 51 DSP unit tests, 6 optimization verification tests, 5 Robolectric feature tests, and 1 multi-layer engine benchmark).

### Changed
- **Organic Non-Repeating Spatial Synthesis (`AmbientDspVoices`, `ClassicAmbientVoices`, `SleepDspVoices`):** Eliminated predictable looping across sparse/event soundscapes (such as Distant Thunder, Rolling Storm, chimes, bells, drips, frogs, stove clicks, and vinyl crackle) by randomizing inter-event timing, pitch, timbre, initial start offsets, and stereo panning—including dual-voice spatial thunder with interaural time difference (ITD) and head-shadow filtering so strikes drift naturally across earbuds.
- **Localization:** Added 95 new strings (**740** total keys, up from 645) translated with parity across all 10 supported languages (`en`, `de`, `es`, `fr`, `hi`, `it`, `ja`, `pt-BR`, `ru`, `zh-Hans`).

### Performance
- **Overnight Battery & DSP Engine Overhaul (`AmbientSynthesizer`, `ClassicAmbientVoices`, `AmbientDspVoices`, `SleepDspVoices`, `SomniaAudioEngine`):**
  - Split oversized render methods into 256-frame slot-major sub-blocks dispatching to compact per-voice methods (`AmbientSynthesizer.renderFrames`: 22,747 B → 899 B; `AmbientDspVoices.renderNewVoice`: 14,063 B → max 1,618 B; `SleepDspVoices.render`: 10,553 B → all < 850 B) for full ART/JIT native compilation.
  - Added control-rate modulation (`32`/`64`-sample chunks), branchless `organicDrift` fast path, precomputed reciprocal brown-noise steps, cached event pan gains and phase increments, and hoisted `ThunderVoice` locals with safe recycle bailout.
  - Raised `SomniaAudioEngine` `framesPerBlock` from `4096` (~170 ms) to `8192` (~341 ms) in a ~2.4 s ring buffer, cutting wakeups and JNI writes in half (~2.9/s).
  - Measured benchmark (`ms` per 10 s of 24 kHz stereo audio):
    - Total across all 81 single procedural sounds: `49,266.236` → **`1,677.333` ms** (**29.4× faster**; average `608.225` → **`20.708` ms**).
    - `MIX_STORM_5L`: `3,865.469` → **`70.929` ms** (**54.5× faster**; drift + warmth overhead dropped from 9.1% to ~0%).
    - `MIX_NATURE_5L`: `3,057.614` → **`48.667` ms** (**62.8× faster**).
    - `MIX_WINDS_CAFE_5L`: `6,485.621` → **`100.167` ms** (**64.7× faster**).
    - `MIX_PEAK_EVENTS_5L`: `5,157.261` → **`87.900` ms** (**58.7× faster**).
    - `THUNDERSTORM`: `723.134` → **`33.239` ms** (**21.8× faster**).

### Fixed
- **Screen-off multi-layer audio stuttering (`SomniaAudioEngine`):** Acquired a dedicated non-reference-counted partial wake lock (`Somnia:SynthWakeLock`) inside `SomniaSynthThread`, expanded streaming block/ring buffer depth (`8192` frames / ~2.4 s), and added an OEM deep-buffer fallback when `track.bufferSizeInFrames < framesPerBlock * 3` so multi-layer mixes play smoothly after the screen turns off.
- **Unnatural repeating event cadence & flat earbud placement:** Fixed identical inter-event gaps and static centered panning on Distant Thunder and other event sounds so every strike varies organically in timing, character, and left/right spatial placement.
- **Multi-preset home-screen widget overflow:** Fixed widget layout breakage with large preset collections by introducing per-widget pagination controls.

## [1.3.0] - 2026-12-20

Release highlights delivering a major procedural audio engine upgrade across all 34 existing soundscapes, a dedicated multi-stage Distant Thunder engine, 16 new ambient sounds (52 total), expressive per-control settings and animations, full 10-language localization, and two truly resizable home-screen widgets:

### Added
- **16 new procedural ambient sounds (`AmbientDspVoices`, `SoundType` — 52 total sounds across 6 categories):**
  - **Nature & Weather (+7, 21 total):** Rain on Tent, Forest Morning, Mountain Breeze, Underwater Drift, Cave Dripping (with 2-tap stone echoes), Campfire Night, and Rolling Storm.
  - **Cozy, Home & Travel (+6, 16 total):** Cat Purring, Vinyl Crackle, Cozy Cafe, Sailboat Hull, Steam Radiator, and Night Subway.
  - **Meditative & Harmonic (+3, 6 total):** Glass Harp, Soft Flute Drone, and Temple Bells.
- **Modular DSP helpers (`AmbientDspVoices.kt`):** Extracted `DspMath`, `LayerDspState`, `RenderSlot`, and `AmbientDspVoices` so the expanded 50-voice procedural engine remains clean, power-efficient, and rate-compensated across `24 kHz` and `44.1 kHz`.
- **Interactive Preview Sound Event (`AmbientSynthesizer.triggerLayerPreview`, `SomniaAudioEngine`, `LayerDetailSheet`):** Added a **Preview sound event** button for 17 sparse/event soundscapes (including Distant Thunder, Rolling Storm, Singing Bowl, Wind Chimes, Temple Bells, Cave Dripping, Forest Morning, Pond Frogs, Pellet Stove, Clock Tick, Cozy Cafe, Sailboat Hull, Steam Radiator, Campfire Night, Underwater Drift, Vinyl Crackle, and Glass Harp) that auto-starts playback if paused and fires an immediate acoustic event.
- **Color Noise Stereo Width Control (`AmbientSynthesizer`, `LayerDetailSheet`):** Added a **Stereo width** slider (`secondary` parameter) across all 7 color noises (White, Pink, Brown, Blue, Violet, Gray, and Green) for adjustable L/R spaciousness.
- **Resizable Home-Screen Widgets (`SomniaMixWidgetProvider`, `SomniaPresetsWidgetProvider`, `SomniaWidgetRenderer`):**
  - Upgraded **Somnia Mix** to resize fluidly across Compact (`2×1`), Wide (`4×1`), Medium (`4×2` with 3 preset pills), and Expanded (`4×3+` with 6-preset `3×2` launcher grid, Stop, Surprise, and Play/Pause).
  - Added a second resizable **Somnia Presets** board widget (`2×2` 4-tile compact, `4×2` 6-tile grid, and `4×3+` expanded view).
  - Both widgets feature a subtle nocturnal indigo gradient, highlighted active-preset pill border, `ACTION_SURPRISE_MIX` and `ACTION_STOP` actions, Android 12+ `SizeF` responsive `RemoteViews` mapping with API 24–30 `onAppWidgetOptionsChanged` fallback, `xml-v31` `previewLayout` definitions, and event-driven updates (`updatePeriodMillis="0"`).
- **Control Animations & Active Feedback (`LayerDetailSheet`, `SoundLayerCard`, `SomniaRows`):** Added animated header icon halo pulse on event preview, `AnimatedVisibility` pan reset button, animated `MiniActiveWaveIndicator` bars on active sound layer cards, spring-animated favorite star toggling, and drag-reactive animated value pill badges on sliders (all honoring `LocalExpressiveAnimations`).
- **Expanded Unit Test Coverage (`SomniaDspUnitTest`):** Updated category counts (`7+21+16+6+1+1 = 52`) and `SurpriseMixGenerator` collision groups, added dedicated **Distant Thunder** / **Rolling Storm** audibility and immediate-preview verification, added a color-noise **Stereo width** L/R decorrelation test, and expanded periodic/parity checks across all 50 procedural sounds + binaural beats (`42/42` JVM unit tests passing).

### Changed
- **Upgraded All 34 Existing Procedural Sounds (`AmbientSynthesizer`):** Added 3-voice overlapping droplet polyphony with pitch chirps (rain layers & stream), stereo swell offsets and receding foam lag (ocean waves), stereo-offset wind sweeps, dual-voice night crickets, out-of-phase cicada chorus, blade-pass fan whoosh, synchronized washing-machine tumble splashes, woody clock escapement clicks, dual detuned airplane turbines, beating singing-bowl partials, 3-voice wind chime polyphony, and breathing low-pass modulation on Warm Drone Pad.
- **Service & Multi-Widget Coordination (`SomniaPlaybackService`, `ExternalControlsUpdater`, `SomniaApplication`):** Added `ACTION_SURPRISE_MIX` handling in `SomniaPlaybackService` and converted `ExternalControlsUpdater` to a `CopyOnWriteArrayList` so both widgets register and refresh independently.
- **Curated Surprise Mix Generator (`SurpriseMixGenerator`):** Added the 16 new sounds across bed, complementary texture, and subtle accent pools with updated non-clashing collision groups.
- **Staged Sleep Schedule Timeline UI (`SleepTimerSheet`):** Redesigned staged sleep setup into an intuitive two-step visual timeline with clearer Stage 1/Stage 2 cards and Hold vs. timed duration descriptions.
- **Localization:** Added 64 new strings (645 total keys) cleanly translated and parity-verified across all 10 supported languages (`en`, `de`, `es`, `fr`, `hi`, `it`, `ja`, `pt-BR`, `ru`, `zh-Hans`).

### Fixed
- **Distant Thunder audibility:** Rebuilt the thunder synthesizer into a multi-stage engine (soft initial crack bandpass → boosted low-mid brown rumble → subtle sub-bass + 2nd-harmonic swell for small phone speakers → delayed stereo-mirrored horizon echo), shortened the initial strike delay to `1.1–1.9s`, and auto-triggered a rumble within `0.45s` when toggling thunder events on.
- **Focus icon vertical alignment (`SleepTimerSheet`):** Centered the small Focus icon vertically inside the Sleep / Focus segmented button.
- **Preview one-shot safety (`AmbientSynthesizer`):** Cleared `slot.previewRequested` after sample 0 of each rendered block so triggered previews fire cleanly once instead of re-triggering on every sample in the buffer.
- **Breath Sync test isolation (`SomniaDspUnitTest`):** Isolated the unsynced layer check onto fresh synthesizer instances averaged over 1 second to eliminate pink-noise PRNG seed variance.

## [1.2.0] - 2026-12-15

Release highlights adding sleep-stage scheduling, bedside night ergonomics, gentle morning wake-up, spatial & breathing sound modulation, offline session insights, and smooth preset crossfading:

### Added
- **Bedside Night Clock & AMOLED Dimmer (`NightClockScreen`, `MixScreen`, `SettingsModels`):** Fullscreen true-black (`#000000`) nightstand mode launched from the Mix screen overflow menu with auto-hiding controls, large clock display, active sleep/stage countdown badge, quick play/pause, per-window brightness dimmer (`screenBrightness` save & restore), and persisted `Amber` / `Red` / `Sage` tint presets (`NightClockTint`).
- **Staged Sleep Schedules (`SleepTimerController`, `SleepTimerSheet`, `SomniaAudioEngine`):** Two-stage sleep progression allowing users to configure a Stage 1 duration (`Stage 1 · Fall asleep`) followed by an automatic Stage 2 transition (`BINAURAL_SHIFT` to Delta `2.5 Hz`, Theta `5.5 Hz`, Alpha `10 Hz`, or custom beat frequency, OR `PRESET` mix switch) with either a timed Stage 2 fade-out (`30`, `60`, `120 min`) or continuous `Hold` playback until stopped.
- **Gentle Sunrise Wake-Up Alarm (`SunriseScheduler`, `PlaybackSettingsScreen`, `SomniaAudioEngine`):** Daily morning alarm scheduling via `AlarmManager.setAndAllowWhileIdle()` and `BOOT_COMPLETED` / time-change rescheduling, featuring a **Sunrise Wake-Up** section in **Settings → Playback**, configurable fade-in duration (`30–300s`), selectable wake-up soundscape preset, and notification action for instant fade-in playback.
- **Per-Layer Stereo Panning & Breathing Sync (`AmbientSynthesizer`, `LocalAudioController`, `LayerDetailSheet`, `BreathingGuideSheet`, `SoundLayerCard`):**
  - Per-layer left/right stereo balance (`pan` `-1f..+1f`) using smoothed constant-power panning in procedural synthesis and stereo volume balancing in local audio playback (with binaural beats locked to centered L/R separation), plus compact `L`/`R` pan badges on sound layer cards.
  - Per-layer **Breath Sync** toggle modulating volume gently (`0.38f..1.0f`) in real time with the animated Guided Breathing orb envelope, cleanly resetting on sheet dismissal.
- **Offline Sleep & Focus Insights (`SessionHistoryEntity`, `SessionHistoryDao`, `SessionHistoryRepository`, `InsightsCalculator`, `InsightsSheet`):** Room-persisted offline session tracking triggered from the top bar **Insights** button on the Mix screen, displaying empty states, weekly sleep/focus KPI totals, active streak counter, stacked 7-day `Canvas` bar chart, top soundscapes breakdown, recent sessions list, and history clearing.
- **Smooth Preset Crossfades & Audio Ducking (`SomniaAudioEngine`, `AudioSettingsScreen`):** Optional persisted **Smooth preset crossfade** (`1s`, `2s`, `3s`, `5s`) that dips gain smoothly down and fades back up across preset swaps and Stage 2 transitions without pops or clicks.

### Changed
- **Room Database Schema (`SomniaDatabase`):** Upgraded database from version `3` to version `4` via non-destructive `MIGRATION_3_4` adding the `session_history` table and start-time index.
- **Settings Persistence (`SettingsRepository`, `AppSettings`):** Added DataStore keys for smooth crossfade toggle/duration, sunrise wake-up schedule/fade-in/preset, and bedside night clock tint.
- **Localization:** Translated all 66 new v1.2.0 strings cleanly across all 10 supported languages (`en`, `de`, `es`, `fr`, `hi`, `it`, `ja`, `pt-BR`, `ru`, `zh-Hans`).

## [1.1.0] - 2026-12-13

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
- **Overnight Battery & Power-Saving Audio Pipeline (`AmbientSynthesizer`, `SomniaAudioEngine`, `LocalAudioController`, `SleepTimerController`, `FocusTimerController`, `SomniaPlaybackService`):**
  - Switched procedural synthesis and `AudioTrack` output to a `24 kHz` power-saving default (with automatic `44.1 kHz` fallback if unsupported) and enabled `AudioTrack.PERFORMANCE_MODE_POWER_SAVING` on Android 8+.
  - Enlarged `AudioTrack` streaming blocks (`4096` frames) and ring buffer depth (~512 ms) to cut audio thread CPU wakeups ~7× during overnight runs, and eased gentle fade-in step cadence to `200 ms`.
  - Replaced per-sample `kotlin.math.sin`/`cos`, `tanh(Double)`, `kotlin.random.Random`, and per-sample `HashMap` lookups in `AmbientSynthesizer` with a 4096-entry interpolated sine LUT, Padé rational soft-clipper, inline `XorShift32` PRNG, reusable per-block `RenderSlot`s, inactive oscillator/filter skips, and a zero-output silence fast-path.
  - Reduced timer polling from `250 ms` to `1 s` outside fade-out / final transition windows, deduplicated constant `1f` fade and unchanged `MediaPlayer.setVolume()` IPCs, and suppressed `1 Hz` notification/`MediaSession` countdown rebuilds while the device screen is off (resuming live updates immediately when the screen turns on).
- **Repository & Manifest Configuration:** Declared `RECEIVE_BOOT_COMPLETED` and unexported `BedtimeBootReceiver` in `AndroidManifest.xml`, and updated `README.md`, `ARCHITECTURE.md`, `SECURITY.md`, `CONTRIBUTING.md`, `THIRD_PARTY_LICENSES.md`, and `.github/PULL_REQUEST_TEMPLATE.md`.

### Fixed
- **Local audio playback volume cap:** Removed the single-step `0.45f` smoothing plateau and missing `onPrepared` gain sync in `LocalAudioController` so local device tracks play at their full target volume and master gain.
- **Cold-start restoration race conditions:** `SomniaAudioEngine` now awaits initial `PersistedMixSnapshot` restoration before starting Gentle Fade-In, Focus Timer sessions, Quick Settings tile toggles, or Home Screen widget updates, preventing saved mixes from being overwritten or ignored on cold start.
- **Focus Mode custom-mix preservation:** Choosing **Keep current mix** for Focus alongside a dedicated Break preset now snapshots and restores your custom mix when returning to Focus.
- **Foreground service & notification accuracy:** Promoted `SomniaPlaybackService` to foreground immediately on incoming commands to satisfy Android 8+ timing limits, synced foreground/paused state when audio focus is denied instead of showing a stuck "Playing" notification, eliminated repeated `startForeground()` / `NotificationChannel` / `MediaSession` Binder IPCs on routine ticks, and canceled any lingering notification when stopping playback.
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
