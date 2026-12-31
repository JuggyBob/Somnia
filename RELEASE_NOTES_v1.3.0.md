# Somnia v1.3.0

A major audio, customization, and home-screen widget update following [v1.2.0](https://github.com/JuggyBob/Somnia/releases/tag/v1.2.0).

## Highlights

- **16 New Ambient Sounds (52 Total):** Expanded the offline procedural library from 36 to 52 sounds across Nature & Weather, Cozy/Home & Travel, and Meditative & Harmonic categories.
- **All Existing Sounds Upgraded & Distant Thunder Fixed:** Re-engineered all 34 existing procedural soundscapes with richer stereo depth and polyphony, and rebuilt **Distant Thunder** so realistic rolling rumbles and horizon echoes play audibly and reliably.
- **Sound Previews, Stereo Width & Animations:** Added an interactive **Preview sound event** button, **Stereo width** control for all 7 color noises, and smooth per-control animations that respect your motion settings.
- **Two Resizable Home-Screen Widgets:** Upgraded **Somnia Mix** (`2×1` up to `4×3+`) and added a brand-new **Somnia Presets** board widget (`2×2` up to `4×3+`) with instant preset launching, active-preset highlighting, Play/Pause, Surprise Mix, and Stop controls.
- **Complete 10-Language Localization:** Every new sound, setting, preview action, and widget label is translated across all 10 supported languages.

---

## What's New

### New Procedural Soundscapes (+16)
- **Nature & Weather (21 total):** Rain on Tent, Forest Morning, Mountain Breeze, Underwater Drift, Cave Dripping (with echoed drops), Campfire Night, and Rolling Storm.
- **Cozy, Home & Travel (16 total):** Cat Purring, Vinyl Crackle, Cozy Cafe, Sailboat Hull, Steam Radiator, and Night Subway.
- **Meditative & Harmonic (6 total):** Glass Harp, Soft Flute Drone, and Temple Bells.

### Audio Engine Upgrades & Distant Thunder Fix
- **Fixed Distant Thunder:** Replaced the overly quiet rumble with a multi-stage engine featuring a soft distant crack, boosted low-mid rumble, subtle 2nd-harmonic body so it comes through clearly on phone speakers, and a delayed stereo-mirrored echo. Initial strikes play shortly after enabling (`1.1–1.9s`), and toggling thunder events on triggers a roll promptly.
- **Upgraded All 34 Existing Sounds:**
  - 3-voice overlapping droplet polyphony with subtle pitch chirps across rain layers and Flowing Stream.
  - Stereo swell offsets and receding foam lag on Ocean Waves, plus stereo-offset wind sweeps.
  - Dual-voice night crickets, undulating out-of-phase cicada chorus, blade-pass fan whoosh, synchronized washing-machine splashes, woody clock escapement clicks, dual detuned airplane turbines, beating singing-bowl partials, 3-voice wind chimes, and gentle low-pass breathing on Warm Drone Pad.
- **Color Noise Stereo Width:** All 7 color noises now include a **Stereo width** slider to shape mono-to-wide stereo immersion.
- **Expanded Surprise Mix Generator:** Curated random mixes now include all 16 new sounds with updated non-clashing collision groups.

### Controls, UI/UX & Animations
- **Preview Sound Event Button:** Audition sparse/event sounds (Distant Thunder, Rolling Storm, Singing Bowl, Wind Chimes, Temple Bells, Cave Dripping, Forest Morning, Pond Frogs, Pellet Stove, Clock Tick, Cozy Cafe, Sailboat Hull, Steam Radiator, Campfire Night, Underwater Drift, Vinyl Crackle, and Glass Harp) on demand—auto-starting playback if paused.
- **Expressive Motion Polish:** Added pulsing header icon halos during previews, animated pan-reset visibility, subtle animated audio wave indicators on active sound layer cards, spring-animated favorite stars, and drag-reactive animated slider value badges (all honoring the in-app animations setting and Android reduced motion).
- **Staged Sleep Schedule Polish:** Refined the staged sleep schedule sheet into a clearer two-step timeline UI and vertically centered the Focus icon in the Sleep / Focus toggle.

### Resizable Home-Screen Widgets
- **Somnia Mix (upgraded):** Resizes cleanly from a compact `2×1` play/pause bar and wide `4×1` transport strip to a `4×2` player with 3 preset pills and an expanded `4×3+` layout with a 6-preset grid plus **Stop**, **Surprise**, and **Play/Pause**.
- **Somnia Presets (new):** A dedicated resizable quick-launch preset board (`2×2` 4-tile compact, `4×2` 6-tile grid, and `4×3+` expanded layout) with active-preset highlighting and compact transport controls.
- Both widgets use event-driven updates only (`updatePeriodMillis="0"`) for zero background battery drain, with crisp dark indigo styling and Android 12+ responsive sizing (plus API 24–30 resize fallback).

### Localization & Reliability
- **10-Language Support:** Added 64 new strings (645 total keys) across English, Deutsch, Italiano, Français, Español, Português (Brasil), 简体中文, 日本語, हिन्दी, and Русский with verified key parity and valid XML formatting.
- **Test Coverage:** Expanded the pure-JVM DSP test suite to 42 passing tests covering all 52 sound types, `24 kHz` / `44.1 kHz` parity, **Distant Thunder** / **Rolling Storm** audibility and previews, color-noise stereo width, and updated collision groups.

---

## Upgrade Notes
- **Fully backward-compatible:** Existing saved presets, Room database (`v4`), settings, and binaural presets are preserved without any migration steps or data loss.
- **Version:** `1.3.0` (`versionCode 5`)

**Full Changelog:** https://github.com/JuggyBob/Somnia/compare/v1.2.0...v1.3.0
