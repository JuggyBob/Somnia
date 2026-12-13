# Somnia Architecture

Somnia (`com.example` namespace, `com.aistudio.somnia.kmqzrp` application ID, `minSdk = 24`, `targetSdk = 36`) is a single-activity, offline-first Android sound mixer built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore Preferences.

## System Overview

```text
MainActivity / SomniaApplication
  ├── UI (Compose + Navigation Compose)
  │     ├── MixScreen, SleepTimerSheet, LayerDetailSheet, MixToneSheet, BreathingGuideSheet ──▶ MixViewModel
  │     ├── AddSoundScreen, ColorNoisesScreen, NatureSoundsScreen (Nature / Cozy & Travel / Meditative)
  │     ├── BinauralScreen                                 ──▶ BinauralPresetsViewModel & MixViewModel
  │     ├── LocalAudioBrowserSheet                         ──▶ LocalAudioBrowserViewModel
  │     ├── PresetsScreen (tags, pins, JSON backup/share)  ──▶ PresetsViewModel
  │     └── Settings screens (Appearance, Font, Playback & Bedtime, Audio, Support, About + Updates) ──▶ SettingsViewModel
  ├── Audio & Service Layer
  │     ├── SomniaAudioEngine ──▶ AmbientSynthesizer (AudioTrack PCM thread)
  │     │                     ├── LocalAudioController (MediaPlayer pool)
  │     │                     ├── AudioSessionCoordinator (AudioFocus + ACTION_AUDIO_BECOMING_NOISY)
  │     │                     ├── SleepTimerController (countdown + fade-out multiplier)
  │     │                     ├── FocusTimerController (Focus/Break cycles + transition chimes)
  │     │                     └── BedtimeScheduler / BedtimeReminderReceiver / BedtimeBootReceiver
  │     └── SomniaPlaybackService (Foreground mediaPlayback service + MediaSession + WakeLock + notification)
  ├── System Surfaces Layer
  │     ├── ExternalControlsUpdater (bridged callbacks from audio/preset layers)
  │     ├── SomniaQuickSettingsTileService (TileService)
  │     └── SomniaMixWidgetProvider (AppWidgetProvider)
  └── Persistence & Platform Layer
        ├── SomniaDatabase (Room v3: user_presets with tag/isPinned, binaural_presets)
        ├── PresetRepository / BinauralPresetRepository / PresetShareCodec
        ├── SettingsRepository (DataStore Preferences + active_mix_snapshot JSON)
        ├── LocalAudioBrowserRepository (MediaStore Downloads + OpenDocument)
        ├── AppUpdateRepository (optional GitHub Releases check + semantic version comparison)
        └── AppLocaleManager (API 33+ LocaleManager + API 24–32 context wrapping)
```

## Module & Package Structure

- **`com.example`**:
  - `SomniaApplication`: Manual dependency container instantiating `SettingsRepository`, `AppUpdateRepository`, Room `SomniaDatabase` (`somnia.db`, version `3` with `MIGRATION_1_2` and `MIGRATION_2_3`), `PresetRepository`, `BinauralPresetRepository`, `LocalAudioBrowserRepository`, and `SomniaAudioEngine`. Registers `SomniaMixWidgetProvider` and keeps bedtime alarms synced with `settingsFlow`.
  - `MainActivity`: Wraps base context with `AppLocaleManager.wrapContext`, enables edge-to-edge (`enableEdgeToEdge()`), reconciles persisted system locale changes in `onResume()`, supports widget/notification deep links (`EXTRA_OPEN_PRESETS`, `ACTION_GENTLE_FADE_IN`), triggers optional background update checks, and hosts `SomniaTheme` + `SomniaAppShell`.
- **`com.example.model`**:
  - `SoundModels.kt`: `SoundCategory` (6 buckets), `SoundType` (36 types: 7 color noises, 14 nature/weather, 10 cozy/home/travel including `PELLET_STOVE`, 3 meditative/harmonic, `BINAURAL_BEATS`, `LOCAL_AUDIO`), `BinauralSettings`, `BinauralPreset`, `BuiltInBinauralPresets`, `AmbientParameters`, `LocalAudioTrack`, `SoundLayer`, `PresetTag`, `MixPreset`, `SleepTimerState`, `FocusPhase`, `FocusConfig`, `FocusTimerState`, `TimerMode`, `BreathingPattern`, and `LocalAudioSortOrder`.
  - `SettingsModels.kt`: `AppLanguage` (10 native locales + `SYSTEM`), `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`, `AMOLED`), `AccentOption` (5 curated presets + `CUSTOM`), `AppFont` (15 bundled typefaces), and `AppSettings` (including `favoriteSoundTypes`, `autoCheckUpdates`, `masterWarmth`, `organicDrift`, `pinnedBuiltInPresetIds`, and bedtime schedule/fade-in fields).
  - `UiText.kt`: Resource-backed and raw UI message wrapper resolved against the active app locale.
- **`com.example.audio`**:
  - `AmbientSynthesizer`: Real-time 44.1 kHz stereo 16-bit PCM synthesis for all 35 generated sound types (plus master Warmth low-pass filtering, Organic Drift modulation, Focus transition chimes, and breathing cue chimes), using per-layer exponential gain smoothing, double-precision phase accumulators for binaural tones, and a master `tanh` soft-clipping limiter.
  - `SomniaAudioEngine`: Central playback coordinator managing active layers, mix play/pause/stop, gentle fade-in (`playWithGentleFadeIn` / `startGentleFadeInSuspended`), `SomniaSynthThread` (`AudioTrack.MODE_STREAM`), local track mixing, audio focus, sleep & focus timers, pre-break custom mix snapshot/restoration, `awaitInitialRestore()` cold-start synchronization, external control updates, and debounced mix snapshot persistence.
  - `LocalAudioController`: Manages per-layer looping `MediaPlayer` instances scaled directly by clamped `layer.volume * masterGain` (when playing and unmuted), handling prepare/error callbacks cleanly without partial attenuation plateaus.
  - `AudioSessionCoordinator`: Manages `AudioFocusRequest` (or legacy focus on API < 26), transient ducking (`0.35f`), focus-loss pause/auto-resume, and `AudioManager.ACTION_AUDIO_BECOMING_NOISY` headphone disconnect broadcasts.
  - `SleepTimerController` & `FocusTimerController`: Coroutine countdown controllers with synchronized `generation` tokens and `lock`s so manual cancellation or explicit playback Stop clears timer state immediately and prevents delayed fade or transition callbacks from running afterward.
  - `BedtimeScheduler`, `BedtimeReminderReceiver`, & `BedtimeBootReceiver`: Schedules daily bedtime alarms (`AlarmManager`), posts a localized notification (after runtime `POST_NOTIFICATIONS` check) with a **Start Mix** gentle fade-in action, and reschedules enabled alarms across `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED`.
  - `SomniaPlaybackService`: Foreground `mediaPlayback` service binding `MediaSession`, `Notification.MediaStyle`, `PlaybackLabelFormatter`, lockscreen/notification `Play`/`Pause`/`Stop` actions, `ACTION_GENTLE_FADE_IN` / `ACTION_LOAD_PRESET` commands, partial `WakeLock` held whenever audio is playing or a Focus timer session is active, notification swipe `deleteIntent`, and clean notification cancellation on teardown.
  - `SurpriseMixGenerator`: Curates balanced, non-clashing 2- to 3-layer mixes across bed, complementary texture, and optional accent groups (avoiding immediate repeats and pairing built-in binaural presets when selected).
  - `ExternalControlsUpdater`: Lightweight callback registry decoupling the audio/preset layers from `system/` widgets and Quick Settings tiles.
- **`com.example.system`**:
  - `SomniaQuickSettingsTileService`: `TileService` showing playing/paused/mix status and toggling playback (or launching `MainActivity` if no layers exist) after awaiting initial cold-start mix restore.
  - `SomniaMixWidgetProvider`: Home screen `AppWidgetProvider` displaying playback status, active sleep/focus timer badges, play/pause toggle, and up to two pinned/featured quick-launch presets.
- **`com.example.data`**:
  - `SomniaDatabase`: Room database (`version = 3`) with `PresetEntity` (`user_presets`, including `tag` and `isPinned`), `BinauralPresetEntity` (`binaural_presets`), `MIGRATION_1_2`, and `MIGRATION_2_3`.
  - `PresetRepository` & `PresetShareCodec`: Combines 5 built-in `MixPreset`s (`BuiltInPresets`) with Room-stored custom mix presets serialized via `kotlinx.serialization`, emits `deletedPresetIds` on deletion, and supports `somnia-presets-v1` JSON export/import.
  - `BinauralPresetRepository`: Combines 4 built-in `BinauralPreset`s (`BuiltInBinauralPresets`) with Room-stored user binaural presets (`binaural_presets`).
  - `SettingsRepository`: Persists `AppSettings` (including `favorite_sound_types` string set) and `PersistedMixSnapshot` (`active_mix_snapshot`) in `somnia_prefs` DataStore Preferences.
  - `LocalAudioBrowserRepository`: Queries `MediaStore` for audio in `Downloads` (when granted `READ_MEDIA_AUDIO` or legacy `READ_EXTERNAL_STORAGE`) and inspects single-file URIs from `OpenDocument` (`takePersistableUriPermission` + `MediaMetadataRetriever`).
  - `AppUpdateRepository`: Queries `https://api.github.com/repos/JuggyBob/Somnia/releases/latest` over HTTPS using `HttpURLConnection`, treats `404` as `UpToDate`, compares semantic release tags via `AppVersionComparator`, resolves attached `.apk` download assets or release URLs, and handles offline/network failures gracefully.
  - `AppLocaleManager`: Manages in-app language selection across Android versions and constructs localized contexts for service notifications, widgets, tiles, bedtime reminders, and engine messages.
- **`com.example.ui`**:
  - `navigation/SomniaAppShell.kt`: Adaptive shell (`NavigationBar` below `600.dp`, `NavigationRail` at `600.dp+`), `@Serializable SomniaRoute` navigation graph, modal sheets (`SleepTimerSheet`, `LayerDetailSheet`, `MixToneSheet`, `BreathingGuideSheet`, `LocalAudioBrowserSheet`), preset save dialogs, and `UpdateReleaseDialog`.
  - `mix/`: `MixScreen` (including **Surprise me** action with Snackbar undo), `MixViewModel`, `SoundLayerCard`, `LayerDetailSheet`, `MixToneSheet`, `BreathingGuideSheet`, and `SleepTimerSheet` (dual Sleep & Focus/Pomodoro tabs).
  - `soundbrowser/`: `AddSoundScreen` (cross-category search, sound-count badges, and pinned **Favorites** section), `ColorNoisesScreen`, `NatureSoundsScreen` (hosting `NatureSoundsScreen`, `CozyTravelSoundsScreen`, and `MeditativeSoundsScreen`), `BinauralScreen`, `BinauralPresetsViewModel`, `LocalAudioBrowserSheet`, `LocalAudioBrowserViewModel`.
  - `presets/`: `PresetsScreen` (tag filters, pinning, JSON import/export/share) and `PresetsViewModel`.
  - `settings/`: Overview `SettingsScreen`, `AppearanceSettingsScreen`, `FontSettingsScreen`, `PlaybackSettingsScreen` (sleep timer defaults + bedtime wind-down dialogs), `AudioSettingsScreen`, `SupportSettingsScreen`, `AboutSettingsScreen` (Updates section + manual check + auto-check toggle), and `SettingsViewModel`.
  - `components/`: `BinauralControls` (preset grid + horizontal 2×2 `HorizontalPager` for >4 presets, slider/numeric frequency controls, custom preset long-press deletion), `SomniaRows`, `SoundVisuals` (`SavePresetDialog`, icon/subtitle helpers), and `UpdateReleaseDialog` (Markdown-formatted release notes and external install intent).
  - `theme/`: `Color.kt`, `Theme.kt` (`SomniaTheme`, `LocalExpressiveAnimations` respecting both user toggle and `ANIMATOR_DURATION_SCALE`), and `Type.kt` (`buildSomniaTypography`).

## Core Behavioral Flows

### Mix Playback, Cold Start Restore & Explicit Stop vs Pause
- **Cold-start restore synchronization:** `SomniaAudioEngine` restores `PersistedMixSnapshot` asynchronously at startup and exposes `awaitInitialRestore()`. Foreground service commands, Gentle Fade-In, Focus Timer startup, `SomniaQuickSettingsTileService`, and `SomniaMixWidgetProvider` await this restore before inspecting layers so cold launches never overwrite or ignore the user's saved mix.
- **Pause** (`pause()`): Sets `_isPlaying = false`, fades `playFadeMultiplier` to `0f`, detaches the foreground notification (`STOP_FOREGROUND_DETACH`) unless a Focus Timer session is actively running (so break countdowns remain active with screen off), while keeping the notification and any active timer intact.
- **Stop** (`stop()` / `stopFromNotification()`, invoked via notification **Stop**, notification swipe dismissal, `MediaSession.Callback.onStop()`, or clearing all layers): Cancels `pauseReleaseJob`, clears any saved Focus pre-break mix snapshot, sets `_isPlaying = false` and `playFadeMultiplier = 0f`, calls `sleepTimerController.cancel()` and `focusTimerController.cancel()` to invalidate active timer coroutines and restore `timerFadeMultiplier = 1f`, abandons audio focus, releases `LocalAudioController` players, joins/stops `SomniaSynthThread`, and stops `SomniaPlaybackService` (canceling its notification in `onDestroy()`).

### Focus / Pomodoro Mix Transitions
- Starting a Focus session optionally loads a Focus preset (or keeps the active mix when `focusPresetId == null`) and begins counting focus and break phases.
- If a break preset (`breakPresetId`) is configured and the user chose to keep their current mix for focus, `SomniaAudioEngine` captures a `PersistedMixSnapshot` before applying the break preset and restores the user's custom mix cleanly when transitioning back to `FocusPhase.FOCUS`.

### Whole-Mix Presets vs Binaural Presets
- **Whole-mix presets (`MixPreset`)** capture the full list of `SoundLayer` entries, per-layer volumes, mute flags, ambient parameters, binaural settings, local track references, tag, and pin state. Loading a `MixPreset` replaces the mix and starts playback.
- **Binaural presets (`BinauralPreset`)** capture only `leftHz` and `rightHz`. Saving from `BinauralScreen` or `LayerDetailSheet` persists a `BinauralPreset` to `binaural_presets` without modifying the current mix or starting/pausing audio. Selecting a binaural preset applies its frequencies to the editor only (and clears any stale frequency input errors). When more than 4 binaural presets exist, `BinauralPresetSelector` switches to a 2×2 `HorizontalPager` with page dots and accessible previous/next controls.

### Localization & Typography Fallback
- Supported locales (`en`, `de`, `it`, `fr`, `es`, `pt-BR`, `zh-Hans`, `ja`, `hi`, `ru`) are declared in `app/src/main/res/xml/locales_config.xml` and translated across `res/values*/strings.xml`.
- On Android 13+ (API 33+), `AppLocaleManager` delegates to `LocaleManager.applicationLocales` so system App Language settings stay synchronized. On API 24–32, it stores the selected tag in `somnia_locale_prefs`, wraps contexts in `attachBaseContext`, and calls `Activity.recreate()`.
- Language rows render bundled vector flag badges (`app/src/main/res/drawable/ic_flag_*.xml`) so flag appearance never depends on the active app font's emoji glyph coverage.
- `app/src/main/res/font/` bundles 15 offline `.ttf` fonts. For scripts outside a chosen Latin/monospace typeface's glyph set (such as Devanagari, Simplified Chinese, Japanese, or Cyrillic), Android Compose falls back per glyph to system script fonts while `buildSomniaTypography()` adds `+3.sp` line height and `0.sp` letter spacing for `hi`, `zh`, and `ja` to prevent vertical clipping.

## Constraints & Known Limitations

- **Offline-first core with optional update check:** All audio synthesis, local file mixing, presets, timers, breathing guides, and UI assets run locally without accounts, telemetry, or cloud sync. The only network call is the optional GitHub Releases check in `AppUpdateRepository` (user-triggerable manually and controllable via **Check automatically** in **Settings → About**).
- **Local audio URI permissions:** Tracks selected via `OpenDocument` rely on persistable URI permissions; if the underlying document provider revokes access or the file is deleted/moved, `SomniaAudioEngine` marks the layer unavailable rather than failing playback of other layers.
- **Build & test environment:** Gradle `9.3.1` is configured via `gradle/wrapper/gradle-wrapper.properties`. Pure-JVM tests (`SomniaDspUnitTest`, `ExampleUnitTest`) run offline; `ExampleRobolectricTest` requires access to Maven Central to download Robolectric Android SDK artifacts on first run.
