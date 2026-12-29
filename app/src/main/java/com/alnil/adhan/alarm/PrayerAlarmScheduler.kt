package com.alnil.adhan.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.util.PermissionUtils
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Exact prayer alarm scheduler built strictly on Android's AlarmManager.setExactAndAllowWhileIdle().
 * Does NOT use WorkManager.
 */
object PrayerAlarmScheduler {

    private const val TAG = "PrayerAlarmScheduler"

    const val ACTION_PRAYER_ALARM = "com.alnil.adhan.action.PRAYER_ALARM"
    const val ACTION_IQAMAH_ALARM = "com.alnil.adhan.action.IQAMAH_ALARM"
    const val ACTION_TEST_ADHAN = "com.alnil.adhan.action.TEST_ADHAN"
    const val ACTION_DAILY_RESCHEDULE = "com.alnil.adhan.action.DAILY_RESCHEDULE"

    const val EXTRA_PRAYER_ID = "extra_prayer_id"

    // Adhan request codes (1001..1005)
    private const val REQUEST_CODE_FAJR = 1001
    private const val REQUEST_CODE_DHUHR = 1002
    private const val REQUEST_CODE_ASR = 1003
    private const val REQUEST_CODE_MAGHRIB = 1004
    private const val REQUEST_CODE_ISHA = 1005
    private const val REQUEST_CODE_DAILY_ROLLOVER = 1099
    private const val REQUEST_CODE_TEST_ADHAN = 1999

    // Separate Iqamah request codes (2001..2005) so Iqamah alarms NEVER cancel or overwrite Adhan alarms
    private const val REQUEST_CODE_IQAMAH_FAJR = 2001
    private const val REQUEST_CODE_IQAMAH_DHUHR = 2002
    private const val REQUEST_CODE_IQAMAH_ASR = 2003
    private const val REQUEST_CODE_IQAMAH_MAGHRIB = 2004
    private const val REQUEST_CODE_IQAMAH_ISHA = 2005

    /**
     * Cancels stale alarms and schedules the next upcoming occurrence of each enabled
     * daily prayer (Fajr, Dhuhr, Asr, Maghrib, Isha), each enabled Iqamah alert (using
     * separate request codes), and a daily rollover safety alarm.
     */
    fun scheduleDailyPrayers(
        context: Context,
        preferences: UserPreferences,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return

        cancelAllPrayerAlarms(context, alarmManager)

        val upcoming = PrayerTimeCalculator.upcomingEnabledPrayers(now, zoneId, preferences)

        // Schedule the earliest upcoming occurrence for each prayer type
        val nextByType = linkedMapOf<PrayerType, Instant>()
        for (entry in upcoming) {
            if (!nextByType.containsKey(entry.type)) {
                nextByType[entry.type] = entry.time
            }
        }

        for ((prayerType, triggerInstant) in nextByType) {
            val pendingIntent = buildPrayerPendingIntent(context, prayerType)
            scheduleExact(
                context = context,
                alarmManager = alarmManager,
                triggerAtMillis = triggerInstant.toEpochMilli(),
                pendingIntent = pendingIntent
            )
            Log.i(TAG, "Scheduled exact Adhan alarm for ${prayerType.id} at $triggerInstant")
        }

        // Schedule separate Iqamah alarms (disjoint request codes 2001..2005)
        scheduleDailyIqamahs(context, alarmManager, preferences, now, zoneId)

        // Schedule daily rollover right after midnight (00:05 local time tomorrow)
        val nextMidnightRollover = ZonedDateTime.ofInstant(now, zoneId)
            .toLocalDate()
            .plusDays(1)
            .atTime(0, 5)
            .atZone(zoneId)
            .toInstant()
        scheduleExact(
            context = context,
            alarmManager = alarmManager,
            triggerAtMillis = nextMidnightRollover.toEpochMilli(),
            pendingIntent = buildRolloverPendingIntent(context)
        )
    }

    private fun scheduleDailyIqamahs(
        context: Context,
        alarmManager: AlarmManager,
        preferences: UserPreferences,
        now: Instant,
        zoneId: ZoneId
    ) {
        cancelAllIqamahAlarms(context, alarmManager)
        if (!preferences.iqamahEnabled) return

        val upcomingIqamahs = PrayerTimeCalculator.upcomingEnabledIqamahs(now, zoneId, preferences)
        val nextIqamahByType = linkedMapOf<PrayerType, Instant>()
        for (window in upcomingIqamahs) {
            if (!nextIqamahByType.containsKey(window.prayerType)) {
                nextIqamahByType[window.prayerType] = window.iqamahTime
            }
        }

        for ((prayerType, triggerInstant) in nextIqamahByType) {
            val pendingIntent = buildIqamahPendingIntent(context, prayerType)
            scheduleExact(
                context = context,
                alarmManager = alarmManager,
                triggerAtMillis = triggerInstant.toEpochMilli(),
                pendingIntent = pendingIntent
            )
            Log.i(TAG, "Scheduled exact Iqamah alarm for ${prayerType.id} at $triggerInstant")
        }
    }

    /**
     * Schedules a real exact alarm 10 seconds from now using the same AlarmManager pipeline
     * so users can lock their screen and verify full background Adhan playback.
     */
    fun scheduleTestAdhanInTenSeconds(
        context: Context,
        prayerType: PrayerType = PrayerType.DHUHR
    ): Long {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return 0L
        val triggerAtMillis = System.currentTimeMillis() + 10_000L
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_TEST_ADHAN
            putExtra(EXTRA_PRAYER_ID, prayerType.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TEST_ADHAN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExact(context, alarmManager, triggerAtMillis, pendingIntent)
        Log.i(TAG, "Scheduled test Adhan alarm in 10 seconds (trigger=$triggerAtMillis)")
        return triggerAtMillis
    }

    fun cancelTestAdhan(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_TEST_ADHAN
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TEST_ADHAN,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun scheduleExact(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (PermissionUtils.canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                // Graceful fallback if user hasn't granted SCHEDULE_EXACT_ALARM yet
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission denied; falling back to inexact allowWhileIdle", se)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAllPrayerAlarms(context: Context, alarmManager: AlarmManager) {
        for (prayerType in PrayerType.alarmPrayers) {
            val pi = buildPrayerPendingIntent(context, prayerType)
            alarmManager.cancel(pi)
        }
        alarmManager.cancel(buildRolloverPendingIntent(context))
    }

    private fun cancelAllIqamahAlarms(context: Context, alarmManager: AlarmManager) {
        for (prayerType in PrayerType.alarmPrayers) {
            val pi = buildIqamahPendingIntent(context, prayerType)
            alarmManager.cancel(pi)
        }
    }

    private fun buildPrayerPendingIntent(
        context: Context,
        prayerType: PrayerType
    ): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_PRAYER_ALARM
            putExtra(EXTRA_PRAYER_ID, prayerType.id)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(prayerType),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildIqamahPendingIntent(
        context: Context,
        prayerType: PrayerType
    ): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_IQAMAH_ALARM
            putExtra(EXTRA_PRAYER_ID, prayerType.id)
        }
        return PendingIntent.getBroadcast(
            context,
            iqamahRequestCodeFor(prayerType),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildRolloverPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = ACTION_DAILY_RESCHEDULE
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_ROLLOVER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCodeFor(prayerType: PrayerType): Int = when (prayerType) {
        PrayerType.FAJR -> REQUEST_CODE_FAJR
        PrayerType.DHUHR -> REQUEST_CODE_DHUHR
        PrayerType.ASR -> REQUEST_CODE_ASR
        PrayerType.MAGHRIB -> REQUEST_CODE_MAGHRIB
        PrayerType.ISHA -> REQUEST_CODE_ISHA
        PrayerType.SUNRISE -> REQUEST_CODE_DAILY_ROLLOVER
    }

    private fun iqamahRequestCodeFor(prayerType: PrayerType): Int = when (prayerType) {
        PrayerType.FAJR -> REQUEST_CODE_IQAMAH_FAJR
        PrayerType.DHUHR -> REQUEST_CODE_IQAMAH_DHUHR
        PrayerType.ASR -> REQUEST_CODE_IQAMAH_ASR
        PrayerType.MAGHRIB -> REQUEST_CODE_IQAMAH_MAGHRIB
        PrayerType.ISHA -> REQUEST_CODE_IQAMAH_ISHA
        PrayerType.SUNRISE -> REQUEST_CODE_DAILY_ROLLOVER
    }
}
