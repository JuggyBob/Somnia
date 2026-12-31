# Contributing to Somnia

Thanks for your interest in contributing to Somnia! Somnia aims to stay calm, offline-first, accessible, and distraction-free. Please read [ARCHITECTURE.md](ARCHITECTURE.md) before making structural changes.

## Getting Started

1. Clone the repository and open it in Android Studio (JDK 17+, Android SDK 36), or use Gradle `9.3.1` from the command line.
2. On a fresh clone, decode `debug.keystore.base64` (`base64 -d debug.keystore.base64 > debug.keystore`) so `debugConfig` signing resolves cleanly.
3. Build the debug APK to confirm everything compiles cleanly:
   ```bash
   gradle :app:assembleDebug
   ```
4. Run the pure-JVM unit tests before opening a pull request:
   ```bash
   gradle :app:testDebugUnitTest --tests com.example.SomniaDspUnitTest --tests com.example.SomniaDspOptimizationTest --tests com.example.SomniaEngineBenchmarkTest --tests com.example.ExampleUnitTest
   ```
   (Run `gradle :app:testDebugUnitTest` to include Robolectric tests in `ExampleRobolectricTest` and `SomniaNewFeaturesRobolectricTest` when Maven Central access is available for Robolectric SDK jars.)

## Code & Design Expectations

- **Offline-first core:** Keep all audio synthesis, presets, timers, and settings fully functional offline. Do not introduce user accounts, telemetry/analytics, or mandatory network dependencies (only the optional GitHub Releases update check in **Settings → About** uses the network).
- **Accessibility & responsiveness:** Keep touch targets at least `48.dp`, include meaningful `contentDescription` values on icons/buttons, use `.sp` for text, ensure dialogs and sheets scroll gracefully at narrow widths and large system font scales, and respect `LocalExpressiveAnimations` (including Android's `ANIMATOR_DURATION_SCALE`).
- **Localization:** Add every user-facing string across all 10 supported locale `strings.xml` files (`values`, `values-de`, `values-it`, `values-fr`, `values-es`, `values-pt-rBR`, `values-b+zh+Hans`, `values-ja`, `values-hi`, `values-ru`) with matching positional format arguments. Keep `"Somnia"`, `"AMOLED"`, and font family proper names untranslated.
- **Typography & assets:** Bundle fonts locally in `app/src/main/res/font/` and document their license in `THIRD_PARTY_LICENSES.md`. Test legibility across all 15 selectable fonts and all 10 languages.
- **Focused UI & data separation:** Keep the `Mix` screen uncluttered, place secondary controls inside dedicated subscreens or modal sheets, preserve Room schema migrations cleanly (`SomniaDatabase` is at version `4`), and keep binaural-only presets (`BinauralPreset`) separate from full-mix presets (`MixPreset`).
- **DSP performance discipline:** Keep per-voice DSP render methods compact (under ~`2 KB` of JVM bytecode) inside sub-block dispatchers (`ClassicAmbientVoices`, `AmbientDspVoices`, `SleepDspVoices`) so ART/JIT compiles them cleanly to native code without hot-path interpretation overhead.
- **Tests:** Add or update unit tests in `app/src/test/java/com/example/` when changing DSP synthesis, timers, local mixing, preset storage/paging/QR sharing/backup, widget pagination, update version comparison, localization, settings models, or repository helpers.

## Pull Request Process

1. Create a feature branch from `main`.
2. Make focused, well-scoped commits.
3. Fill out the pull request template with what changed and what verification ran locally.
4. Ensure the `Android CI` GitHub Actions workflow (`Build & Unit Tests`) passes cleanly.

## Recommended GitHub Repository Settings (For Maintainers)

Once pushed to GitHub, consider enabling these repository protections under **Settings → Branches**:

- Protect the `main` branch.
- Require a pull request before merging.
- Require status checks to pass before merging (`Android CI / Build & Unit Tests`).
- Disable force pushes and accidental branch deletion on `main`.
