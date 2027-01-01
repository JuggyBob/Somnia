# Somnia v1.4.1

A patch release following [v1.4.0](https://github.com/JuggyBob/Somnia/releases/tag/v1.4.0),
fixing home-screen widget layout issues introduced with the new
paginated widgets.

## Fixes

- **Widgets no longer squashed:** the Somnia Mix and Somnia Presets
  home-screen widgets could render squashed/distorted depending on
  launcher cell sizes. Widget layouts, size metadata and the presets
  widget rendering path were reworked so both widgets keep their
  intended proportions across launcher sizes — from the compact
  transport strip up to the expanded preset grid.
- Preset rows in the large widget now use a dedicated item layout
  (`somnia_widget_preset_item`) via a remote-views service, so long
  preset libraries page cleanly without squeezing row content.

## Everything else

v1.4.1 is otherwise identical to v1.4.0: 82 offline procedural
sounds, the optimized synthesis engine, screen-off playback fixes,
QR preset sharing, floating navbar, onboarding, and full
10-language localization. Existing presets, history and settings
carry over untouched — no migration needed.

**Full v1.4.0 notes:** https://github.com/JuggyBob/Somnia/releases/tag/v1.4.0
**Changelog:** https://github.com/JuggyBob/Somnia/blob/main/CHANGELOG.md
