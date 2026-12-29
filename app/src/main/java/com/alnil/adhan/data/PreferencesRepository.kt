package com.alnil.adhan.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityCatalog
import com.alnil.adhan.model.CityPreset
import com.alnil.adhan.model.FridayIqamahMode
import com.alnil.adhan.model.IqamahSoundMode
import com.alnil.adhan.model.PlaybackMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.adhanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alnil_adhan_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USE_GPS_LOCATION = booleanPreferencesKey("use_gps_location")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val CITY_PRESET_ID = stringPreferencesKey("city_preset_id")
        val CITY_NAME_EN = stringPreferencesKey("city_name_en")
        val CITY_NAME_AR = stringPreferencesKey("city_name_ar")
        val CALCULATION_METHOD = stringPreferencesKey("calculation_method")

        val FAJR_OFFSET = intPreferencesKey("offset_fajr")
        val DHUHR_OFFSET = intPreferencesKey("offset_dhuhr")
        val ASR_OFFSET = intPreferencesKey("offset_asr")
        val MAGHRIB_OFFSET = intPreferencesKey("offset_maghrib")
        val ISHA_OFFSET = intPreferencesKey("offset_isha")

        val FAJR_ENABLED = booleanPreferencesKey("enabled_fajr")
        val DHUHR_ENABLED = booleanPreferencesKey("enabled_dhuhr")
        val ASR_ENABLED = booleanPreferencesKey("enabled_asr")
        val MAGHRIB_ENABLED = booleanPreferencesKey("enabled_maghrib")
        val ISHA_ENABLED = booleanPreferencesKey("enabled_isha")

        val AUDIO_CHANNEL_MODE = stringPreferencesKey("audio_channel_mode")
        val PLAYBACK_MODE = stringPreferencesKey("playback_mode")
        val CUSTOM_STANDARD_AUDIO_PATH = stringPreferencesKey("custom_standard_audio_path")
        val CUSTOM_STANDARD_AUDIO_NAME = stringPreferencesKey("custom_standard_audio_name")
        val CUSTOM_FAJR_AUDIO_PATH = stringPreferencesKey("custom_fajr_audio_path")
        val CUSTOM_FAJR_AUDIO_NAME = stringPreferencesKey("custom_fajr_audio_name")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")

        // Iqamah preferences
        val IQAMAH_ENABLED = booleanPreferencesKey("iqamah_enabled")
        val SHOW_IQAMAH_COUNTDOWN = booleanPreferencesKey("show_iqamah_countdown")
        val IQAMAH_FAJR_ENABLED = booleanPreferencesKey("iqamah_enabled_fajr")
        val IQAMAH_DHUHR_ENABLED = booleanPreferencesKey("iqamah_enabled_dhuhr")
        val IQAMAH_ASR_ENABLED = booleanPreferencesKey("iqamah_enabled_asr")
        val IQAMAH_MAGHRIB_ENABLED = booleanPreferencesKey("iqamah_enabled_maghrib")
        val IQAMAH_ISHA_ENABLED = booleanPreferencesKey("iqamah_enabled_isha")
        val IQAMAH_FAJR_DELAY = intPreferencesKey("iqamah_delay_fajr")
        val IQAMAH_DHUHR_DELAY = intPreferencesKey("iqamah_delay_dhuhr")
        val IQAMAH_ASR_DELAY = intPreferencesKey("iqamah_delay_asr")
        val IQAMAH_MAGHRIB_DELAY = intPreferencesKey("iqamah_delay_maghrib")
        val IQAMAH_ISHA_DELAY = intPreferencesKey("iqamah_delay_isha")
        val IQAMAH_FRIDAY_MODE = stringPreferencesKey("iqamah_friday_mode")
        val IQAMAH_FRIDAY_DELAY = intPreferencesKey("iqamah_friday_delay")
        val IQAMAH_SOUND_MODE = stringPreferencesKey("iqamah_sound_mode")
        val CUSTOM_IQAMAH_AUDIO_PATH = stringPreferencesKey("custom_iqamah_audio_path")
        val CUSTOM_IQAMAH_AUDIO_NAME = stringPreferencesKey("custom_iqamah_audio_name")
    }

    val preferencesFlow: Flow<UserPreferences> = context.adhanDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                useGpsLocation = prefs[Keys.USE_GPS_LOCATION] ?: false,
                latitude = prefs[Keys.LATITUDE] ?: CityCatalog.DEFAULT_CITY.latitude,
                longitude = prefs[Keys.LONGITUDE] ?: CityCatalog.DEFAULT_CITY.longitude,
                cityPresetId = prefs[Keys.CITY_PRESET_ID] ?: CityCatalog.DEFAULT_CITY.id,
                cityNameEn = prefs[Keys.CITY_NAME_EN]
                    ?: "${CityCatalog.DEFAULT_CITY.nameEn}, ${CityCatalog.DEFAULT_CITY.countryEn}",
                cityNameAr = prefs[Keys.CITY_NAME_AR]
                    ?: "${CityCatalog.DEFAULT_CITY.nameAr}، ${CityCatalog.DEFAULT_CITY.countryAr}",
                calculationMethod = CalculationMethodOption.fromKey(prefs[Keys.CALCULATION_METHOD]),
                fajrOffset = (prefs[Keys.FAJR_OFFSET] ?: 0).coerceIn(-10, 10),
                dhuhrOffset = (prefs[Keys.DHUHR_OFFSET] ?: 0).coerceIn(-10, 10),
                asrOffset = (prefs[Keys.ASR_OFFSET] ?: 0).coerceIn(-10, 10),
                maghribOffset = (prefs[Keys.MAGHRIB_OFFSET] ?: 0).coerceIn(-10, 10),
                ishaOffset = (prefs[Keys.ISHA_OFFSET] ?: 0).coerceIn(-10, 10),
                fajrEnabled = prefs[Keys.FAJR_ENABLED] ?: true,
                dhuhrEnabled = prefs[Keys.DHUHR_ENABLED] ?: true,
                asrEnabled = prefs[Keys.ASR_ENABLED] ?: true,
                maghribEnabled = prefs[Keys.MAGHRIB_ENABLED] ?: true,
                ishaEnabled = prefs[Keys.ISHA_ENABLED] ?: true,
                audioChannelMode = AudioChannelMode.fromKey(prefs[Keys.AUDIO_CHANNEL_MODE]),
                playbackMode = PlaybackMode.fromKey(prefs[Keys.PLAYBACK_MODE]),
                customStandardAudioPath = prefs[Keys.CUSTOM_STANDARD_AUDIO_PATH]?.ifBlank { null },
                customStandardAudioName = prefs[Keys.CUSTOM_STANDARD_AUDIO_NAME]?.ifBlank { null },
                customFajrAudioPath = prefs[Keys.CUSTOM_FAJR_AUDIO_PATH]?.ifBlank { null },
                customFajrAudioName = prefs[Keys.CUSTOM_FAJR_AUDIO_NAME]?.ifBlank { null },
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                appLanguage = AppLanguage.fromKey(prefs[Keys.APP_LANGUAGE]),
                iqamahEnabled = prefs[Keys.IQAMAH_ENABLED] ?: true,
                showIqamahCountdown = prefs[Keys.SHOW_IQAMAH_COUNTDOWN] ?: true,
                iqamahFajrEnabled = prefs[Keys.IQAMAH_FAJR_ENABLED] ?: true,
                iqamahDhuhrEnabled = prefs[Keys.IQAMAH_DHUHR_ENABLED] ?: true,
                iqamahAsrEnabled = prefs[Keys.IQAMAH_ASR_ENABLED] ?: true,
                iqamahMaghribEnabled = prefs[Keys.IQAMAH_MAGHRIB_ENABLED] ?: true,
                iqamahIshaEnabled = prefs[Keys.IQAMAH_ISHA_ENABLED] ?: true,
                iqamahFajrDelay = (prefs[Keys.IQAMAH_FAJR_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_FAJR_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahDhuhrDelay = (prefs[Keys.IQAMAH_DHUHR_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_DHUHR_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahAsrDelay = (prefs[Keys.IQAMAH_ASR_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_ASR_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahMaghribDelay = (prefs[Keys.IQAMAH_MAGHRIB_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_MAGHRIB_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahIshaDelay = (prefs[Keys.IQAMAH_ISHA_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_ISHA_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahFridayMode = FridayIqamahMode.fromKey(prefs[Keys.IQAMAH_FRIDAY_MODE]),
                iqamahFridayDelay = (prefs[Keys.IQAMAH_FRIDAY_DELAY] ?: UserPreferences.DEFAULT_IQAMAH_FRIDAY_MINUTES)
                    .coerceIn(UserPreferences.MIN_IQAMAH_DELAY_MINUTES, UserPreferences.MAX_IQAMAH_DELAY_MINUTES),
                iqamahSoundMode = IqamahSoundMode.fromKey(prefs[Keys.IQAMAH_SOUND_MODE]),
                customIqamahAudioPath = prefs[Keys.CUSTOM_IQAMAH_AUDIO_PATH]?.ifBlank { null },
                customIqamahAudioName = prefs[Keys.CUSTOM_IQAMAH_AUDIO_NAME]?.ifBlank { null }
            )
        }

    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.adhanDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setUseGpsLocation(useGps: Boolean) {
        context.adhanDataStore.edit { it[Keys.USE_GPS_LOCATION] = useGps }
    }

    suspend fun saveGpsCoordinates(
        latitude: Double,
        longitude: Double,
        labelEn: String,
        labelAr: String
    ) {
        context.adhanDataStore.edit {
            it[Keys.USE_GPS_LOCATION] = true
            it[Keys.LATITUDE] = latitude
            it[Keys.LONGITUDE] = longitude
            it[Keys.CITY_PRESET_ID] = "gps"
            it[Keys.CITY_NAME_EN] = labelEn
            it[Keys.CITY_NAME_AR] = labelAr
        }
    }

    suspend fun selectManualCity(city: CityPreset) {
        context.adhanDataStore.edit {
            it[Keys.USE_GPS_LOCATION] = false
            it[Keys.LATITUDE] = city.latitude
            it[Keys.LONGITUDE] = city.longitude
            it[Keys.CITY_PRESET_ID] = city.id
            it[Keys.CITY_NAME_EN] = "${city.nameEn}, ${city.countryEn}"
            it[Keys.CITY_NAME_AR] = "${city.nameAr}، ${city.countryAr}"
        }
    }

    suspend fun setCustomCoordinates(latitude: Double, longitude: Double, label: String) {
        context.adhanDataStore.edit {
            it[Keys.USE_GPS_LOCATION] = false
            it[Keys.LATITUDE] = latitude
            it[Keys.LONGITUDE] = longitude
            it[Keys.CITY_PRESET_ID] = "custom"
            it[Keys.CITY_NAME_EN] = label
            it[Keys.CITY_NAME_AR] = label
        }
    }

    suspend fun setCalculationMethod(method: CalculationMethodOption) {
        context.adhanDataStore.edit { it[Keys.CALCULATION_METHOD] = method.key }
    }

    suspend fun setPrayerOffset(prayer: PrayerType, minutes: Int) {
        val clamped = minutes.coerceIn(
            UserPreferences.MIN_OFFSET_MINUTES,
            UserPreferences.MAX_OFFSET_MINUTES
        )
        context.adhanDataStore.edit {
            when (prayer) {
                PrayerType.FAJR -> it[Keys.FAJR_OFFSET] = clamped
                PrayerType.DHUHR -> it[Keys.DHUHR_OFFSET] = clamped
                PrayerType.ASR -> it[Keys.ASR_OFFSET] = clamped
                PrayerType.MAGHRIB -> it[Keys.MAGHRIB_OFFSET] = clamped
                PrayerType.ISHA -> it[Keys.ISHA_OFFSET] = clamped
                PrayerType.SUNRISE -> Unit
            }
        }
    }

    suspend fun setPrayerEnabled(prayer: PrayerType, enabled: Boolean) {
        context.adhanDataStore.edit {
            when (prayer) {
                PrayerType.FAJR -> it[Keys.FAJR_ENABLED] = enabled
                PrayerType.DHUHR -> it[Keys.DHUHR_ENABLED] = enabled
                PrayerType.ASR -> it[Keys.ASR_ENABLED] = enabled
                PrayerType.MAGHRIB -> it[Keys.MAGHRIB_ENABLED] = enabled
                PrayerType.ISHA -> it[Keys.ISHA_ENABLED] = enabled
                PrayerType.SUNRISE -> Unit
            }
        }
    }

    suspend fun setAudioChannelMode(mode: AudioChannelMode) {
        context.adhanDataStore.edit { it[Keys.AUDIO_CHANNEL_MODE] = mode.key }
    }

    suspend fun setPlaybackMode(mode: PlaybackMode) {
        context.adhanDataStore.edit { it[Keys.PLAYBACK_MODE] = mode.key }
    }

    suspend fun setCustomStandardAudio(path: String?, displayName: String?) {
        context.adhanDataStore.edit {
            if (path == null) {
                it.remove(Keys.CUSTOM_STANDARD_AUDIO_PATH)
                it.remove(Keys.CUSTOM_STANDARD_AUDIO_NAME)
            } else {
                it[Keys.CUSTOM_STANDARD_AUDIO_PATH] = path
                it[Keys.CUSTOM_STANDARD_AUDIO_NAME] = displayName.orEmpty()
            }
        }
    }

    suspend fun setCustomFajrAudio(path: String?, displayName: String?) {
        context.adhanDataStore.edit {
            if (path == null) {
                it.remove(Keys.CUSTOM_FAJR_AUDIO_PATH)
                it.remove(Keys.CUSTOM_FAJR_AUDIO_NAME)
            } else {
                it[Keys.CUSTOM_FAJR_AUDIO_PATH] = path
                it[Keys.CUSTOM_FAJR_AUDIO_NAME] = displayName.orEmpty()
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.adhanDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.adhanDataStore.edit { it[Keys.APP_LANGUAGE] = language.key }
    }

    // --- Iqamah mutators ---

    suspend fun setIqamahEnabled(enabled: Boolean) {
        context.adhanDataStore.edit { it[Keys.IQAMAH_ENABLED] = enabled }
    }

    suspend fun setShowIqamahCountdown(show: Boolean) {
        context.adhanDataStore.edit { it[Keys.SHOW_IQAMAH_COUNTDOWN] = show }
    }

    suspend fun setIqamahPrayerEnabled(prayer: PrayerType, enabled: Boolean) {
        context.adhanDataStore.edit {
            when (prayer) {
                PrayerType.FAJR -> it[Keys.IQAMAH_FAJR_ENABLED] = enabled
                PrayerType.DHUHR -> it[Keys.IQAMAH_DHUHR_ENABLED] = enabled
                PrayerType.ASR -> it[Keys.IQAMAH_ASR_ENABLED] = enabled
                PrayerType.MAGHRIB -> it[Keys.IQAMAH_MAGHRIB_ENABLED] = enabled
                PrayerType.ISHA -> it[Keys.IQAMAH_ISHA_ENABLED] = enabled
                PrayerType.SUNRISE -> Unit
            }
        }
    }

    suspend fun setIqamahDelay(prayer: PrayerType, minutes: Int) {
        val clamped = minutes.coerceIn(
            UserPreferences.MIN_IQAMAH_DELAY_MINUTES,
            UserPreferences.MAX_IQAMAH_DELAY_MINUTES
        )
        context.adhanDataStore.edit {
            when (prayer) {
                PrayerType.FAJR -> it[Keys.IQAMAH_FAJR_DELAY] = clamped
                PrayerType.DHUHR -> it[Keys.IQAMAH_DHUHR_DELAY] = clamped
                PrayerType.ASR -> it[Keys.IQAMAH_ASR_DELAY] = clamped
                PrayerType.MAGHRIB -> it[Keys.IQAMAH_MAGHRIB_DELAY] = clamped
                PrayerType.ISHA -> it[Keys.IQAMAH_ISHA_DELAY] = clamped
                PrayerType.SUNRISE -> Unit
            }
        }
    }

    suspend fun setIqamahFridayMode(mode: FridayIqamahMode) {
        context.adhanDataStore.edit { it[Keys.IQAMAH_FRIDAY_MODE] = mode.key }
    }

    suspend fun setIqamahFridayDelay(minutes: Int) {
        val clamped = minutes.coerceIn(
            UserPreferences.MIN_IQAMAH_DELAY_MINUTES,
            UserPreferences.MAX_IQAMAH_DELAY_MINUTES
        )
        context.adhanDataStore.edit { it[Keys.IQAMAH_FRIDAY_DELAY] = clamped }
    }

    suspend fun setIqamahSoundMode(mode: IqamahSoundMode) {
        context.adhanDataStore.edit { it[Keys.IQAMAH_SOUND_MODE] = mode.key }
    }

    /**
     * Migrates any legacy chime/melody Iqamah sound preference saved in older releases
     * directly to the built-in real vocal Iqamah recording.
     */
    suspend fun migrateLegacyIqamahSoundMode() {
        context.adhanDataStore.edit { prefs ->
            val current = prefs[Keys.IQAMAH_SOUND_MODE]
            if (current == "soft_chime" || current == "chime" || current == "melody") {
                prefs[Keys.IQAMAH_SOUND_MODE] = IqamahSoundMode.VOCAL_IQAMAH.key
            }
        }
    }

    suspend fun setCustomIqamahAudio(path: String?, displayName: String?) {
        context.adhanDataStore.edit {
            if (path == null) {
                it.remove(Keys.CUSTOM_IQAMAH_AUDIO_PATH)
                it.remove(Keys.CUSTOM_IQAMAH_AUDIO_NAME)
            } else {
                it[Keys.CUSTOM_IQAMAH_AUDIO_PATH] = path
                it[Keys.CUSTOM_IQAMAH_AUDIO_NAME] = displayName.orEmpty()
                it[Keys.IQAMAH_SOUND_MODE] = IqamahSoundMode.CUSTOM_MP3.key
            }
        }
    }
}
