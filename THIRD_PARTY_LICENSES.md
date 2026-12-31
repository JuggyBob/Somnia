# Third-Party Licenses and Attributions

Somnia bundles open-licensed fonts and vector assets locally so typography, language flags, widgets, and UI icons work completely offline without runtime downloads.

## Bundled Fonts

Non-Latin scripts (such as Devanagari, Simplified Chinese, Japanese, and Cyrillic) render via Android's system font fallback per glyph when using the bundled Latin/monospace font files below.

| Font Family | Resource File | License |
| --- | --- | --- |
| Plus Jakarta Sans (default) | `app/src/main/res/font/plus_jakarta_sans.ttf` | SIL Open Font License 1.1 |
| Poppins | `app/src/main/res/font/poppins.ttf` | SIL Open Font License 1.1 |
| JetBrains Mono | `app/src/main/res/font/jetbrains_mono.ttf` | SIL Open Font License 1.1 |
| Inter | `app/src/main/res/font/inter.ttf` | SIL Open Font License 1.1 |
| Roboto | `app/src/main/res/font/roboto.ttf` | Apache License 2.0 |
| Lato | `app/src/main/res/font/lato.ttf` | SIL Open Font License 1.1 |
| Montserrat | `app/src/main/res/font/montserrat.ttf` | SIL Open Font License 1.1 |
| Nunito | `app/src/main/res/font/nunito.ttf` | SIL Open Font License 1.1 |
| Open Sans | `app/src/main/res/font/open_sans.ttf` | SIL Open Font License 1.1 |
| Source Sans 3 | `app/src/main/res/font/source_sans_3.ttf` | SIL Open Font License 1.1 |
| DM Sans | `app/src/main/res/font/dm_sans.ttf` | SIL Open Font License 1.1 |
| Manrope | `app/src/main/res/font/manrope.ttf` | SIL Open Font License 1.1 |
| Merriweather | `app/src/main/res/font/merriweather.ttf` | SIL Open Font License 1.1 |
| Lora | `app/src/main/res/font/lora.ttf` | SIL Open Font License 1.1 |
| Work Sans | `app/src/main/res/font/work_sans.ttf` | SIL Open Font License 1.1 |

## SIL Open Font License 1.1 (Summary)

The SIL Open Font License 1.1 permits free use, study, modification, and redistribution of the font files (including bundling within software) provided the fonts themselves are not sold on their own, copyright and reserved font name notices are retained, and modified versions do not use reserved font names without permission. Full license text: <https://openfontlicense.org/>.

## Bundled Drawables & Apache License 2.0 Libraries

- Language flag icons (`app/src/main/res/drawable/ic_flag_*.xml`), notification icons (`app/src/main/res/drawable/ic_stat_somnia.xml`), widget drawables (`ic_widget_*.xml`, `widget_*.xml`), and adaptive launcher assets are authored inside this repository.
- Somnia builds against open-source libraries licensed primarily under Apache License 2.0 (including AndroidX Jetpack libraries, Material Components / Compose, Material Icons, Kotlin Coroutines, Kotlin Serialization, Room, DataStore, ZXing Core `com.google.zxing:core` for offline QR preset encoding/decoding, and JUnit 4 under EPL 1.0). See `gradle/libs.versions.toml` and `app/build.gradle.kts` for the exact dependencies used.
