package com.alnil.adhan.ui

import android.app.Application
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alnil.adhan.AdhanApplication
import com.alnil.adhan.alarm.PrayerAlarmScheduler
import com.alnil.adhan.data.CustomAudioStorage
import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.LocationHelper
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityPreset
import com.alnil.adhan.model.DailyPrayerSchedule
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode
import com.alnil.adhan.service.AdhanPlaybackService
import com.alnil.adhan.service.AdhanPlaybackState
import com.alnil.adhan.util.AppPermissionStatus
import com.alnil.adhan.util.PermissionUtils
import com.alnil.adhan.widget.AlNilWidgetUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class UiMessageType {
    GPS_UPDATED,
    GPS_FAILED,
    CUSTOM_AUDIO_IMPORTED,
    CUSTOM_AUDIO_FAILED,
    TEST_ADHAN_SCHEDULED
}

data class AdhanUiState(
    val isLoaded: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val now: Instant = Instant.now(),
    val schedule: DailyPrayerSchedule? = null,
    val playbackState: AdhanPlaybackState = AdhanPlaybackState(),
    val permissionStatus: AppPermissionStatus = AppPermissionStatus(
        notificationsGranted = false,
        locationGranted = false,
        exactAlarmGranted = false,
        batteryOptimizationIgnored = false
    ),
    val isFetchingGps: Boolean = false,
    val testAdhanCountdownSeconds: Int? = null,
    val showOnboardingOverlay: Boolean = false
)

class AdhanViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = (application as AdhanApplication).preferencesRepository

    private val permissionStatusFlow = MutableStateFlow(PermissionUtils.checkAll(appContext))
    private val isFetchingGpsFlow = MutableStateFlow(false)
    private val testAdhanCountdownFlow = MutableStateFlow<Int?>(null)
    private val manualOnboardingOpenFlow = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<UiMessageType>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMessageType> = _messages.asSharedFlow()

    private var testCountdownJob: Job? = null

    private val tickerFlow = flow {
        while (true) {
            emit(Instant.now())
            delay(1_000L)
        }
    }

    private data class AuxiliaryState(
        val permissionStatus: AppPermissionStatus,
        val isFetchingGps: Boolean,
        val testCountdown: Int?,
        val manualOnboardingOpen: Boolean
    )

    private val auxiliaryFlow = combine(
        permissionStatusFlow,
        isFetchingGpsFlow,
        testAdhanCountdownFlow,
        manualOnboardingOpenFlow
    ) { perms, fetchingGps, countdown, manualOnboarding ->
        AuxiliaryState(perms, fetchingGps, countdown, manualOnboarding)
    }

    val uiState: StateFlow<AdhanUiState> = combine(
        repository.preferencesFlow,
        tickerFlow,
        AdhanPlaybackService.playbackState,
        auxiliaryFlow
    ) { prefs, now, playback, aux ->
        val schedule = PrayerTimeCalculator.calculateSchedule(
            now = now,
            zoneId = ZoneId.systemDefault(),
            preferences = prefs
        )
        AdhanUiState(
            isLoaded = true,
            preferences = prefs,
            now = now,
            schedule = schedule,
            playbackState = playback,
            permissionStatus = aux.permissionStatus,
            isFetchingGps = aux.isFetchingGps,
            testAdhanCountdownSeconds = aux.testCountdown,
            showOnboardingOverlay = !prefs.onboardingCompleted || aux.manualOnboardingOpen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AdhanUiState(
            permissionStatus = PermissionUtils.checkAll(appContext)
        )
    )

    fun refreshPermissionStatus() {
        permissionStatusFlow.value = PermissionUtils.checkAll(appContext)
        viewModelScope.launch {
            val osLocales = AppCompatDelegate.getApplicationLocales()
            val prefs = repository.current()
            val expectedLanguage = if (osLocales.isEmpty) {
                AppLanguage.SYSTEM
            } else {
                AppLanguage.fromLocaleTag(osLocales[0]?.toLanguageTag())
            }
            val updatedPrefs = if (prefs.appLanguage != expectedLanguage) {
                repository.setAppLanguage(expectedLanguage)
                com.alnil.adhan.service.AdhanNotificationHelper.ensureChannels(appContext, expectedLanguage)
                prefs.copy(appLanguage = expectedLanguage)
            } else {
                prefs
            }
            PrayerAlarmScheduler.scheduleDailyPrayers(appContext, updatedPrefs)
            AlNilWidgetUpdater.refreshAllWidgets(appContext, updatedPrefs)
        }
    }

    fun completeOnboarding() {
        manualOnboardingOpenFlow.value = false
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
            val prefs = repository.current()
            PrayerAlarmScheduler.scheduleDailyPrayers(appContext, prefs)
            AlNilWidgetUpdater.refreshAllWidgets(appContext, prefs)
        }
    }

    fun reopenOnboarding() {
        manualOnboardingOpenFlow.value = true
    }

    fun selectManualCity(city: CityPreset) {
        viewModelScope.launch {
            repository.selectManualCity(city)
            rescheduleAlarms()
        }
    }

    fun setCustomCoordinates(latitude: Double, longitude: Double, label: String) {
        viewModelScope.launch {
            repository.setCustomCoordinates(latitude, longitude, label)
            rescheduleAlarms()
        }
    }

    fun refreshGpsLocation() {
        if (isFetchingGpsFlow.value) return
        viewModelScope.launch {
            isFetchingGpsFlow.value = true
            try {
                val resolved = LocationHelper.fetchCurrentLocation(appContext)
                if (resolved != null) {
                    repository.saveGpsCoordinates(
                        latitude = resolved.latitude,
                        longitude = resolved.longitude,
                        labelEn = resolved.labelEn,
                        labelAr = resolved.labelAr
                    )
                    rescheduleAlarms()
                    _messages.tryEmit(UiMessageType.GPS_UPDATED)
                } else {
                    _messages.tryEmit(UiMessageType.GPS_FAILED)
                }
            } finally {
                isFetchingGpsFlow.value = false
            }
        }
    }

    fun setCalculationMethod(method: CalculationMethodOption) {
        viewModelScope.launch {
            repository.setCalculationMethod(method)
            rescheduleAlarms()
        }
    }

    fun adjustPrayerOffset(prayer: PrayerType, deltaMinutes: Int) {
        viewModelScope.launch {
            val current = repository.current().offsetFor(prayer)
            val updated = (current + deltaMinutes).coerceIn(
                UserPreferences.MIN_OFFSET_MINUTES,
                UserPreferences.MAX_OFFSET_MINUTES
            )
            repository.setPrayerOffset(prayer, updated)
            rescheduleAlarms()
        }
    }

    fun resetAllOffsets() {
        viewModelScope.launch {
            for (prayer in PrayerType.alarmPrayers) {
                repository.setPrayerOffset(prayer, 0)
            }
            rescheduleAlarms()
        }
    }

    fun togglePrayerEnabled(prayer: PrayerType, enabled: Boolean) {
        viewModelScope.launch {
            repository.setPrayerEnabled(prayer, enabled)
            rescheduleAlarms()
        }
    }

    fun setAudioChannelMode(mode: AudioChannelMode) {
        viewModelScope.launch {
            repository.setAudioChannelMode(mode)
        }
    }

    fun setPlaybackMode(mode: com.alnil.adhan.model.PlaybackMode) {
        viewModelScope.launch {
            repository.setPlaybackMode(mode)
            AlNilWidgetUpdater.refreshAllWidgets(appContext)
        }
    }

    fun testCurrentPlaybackMode() {
        AdhanPlaybackService.startAdhan(appContext, PrayerType.DHUHR, isTest = true)
    }

    fun importCustomAudio(uri: Uri, isFajr: Boolean) {
        viewModelScope.launch {
            val result = CustomAudioStorage.importAudio(appContext, uri, isFajr)
            result.onSuccess { imported ->
                if (isFajr) {
                    repository.setCustomFajrAudio(imported.absolutePath, imported.displayName)
                } else {
                    repository.setCustomStandardAudio(imported.absolutePath, imported.displayName)
                }
                _messages.tryEmit(UiMessageType.CUSTOM_AUDIO_IMPORTED)
            }.onFailure {
                _messages.tryEmit(UiMessageType.CUSTOM_AUDIO_FAILED)
            }
        }
    }

    fun clearCustomAudio(isFajr: Boolean) {
        viewModelScope.launch {
            CustomAudioStorage.clearAudio(appContext, isFajr)
            if (isFajr) {
                repository.setCustomFajrAudio(null, null)
            } else {
                repository.setCustomStandardAudio(null, null)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun toggleLightDarkQuick() {
        viewModelScope.launch {
            val current = repository.current().themeMode
            val next = when (current) {
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.DARK
                ThemeMode.SYSTEM -> ThemeMode.DARK
            }
            repository.setThemeMode(next)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
            com.alnil.adhan.util.LocaleContextHelper.applyAppLanguage(appContext, language)
            com.alnil.adhan.service.AdhanNotificationHelper.ensureChannels(appContext, language)
            AlNilWidgetUpdater.refreshAllWidgets(appContext)
        }
    }

    fun scheduleTestAdhanIn10Seconds() {
        PrayerAlarmScheduler.scheduleTestAdhanInTenSeconds(appContext, PrayerType.DHUHR)
        _messages.tryEmit(UiMessageType.TEST_ADHAN_SCHEDULED)

        testCountdownJob?.cancel()
        testCountdownJob = viewModelScope.launch {
            for (sec in 10 downTo 1) {
                if (!isActive) break
                testAdhanCountdownFlow.value = sec
                delay(1_000L)
            }
            testAdhanCountdownFlow.value = null
        }
    }

    fun cancelTestAdhan() {
        testCountdownJob?.cancel()
        testCountdownJob = null
        testAdhanCountdownFlow.value = null
        PrayerAlarmScheduler.cancelTestAdhan(appContext)
    }

    fun previewAdhan(prayerType: PrayerType) {
        AdhanPlaybackService.startAdhan(appContext, prayerType, isTest = true)
    }

    fun stopAdhan() {
        if (AdhanPlaybackService.playbackState.value.isIqamah) {
            AdhanPlaybackService.stopIqamah(appContext)
        } else {
            AdhanPlaybackService.stopAdhan(appContext)
        }
    }

    // --- Iqamah actions ---

    fun setIqamahEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setIqamahEnabled(enabled)
            rescheduleAlarms()
        }
    }

    fun setShowIqamahCountdown(show: Boolean) {
        viewModelScope.launch {
            repository.setShowIqamahCountdown(show)
            AlNilWidgetUpdater.refreshAllWidgets(appContext)
        }
    }

    fun setIqamahPrayerEnabled(prayer: PrayerType, enabled: Boolean) {
        viewModelScope.launch {
            repository.setIqamahPrayerEnabled(prayer, enabled)
            rescheduleAlarms()
        }
    }

    fun adjustIqamahDelay(prayer: PrayerType, deltaMinutes: Int) {
        viewModelScope.launch {
            val current = repository.current().iqamahDelayMinutesFor(prayer)
            val updated = (current + deltaMinutes).coerceIn(
                UserPreferences.MIN_IQAMAH_DELAY_MINUTES,
                UserPreferences.MAX_IQAMAH_DELAY_MINUTES
            )
            repository.setIqamahDelay(prayer, updated)
            rescheduleAlarms()
        }
    }

    fun resetIqamahDelays() {
        viewModelScope.launch {
            repository.setIqamahDelay(PrayerType.FAJR, UserPreferences.DEFAULT_IQAMAH_FAJR_MINUTES)
            repository.setIqamahDelay(PrayerType.DHUHR, UserPreferences.DEFAULT_IQAMAH_DHUHR_MINUTES)
            repository.setIqamahDelay(PrayerType.ASR, UserPreferences.DEFAULT_IQAMAH_ASR_MINUTES)
            repository.setIqamahDelay(PrayerType.MAGHRIB, UserPreferences.DEFAULT_IQAMAH_MAGHRIB_MINUTES)
            repository.setIqamahDelay(PrayerType.ISHA, UserPreferences.DEFAULT_IQAMAH_ISHA_MINUTES)
            repository.setIqamahFridayDelay(UserPreferences.DEFAULT_IQAMAH_FRIDAY_MINUTES)
            rescheduleAlarms()
        }
    }

    fun setIqamahFridayMode(mode: com.alnil.adhan.model.FridayIqamahMode) {
        viewModelScope.launch {
            repository.setIqamahFridayMode(mode)
            rescheduleAlarms()
        }
    }

    fun adjustIqamahFridayDelay(deltaMinutes: Int) {
        viewModelScope.launch {
            val current = repository.current().iqamahFridayDelay
            val updated = (current + deltaMinutes).coerceIn(
                UserPreferences.MIN_IQAMAH_DELAY_MINUTES,
                UserPreferences.MAX_IQAMAH_DELAY_MINUTES
            )
            repository.setIqamahFridayDelay(updated)
            rescheduleAlarms()
        }
    }

    fun setIqamahSoundMode(mode: com.alnil.adhan.model.IqamahSoundMode) {
        viewModelScope.launch {
            repository.setIqamahSoundMode(mode)
        }
    }

    fun importCustomIqamahAudio(uri: Uri) {
        viewModelScope.launch {
            val result = CustomAudioStorage.importIqamahAudio(appContext, uri)
            result.onSuccess { imported ->
                repository.setCustomIqamahAudio(imported.absolutePath, imported.displayName)
                _messages.tryEmit(UiMessageType.CUSTOM_AUDIO_IMPORTED)
            }.onFailure {
                _messages.tryEmit(UiMessageType.CUSTOM_AUDIO_FAILED)
            }
        }
    }

    fun clearCustomIqamahAudio() {
        viewModelScope.launch {
            CustomAudioStorage.clearIqamahAudio(appContext)
            repository.setCustomIqamahAudio(null, null)
            if (repository.current().iqamahSoundMode == com.alnil.adhan.model.IqamahSoundMode.CUSTOM_MP3) {
                repository.setIqamahSoundMode(com.alnil.adhan.model.IqamahSoundMode.VOCAL_IQAMAH)
            }
        }
    }

    fun testIqamahAlert() {
        AdhanPlaybackService.startIqamah(appContext, PrayerType.DHUHR, isTest = true)
    }

    private suspend fun rescheduleAlarms() {
        val prefs = repository.current()
        PrayerAlarmScheduler.scheduleDailyPrayers(appContext, prefs)
        AlNilWidgetUpdater.refreshAllWidgets(appContext, prefs)
    }
}
