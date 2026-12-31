# Security Policy

## Privacy & Offline-First Architecture

Somnia's audio core and personalization features run locally on-device:

- **No accounts, telemetry, or ads:** No user accounts, telemetry/analytics SDKs, crash reporters, or third-party ad libraries are included.
- **Local storage:** Generated audio, mix and binaural presets, tags/pins, offline sleep/focus session history, onboarding completion (`has_completed_onboarding`), widget pagination state (`somnia_widget_prefs`), language selection, bedtime/sunrise schedules, and appearance preferences stay local to the device (stored via Room `somnia.db`, DataStore `somnia_prefs`, and `somnia_locale_prefs`).
- **Scoped device audio & QR sharing:** Local audio selection uses the Android system document picker (`OpenDocument` with persistable read URI grants) or scoped `Downloads` audio access when explicitly permitted by the user (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` on API 24–32). QR preset sharing generates PNG cards offline inside the app cache directory (`qr_shares/`) shared temporarily via `FileProvider`, and QR import uses the zero-permission Android Photo Picker (`PickVisualMedia`, downsampled with `MAX_DECODE_DIMENSION = 1280`)—requiring no camera or broad photo storage permissions.
- **Minimal system scheduling:** Bedtime wind-down reminders and Sunrise Wake-Up alarms use standard `AlarmManager` scheduling and `RECEIVE_BOOT_COMPLETED` (via an unexported `BedtimeBootReceiver`) solely to restore the user's opted-in daily alarms after device reboots or time/timezone changes.
- **Optional GitHub Releases update check:** When triggered manually in **Settings → About** or enabled via **Check automatically**, Somnia sends an anonymous HTTPS `GET` request to `https://api.github.com/repos/JuggyBob/Somnia/releases/latest` (no user identifiers or device telemetry). Selecting **Install update** hands off the APK download link or GitHub release URL to the user's chosen external browser or installer via `ACTION_VIEW`.
- **External Support links:** Links in **Settings → Support** open in the user's chosen external browser or app via `ACTION_VIEW` rather than an embedded WebView.

## Reporting a Vulnerability

If you discover a security or privacy issue in Somnia, please **do not open a public GitHub issue** with exploit details.

Instead:

1. Use GitHub's **Private Vulnerability Reporting** ("Security" tab → "Report a vulnerability") if enabled on the repository, or
2. Contact the repository maintainer directly via the profile links listed in the app's **Support** screen / `README.md`.

Please include a clear description of the issue, affected Android version or build, and steps to reproduce so it can be investigated promptly.
