# Changelog

All notable changes to Somnia will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Complete in-app localization across 10 languages (English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, and Русский) plus System default under **Settings → Appearance → Language**, with bundled vector flag badges, Android 13+ `LocaleManager` integration, API 24–32 configuration wrapping, and script-aware typography tuning.
- Dedicated binaural-only preset storage (`binaural_presets` Room table + `MIGRATION_1_2`) separate from full-mix presets (`user_presets`), allowing users to save, apply, and long-press delete standalone binaural frequency presets without modifying or starting the current mix.
- Horizontal 2×2 paging (`HorizontalPager`) with page dots and accessible previous/next controls when more than 4 binaural presets exist.
- Selectable offline font library with 15 bundled fonts (Plus Jakarta Sans default, Poppins, JetBrains Mono, Inter, Roboto, Lato, Montserrat, Nunito, Open Sans, Source Sans 3, DM Sans, Manrope, Merriweather, Lora, and Work Sans) via **Settings → Appearance → Font**.
- Dedicated **Support** subscreen in Settings with full-row external links to the creator's YouTube channels, GitHub, and portfolio, plus graceful fallback when no link handler is installed.
- App-wide calm navigation transitions across main tabs, sound category screens, Settings subscreens, layer list additions/removals, and sleep timer states, respecting both the in-app animation toggle and Android's reduced-motion system scale.
- Repository documentation (`ARCHITECTURE.md`, `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `THIRD_PARTY_LICENSES.md`), issue/PR templates, and GitHub Actions `Android CI` workflow.

### Fixed
- **Settings → Appearance** rows (**Language**, **Theme**, **Accent color**, and **Font**) now share consistent row height, vertical centering, leading/trailing alignment, chevron sizing, and unified narrow-screen/large-text reflow across all languages and fonts.
- Saving or selecting a binaural preset in binaural settings no longer saves the full mix, adds a binaural layer, or changes playback state.
- Explicit playback **Stop** (from notification action, notification swipe, or `MediaSession.Callback.onStop()`) now immediately cancels any active sleep timer and fade-out countdown cleanly, prevents delayed fade/finish callbacks, and ensures subsequent playback starts without resuming the canceled timer.
- Deleting the currently loaded mix preset clears its preset badge on the Mix screen immediately and on relaunch without interrupting active audio playback.
- Local audio picker sort controls use a compact dropdown trigger instead of awkward multi-line wrapping on narrow screens.
- Sleep timer duration presets (`15`, `30`, `45`, `60`, `90 min`) align in a single balanced row on standard phone widths and switch to a balanced 3+2 grid on narrow phones or large system font scales so `90 min` is never stranded alone.
- Monospace typography tuning (`JetBrains Mono`) and complex-script line height/spacing adjusted across Material 3 text styles for clean fit without clipping.
