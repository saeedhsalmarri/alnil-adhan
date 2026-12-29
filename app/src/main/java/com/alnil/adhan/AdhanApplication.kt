package com.alnil.adhan

import android.app.Application
import com.alnil.adhan.alarm.PrayerAlarmScheduler
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.service.AdhanNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdhanApplication : Application() {

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(this)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AdhanNotificationHelper.ensureChannels(this)
        appScope.launch {
            preferencesRepository.migrateLegacyIqamahSoundMode()
            val prefs = preferencesRepository.current()
            AdhanNotificationHelper.ensureChannels(this@AdhanApplication, prefs.appLanguage)
            PrayerAlarmScheduler.scheduleDailyPrayers(this@AdhanApplication, prefs)
            com.alnil.adhan.widget.AlNilWidgetUpdater.refreshAllWidgets(this@AdhanApplication, prefs)
        }
    }
}
