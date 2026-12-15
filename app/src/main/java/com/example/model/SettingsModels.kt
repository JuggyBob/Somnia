package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.model.SoundType
import java.util.Locale

enum class AppLanguage(
    val languageTag: String,
    val nativeName: String,
    @param:DrawableRes val flagDrawableRes: Int? = null
) {
    SYSTEM(languageTag = "", nativeName = "System default", flagDrawableRes = null),
    EN(languageTag = "en", nativeName = "English", flagDrawableRes = R.drawable.ic_flag_en),
    DE(languageTag = "de", nativeName = "Deutsch", flagDrawableRes = R.drawable.ic_flag_de),
    IT(languageTag = "it", nativeName = "Italiano", flagDrawableRes = R.drawable.ic_flag_it),
    FR(languageTag = "fr", nativeName = "Français", flagDrawableRes = R.drawable.ic_flag_fr),
    ES(languageTag = "es", nativeName = "Español", flagDrawableRes = R.drawable.ic_flag_es),
    PT_BR(languageTag = "pt-BR", nativeName = "Português (Brasil)", flagDrawableRes = R.drawable.ic_flag_pt_br),
    ZH_HANS(languageTag = "zh-Hans", nativeName = "简体中文", flagDrawableRes = R.drawable.ic_flag_zh_cn),
    JA(languageTag = "ja", nativeName = "日本語", flagDrawableRes = R.drawable.ic_flag_ja),
    HI(languageTag = "hi", nativeName = "हिन्दी", flagDrawableRes = R.drawable.ic_flag_hi),
    RU(languageTag = "ru", nativeName = "Русский", flagDrawableRes = R.drawable.ic_flag_ru);

    companion object {
        val selectableLanguages: List<AppLanguage> = listOf(
            EN, DE, IT, FR, ES, PT_BR, ZH_HANS, JA, HI, RU
        )

        fun fromLanguageTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val normalized = tag.trim().replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized == "system" -> SYSTEM
                normalized == "zh" || normalized.startsWith("zh-hans") || normalized == "zh-cn" || normalized == "zh-sg" ->
                    ZH_HANS
                normalized.startsWith("pt-br") || normalized == "pt" -> PT_BR
                normalized.startsWith("de") -> DE
                normalized.startsWith("it") -> IT
                normalized.startsWith("fr") -> FR
                normalized.startsWith("es") -> ES
                normalized.startsWith("ja") -> JA
                normalized.startsWith("hi") -> HI
                normalized.startsWith("ru") -> RU
                normalized.startsWith("en") -> EN
                else -> SYSTEM
            }
        }
    }
}

enum class ThemeMode(val label: String, @param:StringRes val labelRes: Int) {
    SYSTEM("Follow system", R.string.settings_theme_system),
    LIGHT("Light", R.string.settings_theme_light),
    DARK("Dark", R.string.settings_theme_dark),
    AMOLED("AMOLED dark", R.string.settings_theme_amoled)
}

enum class AccentOption(val label: String, @param:StringRes val labelRes: Int, val argb: Long) {
    LAVENDER("Moonlight", R.string.accent_moonlight, 0xFF8B9DFF),
    TEAL("Lagoon", R.string.accent_lagoon, 0xFF4FD1C5),
    AMBER("Hearth", R.string.accent_hearth, 0xFFF2B36D),
    SAGE("Moss", R.string.accent_moss, 0xFF84C99E),
    ROSE("Dusk", R.string.accent_dusk, 0xFFE894B5),
    CUSTOM("Custom", R.string.settings_accent_custom, 0xFF8B9DFF)
}

enum class AppFont(
    val displayName: String,
    val styleLabel: String,
    @param:StringRes val styleLabelRes: Int,
    val fontResId: Int,
    val isMonospace: Boolean = false
) {
    PLUS_JAKARTA_SANS("Plus Jakarta Sans", "Geometric Sans · Default", R.string.font_style_geometric_default, R.font.plus_jakarta_sans),
    POPPINS("Poppins", "Rounded Geometric", R.string.font_style_rounded_geometric, R.font.poppins),
    JETBRAINS_MONO("JetBrains Mono", "Monospace", R.string.font_style_monospace, R.font.jetbrains_mono, isMonospace = true),
    INTER("Inter", "Clean UI Sans", R.string.font_style_clean_ui, R.font.inter),
    ROBOTO("Roboto", "System Classic", R.string.font_style_system_classic, R.font.roboto),
    LATO("Lato", "Warm Sans", R.string.font_style_warm_sans, R.font.lato),
    MONTSERRAT("Montserrat", "Wide Geometric", R.string.font_style_wide_geometric, R.font.montserrat),
    NUNITO("Nunito", "Soft Rounded", R.string.font_style_soft_rounded, R.font.nunito),
    OPEN_SANS("Open Sans", "Friendly Humanist", R.string.font_style_friendly_humanist, R.font.open_sans),
    SOURCE_SANS_3("Source Sans 3", "Balanced Sans", R.string.font_style_balanced_sans, R.font.source_sans_3),
    DM_SANS("DM Sans", "Compact Geometric", R.string.font_style_compact_geometric, R.font.dm_sans),
    MANROPE("Manrope", "Modern Sans", R.string.font_style_modern_sans, R.font.manrope),
    MERRIWEATHER("Merriweather", "Warm Serif", R.string.font_style_warm_serif, R.font.merriweather),
    LORA("Lora", "Calm Serif", R.string.font_style_calm_serif, R.font.lora),
    WORK_SANS("Work Sans", "Crisp Sans", R.string.font_style_crisp_sans, R.font.work_sans)
}

enum class NightClockTint {
    AMBER,
    RED,
    SAGE
}

data class AppSettings(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentOption: AccentOption = AccentOption.LAVENDER,
    val customAccentArgb: Long = 0xFF8B9DFF,
    val appFont: AppFont = AppFont.PLUS_JAKARTA_SANS,
    val expressiveAnimations: Boolean = true,
    val defaultTimerMinutes: Int = 0,
    val fadeDurationSeconds: Int = 3,
    val smoothCrossfadeEnabled: Boolean = true,
    val crossfadeSeconds: Int = 2,
    val pauseOnHeadphonesDisconnected: Boolean = true,
    val resumeAfterInterruption: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val masterWarmth: Float = 0f,
    val organicDrift: Boolean = false,
    val pinnedBuiltInPresetIds: Set<String> = emptySet(),
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val bedtimeFadeInSeconds: Int = 30,
    val bedtimePresetId: String? = null,
    val sunriseAlarmEnabled: Boolean = false,
    val sunriseHour: Int = 7,
    val sunriseMinute: Int = 0,
    val sunriseFadeInSeconds: Int = 120,
    val sunrisePresetId: String? = null,
    val nightClockTint: NightClockTint = NightClockTint.AMBER,
    val favoriteSoundTypes: Set<SoundType> = emptySet()
) {
    val effectiveAccentArgb: Long
        get() = if (accentOption == AccentOption.CUSTOM) customAccentArgb else accentOption.argb

    val accentDisplayLabel: String
        get() = if (accentOption == AccentOption.CUSTOM) "Custom accent" else accentOption.label
}

@Composable
fun AppSettings.localizedAccentDisplayLabel(): String =
    if (accentOption == AccentOption.CUSTOM) {
        stringResource(R.string.settings_accent_custom_summary)
    } else {
        stringResource(accentOption.labelRes)
    }
