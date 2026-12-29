package com.alnil.adhan.data

import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityCatalog
import com.alnil.adhan.model.FridayIqamahMode
import com.alnil.adhan.model.IqamahSoundMode
import com.alnil.adhan.model.PlaybackMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode
import java.time.DayOfWeek
import java.time.LocalDate

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val useGpsLocation: Boolean = false,
    val latitude: Double = CityCatalog.DEFAULT_CITY.latitude,
    val longitude: Double = CityCatalog.DEFAULT_CITY.longitude,
    val cityPresetId: String = CityCatalog.DEFAULT_CITY.id,
    val cityNameEn: String = "${CityCatalog.DEFAULT_CITY.nameEn}, ${CityCatalog.DEFAULT_CITY.countryEn}",
    val cityNameAr: String = "${CityCatalog.DEFAULT_CITY.nameAr}، ${CityCatalog.DEFAULT_CITY.countryAr}",
    val calculationMethod: CalculationMethodOption = CalculationMethodOption.UAE_DUBAI,
    val fajrOffset: Int = 0,
    val dhuhrOffset: Int = 0,
    val asrOffset: Int = 0,
    val maghribOffset: Int = 0,
    val ishaOffset: Int = 0,
    val fajrEnabled: Boolean = true,
    val dhuhrEnabled: Boolean = true,
    val asrEnabled: Boolean = true,
    val maghribEnabled: Boolean = true,
    val ishaEnabled: Boolean = true,
    val audioChannelMode: AudioChannelMode = AudioChannelMode.ALARM,
    val playbackMode: PlaybackMode = PlaybackMode.FULL_ADHAN,
    val customStandardAudioPath: String? = null,
    val customStandardAudioName: String? = null,
    val customFajrAudioPath: String? = null,
    val customFajrAudioName: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    // Iqamah (إقامة الصلاة) settings
    val iqamahEnabled: Boolean = true,
    val showIqamahCountdown: Boolean = true,
    val iqamahFajrEnabled: Boolean = true,
    val iqamahDhuhrEnabled: Boolean = true,
    val iqamahAsrEnabled: Boolean = true,
    val iqamahMaghribEnabled: Boolean = true,
    val iqamahIshaEnabled: Boolean = true,
    val iqamahFajrDelay: Int = DEFAULT_IQAMAH_FAJR_MINUTES,
    val iqamahDhuhrDelay: Int = DEFAULT_IQAMAH_DHUHR_MINUTES,
    val iqamahAsrDelay: Int = DEFAULT_IQAMAH_ASR_MINUTES,
    val iqamahMaghribDelay: Int = DEFAULT_IQAMAH_MAGHRIB_MINUTES,
    val iqamahIshaDelay: Int = DEFAULT_IQAMAH_ISHA_MINUTES,
    val iqamahFridayMode: FridayIqamahMode = FridayIqamahMode.SKIP,
    val iqamahFridayDelay: Int = DEFAULT_IQAMAH_FRIDAY_MINUTES,
    val iqamahSoundMode: IqamahSoundMode = IqamahSoundMode.VOCAL_IQAMAH,
    val customIqamahAudioPath: String? = null,
    val customIqamahAudioName: String? = null
) {
    fun offsetFor(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> fajrOffset
        PrayerType.SUNRISE -> 0
        PrayerType.DHUHR -> dhuhrOffset
        PrayerType.ASR -> asrOffset
        PrayerType.MAGHRIB -> maghribOffset
        PrayerType.ISHA -> ishaOffset
    }.coerceIn(MIN_OFFSET_MINUTES, MAX_OFFSET_MINUTES)

    fun isEnabledFor(type: PrayerType): Boolean = when (type) {
        PrayerType.FAJR -> fajrEnabled
        PrayerType.SUNRISE -> false
        PrayerType.DHUHR -> dhuhrEnabled
        PrayerType.ASR -> asrEnabled
        PrayerType.MAGHRIB -> maghribEnabled
        PrayerType.ISHA -> ishaEnabled
    }

    fun isIqamahEnabledFor(type: PrayerType): Boolean = when (type) {
        PrayerType.FAJR -> iqamahFajrEnabled
        PrayerType.SUNRISE -> false
        PrayerType.DHUHR -> iqamahDhuhrEnabled
        PrayerType.ASR -> iqamahAsrEnabled
        PrayerType.MAGHRIB -> iqamahMaghribEnabled
        PrayerType.ISHA -> iqamahIshaEnabled
    }

    fun iqamahDelayMinutesFor(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> iqamahFajrDelay
        PrayerType.SUNRISE -> 0
        PrayerType.DHUHR -> iqamahDhuhrDelay
        PrayerType.ASR -> iqamahAsrDelay
        PrayerType.MAGHRIB -> iqamahMaghribDelay
        PrayerType.ISHA -> iqamahIshaDelay
    }.coerceIn(MIN_IQAMAH_DELAY_MINUTES, MAX_IQAMAH_DELAY_MINUTES)

    /**
     * Returns the effective Iqamah delay in minutes for [type] on [date], or null if Iqamah
     * is disabled globally, disabled for this prayer, or skipped for Friday Dhuhr.
     */
    fun effectiveIqamahDelayFor(type: PrayerType, date: LocalDate): Int? {
        if (!iqamahEnabled || !type.isAlarmEligible || !isIqamahEnabledFor(type)) return null
        if (type == PrayerType.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY) {
            return when (iqamahFridayMode) {
                FridayIqamahMode.SKIP -> null
                FridayIqamahMode.CUSTOM_DELAY ->
                    iqamahFridayDelay.coerceIn(MIN_IQAMAH_DELAY_MINUTES, MAX_IQAMAH_DELAY_MINUTES)
            }
        }
        return iqamahDelayMinutesFor(type)
    }

    fun displayCityName(isArabic: Boolean): String = if (isArabic) cityNameAr else cityNameEn

    companion object {
        const val MIN_OFFSET_MINUTES = -10
        const val MAX_OFFSET_MINUTES = 10

        const val MIN_IQAMAH_DELAY_MINUTES = 0
        const val MAX_IQAMAH_DELAY_MINUTES = 60

        const val DEFAULT_IQAMAH_FAJR_MINUTES = 20
        const val DEFAULT_IQAMAH_DHUHR_MINUTES = 15
        const val DEFAULT_IQAMAH_ASR_MINUTES = 15
        const val DEFAULT_IQAMAH_MAGHRIB_MINUTES = 5
        const val DEFAULT_IQAMAH_ISHA_MINUTES = 15
        const val DEFAULT_IQAMAH_FRIDAY_MINUTES = 30
    }
}
