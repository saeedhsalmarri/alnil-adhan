package com.alnil.adhan.model

import com.batoulapps.adhan.CalculationMethod
import java.time.Instant

enum class PrayerType(
    val id: String,
    val isAlarmEligible: Boolean = true,
    val usesFajrAdhan: Boolean = false
) {
    FAJR("fajr", isAlarmEligible = true, usesFajrAdhan = true),
    SUNRISE("sunrise", isAlarmEligible = false, usesFajrAdhan = false),
    DHUHR("dhuhr", isAlarmEligible = true, usesFajrAdhan = false),
    ASR("asr", isAlarmEligible = true, usesFajrAdhan = false),
    MAGHRIB("maghrib", isAlarmEligible = true, usesFajrAdhan = false),
    ISHA("isha", isAlarmEligible = true, usesFajrAdhan = false);

    companion object {
        val alarmPrayers: List<PrayerType> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)

        fun fromId(id: String?): PrayerType? = entries.firstOrNull { it.id == id }
    }
}

enum class CalculationMethodOption(val key: String) {
    UAE_DUBAI("uae_dubai"),
    UMM_AL_QURA("umm_al_qura"),
    MUSLIM_WORLD_LEAGUE("muslim_world_league");

    fun toAdhanMethod(): CalculationMethod = when (this) {
        UAE_DUBAI -> CalculationMethod.DUBAI
        UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA
        MUSLIM_WORLD_LEAGUE -> CalculationMethod.MUSLIM_WORLD_LEAGUE
    }

    companion object {
        fun fromKey(key: String?): CalculationMethodOption =
            entries.firstOrNull { it.key == key } ?: UAE_DUBAI
    }
}

enum class AudioChannelMode(val key: String) {
    ALARM("alarm"),
    MEDIA("media");

    companion object {
        fun fromKey(key: String?): AudioChannelMode =
            entries.firstOrNull { it.key == key } ?: ALARM
    }
}

enum class PlaybackMode(val key: String) {
    FULL_ADHAN("full_adhan"),
    TAKBIR_TWICE("takbir_twice");

    companion object {
        fun fromKey(key: String?): PlaybackMode =
            entries.firstOrNull { it.key == key } ?: FULL_ADHAN
    }
}

enum class IqamahSoundMode(val key: String) {
    VOCAL_IQAMAH("vocal_iqamah"),
    TAKBIR_CLIP("takbir_clip"),
    CUSTOM_MP3("custom_mp3"),
    VIBRATE_ONLY("vibrate_only");

    companion object {
        fun fromKey(key: String?): IqamahSoundMode = when (key) {
            "soft_chime", "chime", "melody" -> VOCAL_IQAMAH
            else -> entries.firstOrNull { it.key == key } ?: VOCAL_IQAMAH
        }
    }
}

enum class FridayIqamahMode(val key: String) {
    SKIP("skip"),
    CUSTOM_DELAY("custom_delay");

    companion object {
        fun fromKey(key: String?): FridayIqamahMode =
            entries.firstOrNull { it.key == key } ?: SKIP
    }
}

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLanguage(
    val key: String,
    val localeTag: String?,
    val nativeName: String,
    val flagEmoji: String,
    val isRtl: Boolean = false
) {
    SYSTEM("system", null, "", "🌐", isRtl = false),
    ENGLISH("en", "en", "English", "🇬🇧", isRtl = false),
    ARABIC("ar", "ar", "العربية", "🇦🇪", isRtl = true),
    FRENCH("fr", "fr", "Français", "🇫🇷", isRtl = false),
    SPANISH("es", "es", "Español", "🇪🇸", isRtl = false),
    GERMAN("de", "de", "Deutsch", "🇩🇪", isRtl = false),
    TURKISH("tr", "tr", "Türkçe", "🇹🇷", isRtl = false),
    INDONESIAN("id", "id", "Bahasa Indonesia", "🇮🇩", isRtl = false),
    MALAY("ms", "ms", "Bahasa Melayu", "🇲🇾", isRtl = false),
    URDU("ur", "ur", "اردو", "🇵🇰", isRtl = true),
    PERSIAN("fa", "fa", "فارسی", "🇮🇷", isRtl = true),
    RUSSIAN("ru", "ru", "Русский", "🇷🇺", isRtl = false),
    BENGALI("bn", "bn", "বাংলা", "🇧🇩", isRtl = false);

    companion object {
        val selectableLanguages: List<AppLanguage> = entries.filter { it != SYSTEM }

        val supportedLanguageCodes: Set<String> = setOf(
            "en", "ar", "fr", "es", "de", "tr", "id", "in", "ms", "ur", "fa", "ru", "bn"
        )

        fun fromKey(key: String?): AppLanguage = when (key) {
            "in" -> INDONESIAN
            else -> entries.firstOrNull { it.key == key } ?: SYSTEM
        }

        fun fromLocaleTag(tag: String?): AppLanguage {
            val lang = tag?.substringBefore('-')?.lowercase() ?: return ENGLISH
            return when (lang) {
                "ar" -> ARABIC
                "fr" -> FRENCH
                "es" -> SPANISH
                "de" -> GERMAN
                "tr" -> TURKISH
                "id", "in" -> INDONESIAN
                "ms" -> MALAY
                "ur" -> URDU
                "fa" -> PERSIAN
                "ru" -> RUSSIAN
                "bn" -> BENGALI
                else -> ENGLISH
            }
        }
    }
}

data class CityPreset(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val countryEn: String,
    val countryAr: String,
    val latitude: Double,
    val longitude: Double
) {
    fun displayName(isArabicScript: Boolean): String =
        if (isArabicScript) "$nameAr، $countryAr" else "$nameEn, $countryEn"
}

data class PrayerTimeEntry(
    val type: PrayerType,
    val time: Instant,
    val offsetMinutes: Int,
    val isEnabled: Boolean
)

data class ActiveIqamahWindow(
    val prayerType: PrayerType,
    val adhanTime: Instant,
    val iqamahTime: Instant,
    val delayMinutes: Int
)

data class DailyPrayerSchedule(
    val entries: List<PrayerTimeEntry>,
    val nextPrayer: PrayerTimeEntry?,
    val previousPrayerTime: Instant?,
    val isNextPrayerTomorrow: Boolean,
    val qiblaDegrees: Double,
    val distanceToMakkahKm: Double,
    val activeIqamah: ActiveIqamahWindow? = null
)
