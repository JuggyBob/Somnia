package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccentOption
import com.example.model.AppFont
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.SoundLayer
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
        val PAUSE_ON_HEADPHONE_DISCONNECT = booleanPreferencesKey("pause_on_headphone_disconnect")
        val RESUME_AFTER_INTERRUPTION = booleanPreferencesKey("resume_after_interruption")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val ACTIVE_MIX_SNAPSHOT = stringPreferencesKey("active_mix_snapshot")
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

        AppSettings(
            appLanguage = appLanguage,
            themeMode = themeMode,
            accentOption = accentOption,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: AccentOption.LAVENDER.argb,
            appFont = appFont,
            expressiveAnimations = prefs[Keys.EXPRESSIVE_ANIMATIONS] ?: true,
            defaultTimerMinutes = prefs[Keys.DEFAULT_TIMER_MINUTES] ?: 0,
            fadeDurationSeconds = prefs[Keys.FADE_DURATION_SECONDS] ?: 3,
            pauseOnHeadphonesDisconnected = prefs[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] ?: true,
            resumeAfterInterruption = prefs[Keys.RESUME_AFTER_INTERRUPTION] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true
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

    suspend fun setPauseOnHeadphonesDisconnected(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] = enabled }
    }

    suspend fun setResumeAfterInterruption(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.RESUME_AFTER_INTERRUPTION] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.somniaDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun saveMixSnapshot(snapshot: PersistedMixSnapshot) {
        val encoded = json.encodeToString(snapshot)
        context.somniaDataStore.edit { it[Keys.ACTIVE_MIX_SNAPSHOT] = encoded }
    }
}
