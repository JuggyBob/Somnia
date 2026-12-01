# Somnia Architecture

Somnia (`com.example` namespace, `com.aistudio.somnia.kmqzrp` application ID, `minSdk = 24`, `targetSdk = 36`) is a single-activity, offline-first Android sound mixer built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore Preferences.

## System Overview

```text
MainActivity / SomniaApplication
  ├── UI (Compose + Navigation Compose)
  │     ├── MixScreen, SleepTimerSheet, LayerDetailSheet   ──▶ MixViewModel
  │     ├── AddSoundScreen, ColorNoisesScreen, NatureSoundsScreen
  │     ├── BinauralScreen                                 ──▶ BinauralPresetsViewModel & MixViewModel
  │     ├── LocalAudioBrowserSheet                         ──▶ LocalAudioBrowserViewModel
  │     ├── PresetsScreen                                  ──▶ PresetsViewModel
  │     └── Settings screens (Appearance, Font, Playback, Audio, Support, About) ──▶ SettingsViewModel
  ├── Audio & Service Layer
  │     ├── SomniaAudioEngine ──▶ AmbientSynthesizer (AudioTrack PCM thread)
  │     │                     ├── LocalAudioController (MediaPlayer pool)
  │     │                     ├── AudioSessionCoordinator (AudioFocus + ACTION_AUDIO_BECOMING_NOISY)
  │     │                     └── SleepTimerController (countdown + fade-out multiplier)
  │     └── SomniaPlaybackService (Foreground mediaPlayback service + MediaSession + notification)
  └── Persistence & Platform Layer
        ├── SomniaDatabase (Room v2: user_presets, binaural_presets)
        ├── PresetRepository / BinauralPresetRepository
        ├── SettingsRepository (DataStore Preferences + active_mix_snapshot JSON)
        ├── LocalAudioBrowserRepository (MediaStore Downloads + OpenDocument)
        └── AppLocaleManager (API 33+ LocaleManager + API 24–32 context wrapping)
```

## Module & Package Structure

- **`com.example`**:
  - `SomniaApplication`: Manual dependency container instantiating `SettingsRepository`, Room `SomniaDatabase` (`somnia.db`, version `2` with `MIGRATION_1_2`), `PresetRepository`, `BinauralPresetRepository`, `LocalAudioBrowserRepository`, and `SomniaAudioEngine`.
  - `MainActivity`: Wraps base context with `AppLocaleManager.wrapContext`, enables edge-to-edge (`enableEdgeToEdge()`), reconciles persisted system locale changes in `onResume()`, and hosts `SomniaTheme` + `SomniaAppShell`.
- **`com.example.model`**:
  - `SoundModels.kt`: `SoundCategory`, `SoundType` (19 types: 7 color noises, 10 nature/ambient, `BINAURAL_BEATS`, `LOCAL_AUDIO`), `BinauralSettings`, `BinauralPreset`, `BuiltInBinauralPresets`, `AmbientParameters`, `LocalAudioTrack`, `SoundLayer`, `MixPreset`, `SleepTimerState`, and `LocalAudioSortOrder`.
  - `SettingsModels.kt`: `AppLanguage` (10 native locales + `SYSTEM`), `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`, `AMOLED`), `AccentOption` (5 curated presets + `CUSTOM`), `AppFont` (15 bundled typefaces), and `AppSettings`.
  - `UiText.kt`: Resource-backed and raw UI message wrapper resolved against the active app locale.
- **`com.example.audio`**:
  - `AmbientSynthesizer`: Real-time 44.1 kHz stereo 16-bit PCM synthesis for all generated sound types with per-layer exponential gain smoothing, double-precision phase accumulators for binaural tones, and a master `tanh` soft-clipping limiter.
  - `SomniaAudioEngine`: Central playback coordinator managing active layers, mix play/pause/stop lifecycle, `SomniaSynthThread` (`AudioTrack.MODE_STREAM`), local track mixing, audio focus, sleep timer integration, active preset tracking, and debounced mix snapshot persistence.
  - `LocalAudioController`: Manages per-layer looping `MediaPlayer` instances scaled by `playFadeMultiplier * duckMultiplier * timerFadeMultiplier`, handling prepare/error callbacks cleanly.
  - `AudioSessionCoordinator`: Manages `AudioFocusRequest` (or legacy focus on API < 26), transient ducking (`0.35f`), focus-loss pause/auto-resume, and `AudioManager.ACTION_AUDIO_BECOMING_NOISY` headphone disconnect broadcasts.
  - `SleepTimerController`: Coroutine countdown controller with a synchronized `generation` token and `lock` so manual cancellation or explicit playback Stop (`cancel()`) clears timer state immediately and prevents any delayed fade or finish callbacks from running afterward.
  - `SomniaPlaybackService`: Foreground `mediaPlayback` service binding `MediaSession`, `Notification.MediaStyle`, `PlaybackLabelFormatter`, lockscreen/notification `Play`/`Pause`/`Stop` actions, notification swipe `deleteIntent`, and an `isStopping` guard during explicit teardown.
- **`com.example.data`**:
  - `SomniaDatabase`: Room database (`version = 2`) with `PresetEntity` (`user_presets`), `BinauralPresetEntity` (`binaural_presets`), and non-destructive `MIGRATION_1_2`.
  - `PresetRepository`: Combines 5 built-in `MixPreset`s (`BuiltInPresets`) with Room-stored custom mix presets serialized via `kotlinx.serialization`, emitting `deletedPresetIds` so `SomniaAudioEngine` clears active preset badges when a loaded preset is deleted without interrupting playback.
  - `BinauralPresetRepository`: Combines 4 built-in `BinauralPreset`s (`BuiltInBinauralPresets`) with Room-stored user binaural presets (`binaural_presets`).
  - `SettingsRepository`: Persists `AppSettings` and `PersistedMixSnapshot` (`active_mix_snapshot`) in `somnia_prefs` DataStore Preferences.
  - `LocalAudioBrowserRepository`: Queries `MediaStore` for audio in `Downloads` (when granted `READ_MEDIA_AUDIO` or legacy `READ_EXTERNAL_STORAGE`) and inspects single-file URIs from `OpenDocument` (`takePersistableUriPermission` + `MediaMetadataRetriever`).
  - `AppLocaleManager`: Manages in-app language selection across Android versions and constructs localized contexts for service notifications and engine error messages.
- **`com.example.ui`**:
  - `navigation/SomniaAppShell.kt`: Adaptive shell (`NavigationBar` below `600.dp`, `NavigationRail` at `600.dp+`), `@Serializable SomniaRoute` navigation graph, modal sheets (`SleepTimerSheet`, `LayerDetailSheet`, `LocalAudioBrowserSheet`), and separate save dialogs for whole-mix vs binaural-only presets.
  - `mix/`: `MixScreen`, `MixViewModel`, `LayerDetailSheet`, `SleepTimerSheet` (single balanced row on standard screens, 3+2 grid on narrow widths/large font scales).
  - `soundbrowser/`: `AddSoundScreen` category router, `ColorNoisesScreen`, `NatureSoundsScreen`, `BinauralScreen`, `BinauralPresetsViewModel`, `LocalAudioBrowserSheet`, `LocalAudioBrowserViewModel`.
  - `presets/`: `PresetsScreen` and `PresetsViewModel`.
  - `settings/`: Overview `SettingsScreen`, `AppearanceSettingsScreen` (unified aligned rows for Language, Theme, Accent color, Font + Expressive motion toggle), `FontSettingsScreen`, `PlaybackSettingsScreen`, `AudioSettingsScreen`, `SupportSettingsScreen`, `AboutSettingsScreen`, and `SettingsViewModel`.
  - `components/`: `BinauralControls` (preset grid + horizontal 2×2 `HorizontalPager` for >4 presets, slider/numeric frequency controls, custom preset long-press deletion), `SoundVisuals` (`SavePresetDialog`, icon/subtitle helpers), `LabeledSliderControl`, and `SettingsComponents`.
  - `theme/`: `Color.kt`, `Theme.kt` (`SomniaTheme`, `LocalExpressiveAnimations` respecting both user toggle and `ANIMATOR_DURATION_SCALE`), and `Type.kt` (`buildSomniaTypography`).

## Core Behavioral Flows

### Mix Playback & Explicit Stop vs Pause
- **Pause** (`pause()`): Sets `_isPlaying = false`, fades `playFadeMultiplier` to `0f`, detaches the foreground notification (`STOP_FOREGROUND_DETACH`) while keeping the paused notification and any active sleep timer countdown intact (unless triggered by timer completion).
- **Stop** (`stop()` / `stopFromNotification()`, invoked via notification **Stop**, notification swipe dismissal, `MediaSession.Callback.onStop()`, or clearing all layers): Cancels `pauseReleaseJob`, sets `_isPlaying = false` and `playFadeMultiplier = 0f`, calls `sleepTimerController.cancel()` to invalidate active timer coroutines and restore `timerFadeMultiplier = 1f`, abandons audio focus, releases `LocalAudioController` players, joins/stops `SomniaSynthThread`, and stops `SomniaPlaybackService`. Starting playback again never resumes a stopped timer (it only starts a fresh timer if `defaultTimerMinutes > 0`).

### Whole-Mix Presets vs Binaural Presets
- **Whole-mix presets (`MixPreset`)** capture the full list of `SoundLayer` entries, per-layer volumes, mute flags, ambient parameters, binaural settings, and local track references. Loading a `MixPreset` replaces the mix and starts playback.
- **Binaural presets (`BinauralPreset`)** capture only `leftHz` and `rightHz`. Saving from `BinauralScreen` or `LayerDetailSheet` persists a `BinauralPreset` to `binaural_presets` without modifying the current mix or starting/pausing audio. Selecting a binaural preset applies its frequencies to the editor only. When more than 4 binaural presets exist, `BinauralPresetSelector` switches seamlessly to a 2×2 `HorizontalPager` with page dots and accessible previous/next controls.

### Localization & Typography Fallback
- Supported locales (`en`, `de`, `it`, `fr`, `es`, `pt-BR`, `zh-Hans`, `ja`, `hi`, `ru`) are declared in `app/src/main/res/xml/locales_config.xml` and translated across `res/values*/strings.xml`.
- On Android 13+ (API 33+), `AppLocaleManager` delegates to `LocaleManager.applicationLocales` so system App Language settings stay synchronized. On API 24–32, it stores the selected tag in `somnia_locale_prefs`, wraps contexts in `attachBaseContext`, and calls `Activity.recreate()`.
- Language rows render bundled vector flag badges (`app/src/main/res/drawable/ic_flag_*.xml`) so flag appearance never depends on the active app font's emoji glyph coverage.
- `app/src/main/res/font/` bundles 15 offline `.ttf` fonts. For scripts outside a chosen Latin/monospace typeface's glyph set (such as Devanagari, Simplified Chinese, Japanese, or Cyrillic), Android Compose falls back per glyph to system script fonts while `buildSomniaTypography()` adds `+3.sp` line height and `0.sp` letter spacing for `hi`, `zh`, and `ja` to prevent vertical clipping.

## Constraints & Known Limitations

- **Offline-only:** Somnia does not include accounts, telemetry, remote APIs, or cloud backup/sync. Custom presets and settings remain device-local (or subject to standard Android OS backup rules).
- **Local audio URI permissions:** Tracks selected via `OpenDocument` rely on persistable URI permissions; if the underlying document provider revokes access or the file is deleted/moved, `SomniaAudioEngine` marks the layer unavailable rather than failing playback of other layers.
- **Build & test environment:** Gradle `9.3.1` is configured without a checked-in `gradlew` script (`gradle` CLI is used directly). Pure-JVM tests (`SomniaDspUnitTest`, `ExampleUnitTest`) run offline; `ExampleRobolectricTest` requires access to Maven Central to download Robolectric Android SDK artifacts on first run.
