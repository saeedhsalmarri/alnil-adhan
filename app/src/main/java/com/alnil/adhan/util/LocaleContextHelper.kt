package com.alnil.adhan.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.alnil.adhan.model.AppLanguage
import java.util.Locale

/**
 * Resolves the active app Locale consistently across Activities, BroadcastReceivers,
 * and ForegroundServices on Android 8.0 through Android 15+.
 */
object LocaleContextHelper {

    /**
     * Applies the chosen AppLanguage via AppCompatDelegate (which delegates natively to
     * LocaleManager on Android 13+ and stores locales cleanly via AppLocalesMetadataHolderService
     * on Android 12 and below).
     */
    fun applyAppLanguage(context: Context, language: AppLanguage) {
        val locales = if (language.localeTag != null) {
            LocaleListCompat.forLanguageTags(language.localeTag)
        } else {
            LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(locales)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val frameworkLocales = if (language.localeTag != null) {
                    LocaleList.forLanguageTags(language.localeTag)
                } else {
                    LocaleList.getEmptyLocaleList()
                }
                if (localeManager.applicationLocales != frameworkLocales) {
                    localeManager.applicationLocales = frameworkLocales
                }
            }
        }
    }

    /**
     * Returns the effective Locale for the app:
     * 1. Explicit per-app locale set in Android 13+ LocaleManager or AppCompatDelegate
     * 2. Saved DataStore preference (critical for background Receivers/Services)
     * 3. Device system locale if supported among the 12 languages, otherwise English.
     */
    fun resolveActiveLocale(context: Context, savedLanguage: AppLanguage? = null): Locale {
        // 1. Check Android 13+ system per-app LocaleManager first (reflects OS Per-App Language changes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                return normalizeSupportedLocale(appLocales[0])
            }
        }

        // 2. Check AppCompatDelegate per-app locales
        val compatLocales = AppCompatDelegate.getApplicationLocales()
        if (!compatLocales.isEmpty) {
            compatLocales[0]?.let { return normalizeSupportedLocale(it) }
        }

        // 3. Check persisted DataStore override (essential in cold-started Receivers/Services)
        if (savedLanguage != null && savedLanguage != AppLanguage.SYSTEM && savedLanguage.localeTag != null) {
            return Locale.forLanguageTag(savedLanguage.localeTag)
        }

        // 4. Follow device system language if it matches one of the 12 supported languages; fallback to English
        val systemLocales = context.resources.configuration.locales
        for (i in 0 until systemLocales.size()) {
            val candidate = systemLocales[i]
            val lang = candidate.language.lowercase(Locale.ROOT)
            if (lang in AppLanguage.supportedLanguageCodes) {
                return normalizeSupportedLocale(candidate)
            }
        }
        return Locale.ENGLISH
    }

    /**
     * Wraps [context] with a ConfigurationContext pinned to the active app Locale so
     * BroadcastReceivers and ForegroundServices always resolve notifications in the active language.
     */
    fun localizedContext(context: Context, savedLanguage: AppLanguage? = null): Context {
        val activeLocale = resolveActiveLocale(context, savedLanguage)
        val config = Configuration(context.resources.configuration)
        config.setLocale(activeLocale)
        config.setLayoutDirection(activeLocale)
        return context.createConfigurationContext(config)
    }

    private fun normalizeSupportedLocale(locale: Locale): Locale {
        val lang = locale.language.lowercase(Locale.ROOT)
        return when (lang) {
            "id", "in" -> Locale("in") // Matches Android res/values-in cleanly on all API levels
            "ar", "fr", "es", "de", "tr", "ms", "ur", "fa", "ru", "bn", "en" -> Locale(lang)
            else -> Locale.ENGLISH
        }
    }
}
