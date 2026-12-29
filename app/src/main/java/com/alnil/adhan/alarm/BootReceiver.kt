package com.alnil.adhan.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.widget.AlNilWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Automatically reschedules all daily prayer alarms and refreshes Home Screen widgets
 * after device reboot, app update, date/time/timezone/locale changes, or exact-alarm
 * permission changes.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
        if (action !in supported) return

        Log.i(TAG, "Rescheduling daily prayer alarms and refreshing widgets due to $action")
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(appContext).current()
                PrayerAlarmScheduler.scheduleDailyPrayers(appContext, prefs)
                AlNilWidgetUpdater.refreshAllWidgets(appContext, prefs)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reschedule alarms or refresh widgets on $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
