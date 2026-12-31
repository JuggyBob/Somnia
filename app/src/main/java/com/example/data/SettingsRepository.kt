package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccentOption
import com.example.model.AppFont
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.NightClockTint
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.somniaDataStore: DataStore<Preferences> by preferencesDataStore(name = "somnia_prefs")

@Serializable
data class PersistedMixSnapshot(
    val layers: List<SoundLayer> = emptyList(),
    val activePresetId: String? = null,
    val activePresetName: String? = null,
    val isPresetModified: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_OPTION = stringPreferencesKey("accent_option")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val APP_FONT = stringPreferencesKey("app_font")
        val EXPRESSIVE_ANIMATIONS = booleanPreferencesKey("expressive_animations")
        val DEFAULT_TIMER_MINUTES = intPreferencesKey("default_timer_minutes")
        val FADE_DURATION_SECONDS = intPreferencesKey("fade_duration_seconds")
        val SMOOTH_CROSSFADE_ENABLED = booleanPreferencesKey("smooth_crossfade_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PAUSE_ON_HEADPHONE_DISCONNECT = booleanPreferencesKey("pause_on_headphone_disconnect")
        val RESUME_AFTER_INTERRUPTION = booleanPreferencesKey("resume_after_interruption")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val ACTIVE_MIX_SNAPSHOT = stringPreferencesKey("active_mix_snapshot")
        val MASTER_WARMTH = floatPreferencesKey("master_warmth")
        val ORGANIC_DRIFT = booleanPreferencesKey("organic_drift")
        val PINNED_BUILTIN_PRESETS = stringSetPreferencesKey("pinned_builtin_presets")
        val BEDTIME_REMINDER_ENABLED = booleanPreferencesKey("bedtime_reminder_enabled")
        val BEDTIME_HOUR = intPreferencesKey("bedtime_hour")
        val BEDTIME_MINUTE = intPreferencesKey("bedtime_minute")
        val BEDTIME_FADE_IN_SECONDS = intPreferencesKey("bedtime_fade_in_seconds")
        val BEDTIME_PRESET_ID = stringPreferencesKey("bedtime_preset_id")
        val SUNRISE_ALARM_ENABLED = booleanPreferencesKey("sunrise_alarm_enabled")
        val SUNRISE_HOUR = intPreferencesKey("sunrise_hour")
        val SUNRISE_MINUTE = intPreferencesKey("sunrise_minute")
        val SUNRISE_FADE_IN_SECONDS = intPreferencesKey("sunrise_fade_in_seconds")
        val SUNRISE_PRESET_ID = stringPreferencesKey("sunrise_preset_id")
        val NIGHT_CLOCK_TINT = stringPreferencesKey("night_clock_tint")
        val FAVORITE_SOUND_TYPES = stringSetPreferencesKey("favorite_sound_types")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    }

    val hasCompletedOnboardingFlow: Flow<Boolean> = context.somniaDataStore.data.map { prefs ->
        prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
    }

    val settingsFlow: Flow<AppSettings> = context.somniaDataStore.data.map { prefs ->
        val appLanguage = prefs[Keys.APP_LANGUAGE]?.let { stored ->
            AppLanguage.entries.firstOrNull { it.name == stored || it.languageTag == stored }
                ?: AppLanguage.fromLanguageTag(stored)
        } ?: AppLocaleManager.getPersistedLanguage(context)

        val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.DARK

        val accentOption = prefs[Keys.ACCENT_OPTION]?.let { name ->
            AccentOption.entries.firstOrNull { it.name == name }
        } ?: AccentOption.LAVENDER

        val appFont = prefs[Keys.APP_FONT]?.let { name ->
            AppFont.entries.firstOrNull { it.name == name }
        } ?: AppFont.PLUS_JAKARTA_SANS

        val nightClockTint = prefs[Keys.NIGHT_CLOCK_TINT]?.let { name ->
            NightClockTint.entries.firstOrNull { it.name == name }
        } ?: NightClockTint.AMBER

        AppSettings(
            appLanguage = appLanguage,
            themeMode = themeMode,
            accentOption = accentOption,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: AccentOption.LAVENDER.argb,
            appFont = appFont,
            expressiveAnimations = prefs[Keys.EXPRESSIVE_ANIMATIONS] ?: true,
            defaultTimerMinutes = prefs[Keys.DEFAULT_TIMER_MINUTES] ?: 0,
            fadeDurationSeconds = prefs[Keys.FADE_DURATION_SECONDS] ?: 3,
            smoothCrossfadeEnabled = prefs[Keys.SMOOTH_CROSSFADE_ENABLED] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 2).coerceIn(1, 5),
            pauseOnHeadphonesDisconnected = prefs[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] ?: true,
            resumeAfterInterruption = prefs[Keys.RESUME_AFTER_INTERRUPTION] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            masterWarmth = (prefs[Keys.MASTER_WARMTH] ?: 0f).coerceIn(0f, 1f),
            organicDrift = prefs[Keys.ORGANIC_DRIFT] ?: false,
            pinnedBuiltInPresetIds = prefs[Keys.PINNED_BUILTIN_PRESETS] ?: emptySet(),
            bedtimeReminderEnabled = prefs[Keys.BEDTIME_REMINDER_ENABLED] ?: false,
            bedtimeHour = (prefs[Keys.BEDTIME_HOUR] ?: 22).coerceIn(0, 23),
            bedtimeMinute = (prefs[Keys.BEDTIME_MINUTE] ?: 30).coerceIn(0, 59),
            bedtimeFadeInSeconds = (prefs[Keys.BEDTIME_FADE_IN_SECONDS] ?: 30).coerceIn(5, 120),
            bedtimePresetId = prefs[Keys.BEDTIME_PRESET_ID]?.takeIf { it.isNotBlank() },
            sunriseAlarmEnabled = prefs[Keys.SUNRISE_ALARM_ENABLED] ?: false,
            sunriseHour = (prefs[Keys.SUNRISE_HOUR] ?: 7).coerceIn(0, 23),
            sunriseMinute = (prefs[Keys.SUNRISE_MINUTE] ?: 0).coerceIn(0, 59),
            sunriseFadeInSeconds = (prefs[Keys.SUNRISE_FADE_IN_SECONDS] ?: 120).coerceIn(30, 300),
            sunrisePresetId = prefs[Keys.SUNRISE_PRESET_ID]?.takeIf { it.isNotBlank() },
            nightClockTint = nightClockTint,
            favoriteSoundTypes = prefs[Keys.FAVORITE_SOUND_TYPES]
                ?.mapNotNull { raw -> SoundType.entries.firstOrNull { it.name == raw } }
                ?.toSet()
                ?: emptySet()
        )
    }

    val mixSnapshotFlow: Flow<PersistedMixSnapshot> = context.somniaDataStore.data.map { prefs ->
        val raw = prefs[Keys.ACTIVE_MIX_SNAPSHOT]
        if (raw.isNullOrBlank()) {
            PersistedMixSnapshot()
        } else {
            runCatching { json.decodeFromString<PersistedMixSnapshot>(raw) }
                .getOrDefault(PersistedMixSnapshot())
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.somniaDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.somniaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentOption(option: AccentOption) {
        context.somniaDataStore.edit { it[Keys.ACCENT_OPTION] = option.name }
    }

    suspend fun setCustomAccentArgb(argb: Long) {
        context.somniaDataStore.edit {
            it[Keys.CUSTOM_ACCENT_ARGB] = argb
            it[Keys.ACCENT_OPTION] = AccentOption.CUSTOM.name
        }
    }

    suspend fun setAppFont(font: AppFont) {
        context.somniaDataStore.edit { it[Keys.APP_FONT] = font.name }
    }

    suspend fun setExpressiveAnimations(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.EXPRESSIVE_ANIMATIONS] = enabled }
    }

    suspend fun setDefaultTimerMinutes(minutes: Int) {
        context.somniaDataStore.edit { it[Keys.DEFAULT_TIMER_MINUTES] = minutes.coerceIn(0, 480) }
    }

    suspend fun setFadeDurationSeconds(seconds: Int) {
        context.somniaDataStore.edit { it[Keys.FADE_DURATION_SECONDS] = seconds.coerceIn(1, 15) }
    }

    suspend fun setSmoothCrossfadeEnabled(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.SMOOTH_CROSSFADE_ENABLED] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.somniaDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(1, 5) }
    }

    suspend fun setPauseOnHeadphonesDisconnected(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] = enabled }
    }

    suspend fun setResumeAfterInterruption(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.RESUME_AFTER_INTERRUPTION] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setMasterWarmth(warmth: Float) {
        context.somniaDataStore.edit { it[Keys.MASTER_WARMTH] = warmth.coerceIn(0f, 1f) }
    }

    suspend fun setOrganicDrift(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.ORGANIC_DRIFT] = enabled }
    }

    suspend fun toggleBuiltInPresetPinned(presetId: String) {
        context.somniaDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_BUILTIN_PRESETS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(presetId)) {
                current.remove(presetId)
            }
            prefs[Keys.PINNED_BUILTIN_PRESETS] = current
        }
    }

    suspend fun setBedtimeReminderEnabled(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.BEDTIME_REMINDER_ENABLED] = enabled }
    }

    suspend fun setBedtimeTime(hour: Int, minute: Int) {
        context.somniaDataStore.edit {
            it[Keys.BEDTIME_HOUR] = hour.coerceIn(0, 23)
            it[Keys.BEDTIME_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setBedtimeFadeInSeconds(seconds: Int) {
        context.somniaDataStore.edit { it[Keys.BEDTIME_FADE_IN_SECONDS] = seconds.coerceIn(5, 120) }
    }

    suspend fun setBedtimePresetId(presetId: String?) {
        context.somniaDataStore.edit {
            if (presetId.isNullOrBlank()) {
                it.remove(Keys.BEDTIME_PRESET_ID)
            } else {
                it[Keys.BEDTIME_PRESET_ID] = presetId
            }
        }
    }

    suspend fun setSunriseAlarmEnabled(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.SUNRISE_ALARM_ENABLED] = enabled }
    }

    suspend fun setSunriseTime(hour: Int, minute: Int) {
        context.somniaDataStore.edit {
            it[Keys.SUNRISE_HOUR] = hour.coerceIn(0, 23)
            it[Keys.SUNRISE_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSunriseFadeInSeconds(seconds: Int) {
        context.somniaDataStore.edit { it[Keys.SUNRISE_FADE_IN_SECONDS] = seconds.coerceIn(30, 300) }
    }

    suspend fun setSunrisePresetId(presetId: String?) {
        context.somniaDataStore.edit {
            if (presetId.isNullOrBlank()) {
                it.remove(Keys.SUNRISE_PRESET_ID)
            } else {
                it[Keys.SUNRISE_PRESET_ID] = presetId
            }
        }
    }

    suspend fun setNightClockTint(tint: NightClockTint) {
        context.somniaDataStore.edit { it[Keys.NIGHT_CLOCK_TINT] = tint.name }
    }

    suspend fun toggleFavoriteSound(type: SoundType) {
        context.somniaDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_SOUND_TYPES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(type.name)) {
                current.remove(type.name)
            }
            prefs[Keys.FAVORITE_SOUND_TYPES] = current
        }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.somniaDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun saveMixSnapshot(snapshot: PersistedMixSnapshot) {
        val encoded = json.encodeToString(snapshot)
        context.somniaDataStore.edit { it[Keys.ACTIVE_MIX_SNAPSHOT] = encoded }
    }
}
