# Security Policy

## Privacy & Offline Architecture

Somnia is designed to run entirely offline on-device:

- No user accounts, telemetry/analytics SDKs, crash reporters, or third-party ad libraries are included.
- Generated audio, mix and binaural presets, language selection, and appearance preferences stay local to the device (stored via Room `somnia.db`, DataStore `somnia_prefs`, and `somnia_locale_prefs`).
- Device audio selection uses the Android system document picker (`OpenDocument` with persistable read URI grants) or scoped `Downloads` audio access when explicitly permitted by the user (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` on API 24–32).
- External links in **Settings → Support** open in the user's chosen external browser or app via `ACTION_VIEW` rather than an embedded WebView.

## Reporting a Vulnerability

If you discover a security or privacy issue in Somnia, please **do not open a public GitHub issue** with exploit details.

Instead:

1. Use GitHub's **Private Vulnerability Reporting** ("Security" tab → "Report a vulnerability") if enabled on the repository, or
2. Contact the repository maintainer directly via the profile links listed in the app's **Support** screen / `README.md`.

Please include a clear description of the issue, affected Android version or build, and steps to reproduce so it can be investigated promptly.
