# Changelog

All notable changes to Somnia will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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

### Added
- Bedside Night Clock & AMOLED Dimmer: Fullscreen true-black (#000000) nightstand mode launched from the Mix top bar overflow menu, with auto-hiding controls, large clock, active sleep/stage countdown pill, quick play/pause, per-window brightness dimmer (restoring system brightness on exit), and persisted Amber, Red, and Sage tints.
- Staged Sleep Schedules: Two-stage sleep progression (Stage 1 · Fall asleep → Stage 2 · Deep phase) supporting either an automatic Binaural shift (Delta 2.5 Hz, Theta 5.5 Hz, Alpha 10 Hz, or custom beat frequency) or Switch mix preset swap, followed by a timed fade-out (30, 60, or 120 min) or ∞ Hold until stopped.
- Gentle Sunrise Wake-Up: Daily morning alarm via AlarmManager (with boot/time-change rescheduling), configurable in Settings → Playback with fade-in duration (30–300s), selectable wake-up soundscape, and an interactive Start fade-in notification.
- Per-Layer Stereo Panning & Breath Sync: Per-layer left/right stereo panning (-1f..+1f) with smooth constant-power panning in procedural audio and stereo balancing in local audio (keeping Binaural Beats centered to preserve L/R separation), compact L/R card badges, and a per-layer Breath Sync toggle linked to the Breathing Guide orb.
- Offline Sleep & Focus Insights: Local Room-backed session history (session_history, DB v3 → v4 migration) accessible from the Mix top bar, showing weekly sleep/focus totals, active streak, 7-day stacked bar chart, top soundscapes, recent sessions, and history clearing.
- Smooth Preset Crossfades & Audio Ducking: Optional Smooth preset crossfade (1s, 2s, 3s, 5s) in Settings → Audio that smoothly dips and raises volume across preset transitions and Stage 2 switches without clicks.
- 10-Language Localization: All new v1.2.0 strings and staged-schedule/accessibility labels translated across all 10 supported languages (en, de, es, fr, hi, it, ja, pt-BR, ru, zh-Hans).

### Changed
- Redesigned the staged sleep setup into a two-step timeline (Stage 1 card → After X min → ... connector pill → Stage 2 card) with clear step badges and live duration chips.
- Replaced the truncated Stage 2 binaural chip row with full, multi-line Delta / Theta / Alpha wave cards (Deep rest, Dreaming, Calm drift) and a clean beat-frequency stepper bar.
- Replaced the cramped corner dropdown in preset selector rows (for Stage 2 mix, Focus mix, and Break mix) with a full-width two-line row showing the selected preset's sound summary and a clean modal preset picker dialog.
- Fixed vertical icon alignment on the Sleep / Focus segmented mode switcher.

### Fixed
- Crossfade & mix-edit race fix: Cancelled in-flight preset crossfades and reset crossfade gain whenever layers are directly edited, muted, panned, removed, randomized (Surprise me), or restored.
- Staged Hold mode & active preset switching: Prevented loadPreset() from re-invoking play() while audio is already playing, stopping Stage 2 ∞ Hold transitions from silently starting defaultTimerMinutes or resetting active fade multipliers.
- Sunrise & Bedtime reliability: Cancelled conflicting sleep/focus timers when Sunrise or Bedtime fade-in starts, bypassed crossfading when switching to a Sunrise/Bedtime preset mid-playback, restricted background automatic Sunrise triggering to active foreground playback (isPlaying), and dismissed Sunrise/Bedtime notifications when their notification actions or launch intents are tapped.
- Night Clock battery optimization: Aligned Night Clock minute refreshes to exact minute boundaries (60_000L - (now % 60_000L)) instead of waking every second overnight, and guarded blank stage labels in the countdown pill.
- Insights accuracy & locale: Made the 7-day chart weekday formatter follow the in-app selected language and excluded invalid <= 0 min entries from total session counts.
- Staged UI defaults & accessibility: Aligned default Stage 2 duration (60 min) with its selectable tiles and gave the staged binaural -/+ stepper buttons full 48dp touch targets and localized content descriptions.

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
