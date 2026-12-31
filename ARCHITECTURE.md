# Somnia Architecture

Somnia (`com.example` namespace, `com.aistudio.somnia.kmqzrp` application ID, `minSdk = 24`, `targetSdk = 36`) is a single-activity, offline-first Android sound mixer built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore Preferences.

## System Overview

```text
MainActivity / SomniaApplication
  ├── UI (Compose + Navigation Compose)
  │     ├── OnboardingScreen (animated 3-page first-launch flow, Skip / Prev / Next)
  │     ├── MixScreen, NightClockScreen, InsightsSheet, SleepTimerSheet,
  │     │   LayerDetailSheet, MixToneSheet, BreathingGuideSheet ──▶ MixViewModel
  │     ├── AddSoundScreen, ColorNoisesScreen, NatureSoundsScreen (Nature / Cozy & Travel / Meditative)
  │     ├── BinauralScreen                                 ──▶ BinauralPresetsViewModel & MixViewModel
  │     ├── LocalAudioBrowserSheet                         ──▶ LocalAudioBrowserViewModel
  │     ├── PresetsScreen (tags, pins, JSON & QR share)    ──▶ PresetsViewModel & PresetQrDialog
  │     ├── FloatingBottomNavBar (suspended draggable pill) / NavigationRail (600.dp+)
  │     └── Settings screens (Appearance, Font, Playback [Bedtime + Sunrise], Audio [Crossfade], Support, About + Updates) ──▶ SettingsViewModel
  ├── Audio & Service Layer
  │     ├── SomniaAudioEngine ──▶ AmbientSynthesizer (256-frame slot-major sub-block mixer)
  │     │                     │     ├── ClassicAmbientVoices (35 classic compact block voices)
  │     │                     │     ├── AmbientDspVoices (16 rich ambient voices + dual-voice spatial thunder)
  │     │                     │     └── SleepDspVoices (30 sleep-focused compact block voices)
  │     │                     ├── LocalAudioController (MediaPlayer pool, pan + breathSync)
  │     │                     ├── AudioSessionCoordinator (AudioFocus + ACTION_AUDIO_BECOMING_NOISY)
  │     │                     ├── SleepTimerController (single & two-stage countdowns + fade-out multiplier)
  │     │                     ├── FocusTimerController (Focus/Break cycles + transition chimes)
  │     │                     ├── BedtimeScheduler / BedtimeReminderReceiver / BedtimeBootReceiver
  │     │                     └── SunriseScheduler / SunriseAlarmReceiver
  │     └── SomniaPlaybackService (Foreground mediaPlayback service + MediaSession + WakeLock + notification)
  ├── System Surfaces Layer
  │     ├── ExternalControlsUpdater (multi-listener callback registry for system surfaces)
  │     ├── SomniaQuickSettingsTileService (TileService)
  │     ├── SomniaMixWidgetProvider (resizable, paginated 2×1..4×3+ AppWidgetProvider)
  │     └── SomniaPresetsWidgetProvider (resizable, paginated 2×2..4×3+ preset board AppWidgetProvider)
  └── Persistence & Platform Layer
        ├── SomniaDatabase (Room v4: user_presets with tag/isPinned, binaural_presets, session_history)
        ├── PresetRepository / BinauralPresetRepository / SessionHistoryRepository
        ├── PresetShareCodec (JSON) / PresetQrCodec (ZXing QR card encode & Photo Picker decode)
        ├── SettingsRepository (DataStore Preferences: settings, onboarding flag & active_mix_snapshot)
        ├── LocalAudioBrowserRepository (MediaStore Downloads + OpenDocument)
        ├── AppUpdateRepository (optional GitHub Releases check + semantic version comparison)
        └── AppLocaleManager (API 33+ LocaleManager + API 24–32 context wrapping)
```

## Module & Package Structure

- **`com.example`**:
  - `SomniaApplication`: Manual dependency container instantiating `SettingsRepository`, `AppUpdateRepository`, Room `SomniaDatabase` (`somnia.db`, version `4` with `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4`), `PresetRepository`, `BinauralPresetRepository`, `SessionHistoryRepository`, `LocalAudioBrowserRepository`, and `SomniaAudioEngine`. Registers both `SomniaMixWidgetProvider` and `SomniaPresetsWidgetProvider` and keeps both bedtime and sunrise alarms synced with `settingsFlow`.
  - `MainActivity`: Wraps base context with `AppLocaleManager.wrapContext`, enables edge-to-edge (`enableEdgeToEdge()`), reconciles persisted system locale changes in `onResume()`, supports widget/notification/sunrise deep links (`EXTRA_OPEN_PRESETS`, `ACTION_GENTLE_FADE_IN`, `ACTION_SUNRISE_FADE_IN`), triggers optional background update checks, and hosts `SomniaTheme` + `OnboardingScreen` (until `has_completed_onboarding`) / `SomniaAppShell`.
- **`com.example.model`**:
  - `SoundModels.kt`: `SoundCategory` (6 buckets), `SoundType` (82 types: 12 noise, 31 nature, 23 cozy/travel, 14 meditative, 1 tone, 1 local), `BinauralSettings`, `BinauralPreset`, `BuiltInBinauralPresets`, `AmbientParameters`, `LocalAudioTrack`, `SoundLayer` (including per-layer `pan` `-1f..+1f` and `breathSync`), `PresetTag`, `MixPreset`, `SleepStage`, `StageTransitionTarget`, `StagedSleepConfig`, `SleepTimerState`, `FocusPhase`, `FocusConfig`, `FocusTimerState`, `TimerMode`, `BreathingPattern`, `LocalAudioSortOrder`, `SessionInsightType`, `SessionInsightItem`, `DailyInsightPoint`, `MixUsageSummary`, and `SleepFocusInsightsSummary`.
  - `SettingsModels.kt`: `AppLanguage` (10 native locales + `SYSTEM`), `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`, `AMOLED`), `AccentOption` (5 curated presets + `CUSTOM`), `AppFont` (15 bundled typefaces), `NightClockTint` (`AMBER`, `RED`, `SAGE`), and `AppSettings` (including `favoriteSoundTypes`, `autoCheckUpdates`, `masterWarmth`, `organicDrift`, `smoothCrossfadeEnabled`, `crossfadeSeconds`, `pinnedBuiltInPresetIds`, bedtime reminder fields, sunrise wake-up schedule/fade-in/preset fields, `nightClockTint`, and onboarding completion state).
  - `UiText.kt`: Resource-backed and raw UI message wrapper resolved against the active app locale.
- **`com.example.audio`**:
  - `AmbientSynthesizer`, `ClassicAmbientVoices`, `AmbientDspVoices`, & `SleepDspVoices`: Real-time stereo 16-bit PCM synthesis defaulting to `24 kHz` (`SAMPLE_RATE`, with `44.1 kHz` fallback) for all 81 generated sound types (80 procedural voices + stereo binaural beats). Renders in **slot-major `256`-frame L1-resident sub-blocks** dispatching to **compact per-voice methods (`≤ 1.6 KB` bytecode each)** so HotSpot C2 and Android ART compile every hot loop to native register-allocated code without hitting huge-method limits. Features:
    - `DspMath`: 4096-entry interpolated sine LUT, Padé soft-clipping, rate-compensated alpha/decay helpers, equal-power panning, organic exponential inter-arrival wait times (`nextOrganicWait`), and non-repeating motif selection (`pickNonRepeating`).
    - Control-rate modulation (`32`/`64`-sample chunks) for slow filter sweeps, LFOs, swells, vibrato, and `organicDrift` linear interpolation across sub-blocks; precomputed reciprocal brown-noise steps (zero per-sample float divisions); cached event pan gains and phase increments; and branchless steady-state mixer fast paths.
    - Dual-voice spatial thunder engine (`DISTANT_THUNDER` and `THUNDERSTORM`) with ITD delay line, head-shadow far-ear filtering, crack bandpass, low-mid rumble, 2nd-harmonic phone-speaker body, and horizon echo spawning with locals hoisted in `stepThunderVoiceBlock`.
    - Organic, non-repeating timing, pitch, timbre, and stereo placement across event-driven sounds, 3-voice droplet polyphony, one-shot `triggerLayerPreview(layerId)` triggers, master Warmth low-pass filtering, live Breathing Guide envelope modulation, Focus/breathing cue chimes, inline `XorShift32` PRNG, reusable `RenderSlot`s, and a zero-output silence fast-path.
  - `SomniaAudioEngine`: Central playback coordinator managing active layers, mix play/pause/stop, `triggerLayerPreview` (auto-starting playback if paused), gentle fade-in, optional smooth preset crossfade ramps (`crossfadeRampMultiplier`), per-layer `setLayerPan`/`setLayerBreathSync`, live breathing orb amplitude streaming (`setBreathingEnvelope`), local track mixing, audio focus, single-stage & staged sleep timers, focus timers + pre-break custom mix snapshot/restoration, `SessionHistoryRepository` logging, `awaitInitialRestore()` cold-start synchronization, external control updates, and debounced mix snapshot persistence.
    - **Screen-off synthesis resilience:** Dedicated non-reference-counted partial wake lock (`Somnia:SynthWakeLock`) acquired inside `SomniaSynthThread`, `8192`-frame (`~341 ms`) streaming blocks inside a `~2.4 s` deep ring buffer (halving wakeups/JNI writes to `~2.9/s`), and automatic fallback when an OEM deep-buffer route returns fewer than `framesPerBlock * 3` frames.
  - `LocalAudioController`: Manages per-layer looping `MediaPlayer` instances scaled directly by clamped `layer.volume * masterGain`, per-layer `breathSync` envelope scaling, and stereo L/R balance (`computeStereoVolumes`), skipping work when no local layers are active and deduplicating unchanged `MediaPlayer.setVolume()` Binder IPC calls.
  - `AudioSessionCoordinator`: Manages `AudioFocusRequest` (or legacy focus on API < 26), transient ducking (`0.35f`), focus-loss pause/auto-resume, and `AudioManager.ACTION_AUDIO_BECOMING_NOISY` headphone disconnect broadcasts.
  - `SleepTimerController` & `FocusTimerController`: Coroutine countdown controllers with synchronized `generation` tokens and `lock`s, supporting single-stage and two-stage sleep schedules (`STAGE_1 -> STAGE_2` with optional continuous `Hold` or timed fade-out), polling at `1 s` outside fade-out / final transition windows (`250 ms` during transitions), deduplicating constant `1f` fade callbacks, and restoring `timerFadeMultiplier = 1f` on manual cancellation or Stop.
  - `BedtimeScheduler`, `BedtimeReminderReceiver`, `SunriseScheduler`, `SunriseAlarmReceiver`, & `BedtimeBootReceiver`: Schedules daily Bedtime wind-down and Sunrise wake-up alarms (`AlarmManager.setAndAllowWhileIdle()`), posts localized notifications (after runtime `POST_NOTIFICATIONS` check) with gentle fade-in actions (`ACTION_GENTLE_FADE_IN` / `ACTION_SUNRISE_FADE_IN`), and reschedules both enabled alarms across `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED`.
  - `SomniaPlaybackService`: Foreground `mediaPlayback` service binding `MediaSession`, `Notification.MediaStyle`, `PlaybackLabelFormatter`, lockscreen/notification `Play`/`Pause`/`Stop` actions, `ACTION_GENTLE_FADE_IN` / `ACTION_SUNRISE_FADE_IN` / `ACTION_LOAD_PRESET` / `ACTION_SURPRISE_MIX` commands, partial `WakeLock`, screen-off `1 Hz` timer notification suppression (`ACTION_SCREEN_ON`/`ACTION_SCREEN_OFF`) with `NotificationManager.notify()` updates and metadata caching, notification swipe `deleteIntent`, and clean notification cancellation on teardown.
  - `SurpriseMixGenerator`: Curates balanced, non-clashing 2- to 3-layer mixes across the 82-sound catalog with updated collision groups and built-in binaural preset pairing.
  - `ExternalControlsUpdater`: Thread-safe `CopyOnWriteArrayList` callback registry decoupling the audio/preset layers from multiple `system/` widgets and Quick Settings tiles.
- **`com.example.system`**:
  - `SomniaQuickSettingsTileService`: `TileService` showing playing/paused/mix status and toggling playback (or launching `MainActivity` if no layers exist) after awaiting initial cold-start mix restore.
  - `SomniaMixWidgetProvider`, `SomniaPresetsWidgetProvider`, & `SomniaWidgetRenderer`: Shared widget renderer powering two event-driven (`updatePeriodMillis="0"`), fully resizable home-screen widgets using Android 12+ `SizeF` responsive `RemoteViews` maps (`xml-v31` `previewLayout` support) with API 24–30 `onAppWidgetOptionsChanged` fallback. Includes **per-widget preset pagination** (`ACTION_PAGE_PREV`, `ACTION_PAGE_NEXT`, `somnia_widget_prefs`, `WidgetPageSlice`) so arbitrarily many presets fit cleanly without clipping or breaking layout, plus highlighted active-preset borders.
- **`com.example.data`**:
  - `SomniaDatabase`: Room database (`version = 4`) with `PresetEntity` (`user_presets`, including `tag` and `isPinned`), `BinauralPresetEntity` (`binaural_presets`), `SessionHistoryEntity` (`session_history`), `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4`.
  - `PresetRepository`, `BinauralPresetRepository`, `SessionHistoryRepository` (with `InsightsCalculator` pure-JVM aggregation), & `PresetShareCodec` (`somnia-presets-v1` JSON).
  - `PresetQrCodec`: Uses ZXing (`com.google.zxing:core`) to encode share-ready poster-card QR bitmaps (saved under cache `qr_shares/` for scoped `FileProvider` sharing) and decode QR codes back from images picked via the zero-permission Android Photo Picker (`PickVisualMedia`).
  - `SettingsRepository`: Persists `AppSettings` (including `favorite_sound_types`, `has_completed_onboarding`, crossfade settings, sunrise alarm settings, and night clock tint) and `PersistedMixSnapshot` (`active_mix_snapshot`) in `somnia_prefs` DataStore Preferences.
  - `LocalAudioBrowserRepository`: Queries `MediaStore` for audio in `Downloads` (when granted `READ_MEDIA_AUDIO` or legacy `READ_EXTERNAL_STORAGE`) and inspects single-file URIs from `OpenDocument` (`takePersistableUriPermission` + `MediaMetadataRetriever`).
  - `AppUpdateRepository`: Queries `https://api.github.com/repos/JuggyBob/Somnia/releases/latest` over HTTPS using `HttpURLConnection`, treats `404` as `UpToDate`, compares semantic release tags via `AppVersionComparator`, resolves attached `.apk` download assets or release URLs, and handles offline/network failures gracefully.
  - `AppLocaleManager`: Manages in-app language selection across Android versions and constructs localized contexts for service notifications, widgets, tiles, reminders, and engine messages.
- **`com.example.ui`**:
  - `onboarding/OnboardingScreen.kt`: Calm, animated 3-page first-launch flow with **Skip**, **Previous**, and **Next** / **Get Started** controls honoring `LocalExpressiveAnimations`.
  - `navigation/FloatingBottomNavBar.kt` & `navigation/SomniaAppShell.kt`: Adaptive shell switching between the suspended, finger-draggable pill `FloatingBottomNavBar` (below `600.dp`, with `resolveNavIndexForX` RTL-aware scrubbing, haptics, and spring-animated capsule highlight) and `NavigationRail` (`600.dp+`), `@Serializable SomniaRoute` navigation graph, modal sheets, fullscreen `NightClockScreen` overlay, preset save/QR dialogs, and `UpdateReleaseDialog`.
  - `mix/`: `MixScreen`, `NightClockScreen`, `InsightsSheet`, `MixViewModel`, `SoundLayerCard`, `LayerDetailSheet` (stereo balance, Breath Sync, color-noise stereo width, **Preview sound event** trigger, header halo pulse, and animated pan reset), `MixToneSheet`, `BreathingGuideSheet`, and `SleepTimerSheet` (Sleep Timer, two-step Staged Sleep Schedules timeline, & Focus Mode).
  - `soundbrowser/`: `AddSoundScreen` (cross-category search, sound-count badges, and pinned **Favorites** section), `ColorNoisesScreen`, `NatureSoundsScreen` (hosting `NatureSoundsScreen`, `CozyTravelSoundsScreen`, and `MeditativeSoundsScreen`), `BinauralScreen`, `BinauralPresetsViewModel`, `LocalAudioBrowserSheet`, `LocalAudioBrowserViewModel`.
  - `presets/`: `PresetsScreen` (tag filters, pinning, JSON import/export/share), `PresetQrDialog` (QR card display, share & Photo Picker import), and `PresetsViewModel`.
  - `settings/`: Overview `SettingsScreen`, `AppearanceSettingsScreen`, `FontSettingsScreen`, `PlaybackSettingsScreen` (sleep timer defaults, Bedtime Wind-Down, & Sunrise Wake-Up), `AudioSettingsScreen` (ducking, pause on disconnect, smooth preset crossfades), `SupportSettingsScreen`, `AboutSettingsScreen` (Updates section + manual check + auto-check toggle), and `SettingsViewModel`.
  - `components/`: `BinauralControls`, `SomniaRows`, `SoundVisuals` (icon/subtitle helpers for all 82 sound types), and `UpdateReleaseDialog`.
  - `theme/`: `Color.kt`, `Theme.kt` (`SomniaTheme`, `LocalExpressiveAnimations`), and `Type.kt` (`buildSomniaTypography`).

## Core Behavioral Flows

### Mix Playback, Cold Start Restore & Explicit Stop vs Pause
- **Cold-start restore synchronization:** `SomniaAudioEngine` restores `PersistedMixSnapshot` asynchronously at startup and exposes `awaitInitialRestore()`. Foreground service commands, Gentle Fade-In, Focus Timer startup, `SomniaQuickSettingsTileService`, and `SomniaMixWidgetProvider` await this restore before inspecting layers so cold launches never overwrite or ignore the user's saved mix.
- **Pause** (`pause()`): Sets `_isPlaying = false`, fades `playFadeMultiplier` to `0f`, detaches the foreground notification (`STOP_FOREGROUND_DETACH`) unless a Focus Timer session is actively running (so break countdowns remain active with screen off), while keeping the notification and any active timer intact.
- **Stop** (`stop()` / `stopFromNotification()`, invoked via notification **Stop**, notification swipe dismissal, `MediaSession.Callback.onStop()`, or clearing all layers): Cancels `pauseReleaseJob`, clears any saved Focus pre-break mix snapshot, sets `_isPlaying = false` and `playFadeMultiplier = 0f`, calls `sleepTimerController.cancel()` and `focusTimerController.cancel()` to invalidate active timer coroutines and restore `timerFadeMultiplier = 1f`, abandons audio focus, releases `LocalAudioController` players, joins/stops `SomniaSynthThread`, and stops `SomniaPlaybackService` (canceling its notification in `onDestroy()`).

### Focus / Pomodoro Mix Transitions
- Starting a Focus session optionally loads a Focus preset (or keeps the active mix when `focusPresetId == null`) and begins counting focus and break phases.
- If a break preset (`breakPresetId`) is configured and the user chose to keep their current mix for focus, `SomniaAudioEngine` captures a `PersistedMixSnapshot` before applying the break preset and restores the user's custom mix cleanly when transitioning back to `FocusPhase.FOCUS`.

### Whole-Mix Presets vs Binaural Presets
- **Whole-mix presets (`MixPreset`)** capture the full list of `SoundLayer` entries, per-layer volumes, mute flags, ambient parameters, binaural settings, local track references, tag, and pin state. Loading a `MixPreset` replaces the mix and starts playback. Whole-mix presets can be backed up as `somnia-presets-v1` JSON or shared individually as scannable QR poster cards.
- **Binaural presets (`BinauralPreset`)** capture only `leftHz` and `rightHz`. Saving from `BinauralScreen` or `LayerDetailSheet` persists a `BinauralPreset` to `binaural_presets` without modifying the current mix or starting/pausing audio. Selecting a binaural preset applies its frequencies to the editor only (and clears any stale frequency input errors). When more than 4 binaural presets exist, `BinauralPresetSelector` switches to a 2×2 `HorizontalPager` with page dots and accessible previous/next controls.

### Localization & Typography Fallback
- Supported locales (`en`, `de`, `it`, `fr`, `es`, `pt-BR`, `zh-Hans`, `ja`, `hi`, `ru`) are declared in `app/src/main/res/xml/locales_config.xml` and translated across `res/values*/strings.xml` (`740` string keys per locale).
- On Android 13+ (API 33+), `AppLocaleManager` delegates to `LocaleManager.applicationLocales` so system App Language settings stay synchronized. On API 24–32, it stores the selected tag in `somnia_locale_prefs`, wraps contexts in `attachBaseContext`, and calls `Activity.recreate()`.
- Language rows render bundled vector flag badges (`app/src/main/res/drawable/ic_flag_*.xml`) so flag appearance never depends on the active app font's emoji glyph coverage.
- `app/src/main/res/font/` bundles 15 offline `.ttf` fonts. For scripts outside a chosen Latin/monospace typeface's glyph set (such as Devanagari, Simplified Chinese, Japanese, or Cyrillic), Android Compose falls back per glyph to system script fonts while `buildSomniaTypography()` adds `+3.sp` line height and `0.sp` letter spacing for `hi`, `zh`, and `ja` to prevent vertical clipping.

## Constraints & Known Limitations

- **Offline-first core with optional update check:** All audio synthesis, local file mixing, presets, QR generation/decoding, timers, breathing guides, and UI assets run locally without accounts, telemetry, or cloud sync. The only network call is the optional GitHub Releases check in `AppUpdateRepository` (user-triggerable manually and controllable via **Check automatically** in **Settings → About**).
- **Local audio URI permissions:** Tracks selected via `OpenDocument` rely on persistable URI permissions; if the underlying document provider revokes access or the file is deleted/moved, `SomniaAudioEngine` marks the layer unavailable rather than failing playback of other layers.
- **Release minification:** `isMinifyEnabled = false` is currently kept in `app/build.gradle.kts` until R8 keep rules for Compose/Room/DataStore/kotlinx.serialization/ZXing are verified on a physical release device.
- **Build & test environment:** Gradle `9.3.1` is configured via `gradle/wrapper/gradle-wrapper.properties`. Pure-JVM tests (`SomniaDspUnitTest`, `SomniaDspOptimizationTest`, `SomniaEngineBenchmarkTest`, `ExampleUnitTest`) run offline; Robolectric tests (`ExampleRobolectricTest`, `SomniaNewFeaturesRobolectricTest`) require access to Maven Central to download Android SDK artifacts on first run.
