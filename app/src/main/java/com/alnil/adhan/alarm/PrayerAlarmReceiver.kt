package com.alnil.adhan.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.service.AdhanPlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Receives exact alarms from AlarmManager, acquires a brief CPU wake lock for reliable
 * screen-off handoff to AdhanPlaybackService, and reschedules upcoming daily prayers.
 */
class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.i(TAG, "Received alarm action=$action")

        when (action) {
            PrayerAlarmScheduler.ACTION_PRAYER_ALARM -> {
                val prayerType = PrayerType.fromId(
                    intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                ) ?: PrayerType.DHUHR

                acquireBriefWakeLock(context)
                val localizedCtx = com.alnil.adhan.util.LocaleContextHelper.localizedContext(context)
                AdhanPlaybackService.startAdhan(localizedCtx, prayerType, isTest = false)
                rescheduleAsync(context)
            }
            PrayerAlarmScheduler.ACTION_IQAMAH_ALARM -> {
                val prayerType = PrayerType.fromId(
                    intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                ) ?: PrayerType.DHUHR

                acquireBriefWakeLock(context)
                val localizedCtx = com.alnil.adhan.util.LocaleContextHelper.localizedContext(context)
                AdhanPlaybackService.startIqamah(localizedCtx, prayerType, isTest = false)
                rescheduleAsync(context)
            }
            PrayerAlarmScheduler.ACTION_TEST_ADHAN -> {
                val prayerType = PrayerType.fromId(
                    intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                ) ?: PrayerType.DHUHR

                acquireBriefWakeLock(context)
                val localizedCtx = com.alnil.adhan.util.LocaleContextHelper.localizedContext(context)
                AdhanPlaybackService.startAdhan(localizedCtx, prayerType, isTest = true)
            }
            PrayerAlarmScheduler.ACTION_DAILY_RESCHEDULE -> {
                rescheduleAsync(context)
            }
        }
    }

    private fun acquireBriefWakeLock(context: Context) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return
        val lock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AlNilAdhan::AlarmReceiverHandoff"
        )
        lock.setReferenceCounted(false)
        lock.acquire(15_000L)
    }

    private fun rescheduleAsync(context: Context) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(appContext).current()
                // Add 5s buffer so the just-fired prayer is not re-scheduled for the same instant
                val nextNow = Instant.now().plusSeconds(5)
                PrayerAlarmScheduler.scheduleDailyPrayers(
                    context = appContext,
                    preferences = prefs,
                    now = nextNow
                )
                com.alnil.adhan.widget.AlNilWidgetUpdater.refreshAllWidgets(
                    context = appContext,
                    preferences = prefs,
                    now = nextNow
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reschedule daily prayers after alarm", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PrayerAlarmReceiver"
    }
}
