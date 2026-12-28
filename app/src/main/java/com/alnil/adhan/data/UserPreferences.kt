package com.alnil.adhan.data

import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityCatalog
import com.alnil.adhan.model.PlaybackMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode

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
    val appLanguage: AppLanguage = AppLanguage.SYSTEM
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

    fun displayCityName(isArabic: Boolean): String = if (isArabic) cityNameAr else cityNameEn

    companion object {
        const val MIN_OFFSET_MINUTES = -10
        const val MAX_OFFSET_MINUTES = 10
    }
}
