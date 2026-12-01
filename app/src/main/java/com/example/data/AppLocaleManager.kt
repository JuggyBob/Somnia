package com.example.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.example.model.AppLanguage
import java.util.Locale

object AppLocaleManager {
    private const val PREFS_NAME = "somnia_locale_prefs"
    private const val KEY_LANGUAGE_TAG = "app_language_tag"

    fun getPersistedLanguage(context: Context): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                return AppLanguage.fromLanguageTag(appLocales[0]?.toLanguageTag())
            }
            return AppLanguage.SYSTEM
        }
        val tag = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, "")
        return AppLanguage.fromLanguageTag(tag)
    }

    fun applyLanguage(
        context: Context,
        language: AppLanguage,
        activity: Activity? = null
    ) {
        saveLanguageTagSync(context, language)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val targetList = if (language == AppLanguage.SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.languageTag)
                }
                if (localeManager.applicationLocales != targetList) {
                    localeManager.applicationLocales = targetList
                }
            }
        } else {
            activity?.recreate()
        }
    }

    fun saveLanguageTagSync(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, language.languageTag)
            .commit()
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val language = getPersistedLanguage(base)
        return if (language == AppLanguage.SYSTEM) {
            base
        } else {
            localizedContext(base, language)
        }
    }

    fun localizedContext(base: Context, language: AppLanguage): Context {
        val effective = if (language == AppLanguage.SYSTEM) {
            resolvedSystemLanguage(base)
        } else {
            language
        }
        val locale = Locale.forLanguageTag(effective.languageTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun resolvedSystemLanguage(context: Context): AppLanguage {
        val systemLocales = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.systemLocales
                ?: Resources.getSystem().configuration.locales
        } else {
            Resources.getSystem().configuration.locales
        }
        for (i in 0 until systemLocales.size()) {
            val matched = matchSupportedTag(systemLocales[i]?.toLanguageTag())
            if (matched != null) return matched
        }
        return AppLanguage.EN
    }

    internal fun matchSupportedTag(tag: String?): AppLanguage? {
        if (tag.isNullOrBlank()) return null
        val normalized = tag.trim().replace('_', '-').lowercase(Locale.ROOT)
        return when {
            normalized == "zh" || normalized.startsWith("zh-hans") || normalized == "zh-cn" || normalized == "zh-sg" ->
                AppLanguage.ZH_HANS
            normalized.startsWith("pt-br") || normalized == "pt" -> AppLanguage.PT_BR
            normalized.startsWith("de") -> AppLanguage.DE
            normalized.startsWith("it") -> AppLanguage.IT
            normalized.startsWith("fr") -> AppLanguage.FR
            normalized.startsWith("es") -> AppLanguage.ES
            normalized.startsWith("ja") -> AppLanguage.JA
            normalized.startsWith("hi") -> AppLanguage.HI
            normalized.startsWith("ru") -> AppLanguage.RU
            normalized.startsWith("en") -> AppLanguage.EN
            else -> null
        }
    }
}
