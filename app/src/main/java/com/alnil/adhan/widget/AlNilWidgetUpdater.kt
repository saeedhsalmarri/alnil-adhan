package com.alnil.adhan.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.StyleSpan
import android.util.Log
import android.widget.RemoteViews
import com.alnil.adhan.MainActivity
import com.alnil.adhan.R
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.DailyPrayerSchedule
import com.alnil.adhan.model.PlaybackMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.util.LocaleContextHelper
import com.alnil.adhan.util.PermissionUtils
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/**
 * Offline-first, battery-friendly renderer and refresh scheduler for all 3 Al-Nil Adhan
 * Samsung One UI Home Screen widgets (2x1 Pill, 2x2 Square, 4x2 Wide Dashboard).
 *
 * Uses Android's native Chronometer(countDown=true) for smooth ticking without any
 * background polling service, and schedules at most one lightweight AlarmManager refresh
 * at the next prayer transition or midnight.
 */
object AlNilWidgetUpdater {

    private const val TAG = "AlNilWidgetUpdater"

    const val ACTION_WIDGET_REFRESH = "com.alnil.adhan.action.WIDGET_REFRESH"
    const val ACTION_TOGGLE_PLAYBACK_MODE = "com.alnil.adhan.action.WIDGET_TOGGLE_PLAYBACK_MODE"

    private const val REQUEST_CODE_OPEN_APP = 3001
    private const val REQUEST_CODE_TOGGLE_MODE = 3002
    private const val REQUEST_CODE_WIDGET_REFRESH_ALARM = 3099

    private const val LRI = "\u2066" // Left-to-Right Isolate
    private const val PDI = "\u2069" // Pop Directional Isolate

    private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
    private const val COLOR_GOLD_BRIGHT = 0xFFE4B95B.toInt()
    private const val COLOR_EMERALD_BRIGHT = 0xFF66DCB4.toInt()
    private const val COLOR_MUTED_NAME = 0xFFA8B8B1.toInt()
    private const val COLOR_MUTED_TIME = 0xFFD5DFDB.toInt()
    private const val COLOR_STRIP_MUTED_NAME = 0xFF9DB0A8.toInt()
    private const val COLOR_STRIP_MUTED_TIME = 0xFFE6EEEA.toInt()

    private val RTL_LANGUAGES = setOf("ar", "ur", "fa")

    /**
     * Refreshes all active instances of the 3 widget types and schedules the next
     * lightweight transition/midnight refresh alarm (or cancels it if no widgets are active).
     */
    suspend fun refreshAllWidgets(
        context: Context,
        preferences: UserPreferences? = null,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val pillIds = manager.getAppWidgetIds(ComponentName(appContext, AlNilPillWidgetProvider::class.java))
        val squareIds = manager.getAppWidgetIds(ComponentName(appContext, AlNilSquareWidgetProvider::class.java))
        val wideIds = manager.getAppWidgetIds(ComponentName(appContext, AlNilWideWidgetProvider::class.java))

        if (pillIds.isEmpty() && squareIds.isEmpty() && wideIds.isEmpty()) {
            cancelWidgetRefreshAlarm(appContext)
            return
        }

        val prefs = preferences ?: PreferencesRepository(appContext).current()
        val schedule = PrayerTimeCalculator.calculateSchedule(now, zoneId, prefs)

        if (pillIds.isNotEmpty()) {
            val views = buildPillRemoteViews(appContext, prefs, schedule, now, zoneId)
            for (id in pillIds) {
                manager.updateAppWidget(id, views)
            }
        }
        if (squareIds.isNotEmpty()) {
            val views = buildSquareRemoteViews(appContext, prefs, schedule, now, zoneId)
            for (id in squareIds) {
                manager.updateAppWidget(id, views)
            }
        }
        if (wideIds.isNotEmpty()) {
            val views = buildWideRemoteViews(appContext, prefs, schedule, now, zoneId)
            for (id in wideIds) {
                manager.updateAppWidget(id, views)
            }
        }

        scheduleNextWidgetRefreshAlarm(appContext, now, zoneId, schedule, prefs.showIqamahCountdown)
    }

    /**
     * Checks whether any of the 3 widget types currently has active Home Screen instances.
     */
    fun hasAnyActiveWidgets(context: Context): Boolean {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        return manager.getAppWidgetIds(ComponentName(appContext, AlNilPillWidgetProvider::class.java)).isNotEmpty() ||
            manager.getAppWidgetIds(ComponentName(appContext, AlNilSquareWidgetProvider::class.java)).isNotEmpty() ||
            manager.getAppWidgetIds(ComponentName(appContext, AlNilWideWidgetProvider::class.java)).isNotEmpty()
    }

    /**
     * Pure calculation of the next widget refresh instant:
     * the earliest future instant among (active Iqamah end + 2s), (next prayer + 2s),
     * and (next local midnight + 5s).
     */
    fun computeNextWidgetRefreshInstant(
        now: Instant,
        zoneId: ZoneId,
        schedule: DailyPrayerSchedule,
        showIqamahCountdown: Boolean = true
    ): Instant {
        val nextMidnight = ZonedDateTime.ofInstant(now, zoneId)
            .toLocalDate()
            .plusDays(1)
            .atTime(0, 0, 5)
            .atZone(zoneId)
            .toInstant()

        val candidates = buildList {
            if (showIqamahCountdown) {
                schedule.activeIqamah?.iqamahTime?.plusSeconds(2)?.let { add(it) }
            }
            schedule.nextPrayer?.time?.plusSeconds(2)?.let { add(it) }
            add(nextMidnight)
        }

        return candidates
            .filter { it.isAfter(now) }
            .minOrNull()
            ?: nextMidnight
    }

    /**
     * Formats a prayer time in strictly LTR isolate markers with Western/standard digits
     * so Arabic/Urdu/Persian RTL launchers never reverse colons or digits.
     */
    fun formatLtrTime(
        instant: Instant,
        zoneId: ZoneId,
        locale: Locale,
        is24Hour: Boolean,
        compact: Boolean = false
    ): String {
        val pattern = when {
            is24Hour -> "HH:mm"
            compact -> "h:mm"
            else -> "h:mm a"
        }
        val formatter = DateTimeFormatter.ofPattern(pattern, locale)
            .withDecimalStyle(DecimalStyle.STANDARD)
            .withZone(zoneId)
        return "$LRI${formatter.format(instant)}$PDI"
    }

    fun cancelWidgetRefreshAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildRefreshAlarmPendingIntent(context, PendingIntent.FLAG_NO_CREATE)
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun scheduleNextWidgetRefreshAlarm(
        context: Context,
        now: Instant,
        zoneId: ZoneId,
        schedule: DailyPrayerSchedule,
        showIqamahCountdown: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = computeNextWidgetRefreshInstant(
            now = now,
            zoneId = zoneId,
            schedule = schedule,
            showIqamahCountdown = showIqamahCountdown
        ).toEpochMilli()
        val pendingIntent = buildRefreshAlarmPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return

        try {
            if (PermissionUtils.canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Log.d(TAG, "Scheduled lightweight widget refresh alarm at ${Instant.ofEpochMilli(triggerAtMillis)}")
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm unavailable for widget refresh; falling back to inexact", se)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildPillRemoteViews(
        context: Context,
        prefs: UserPreferences,
        schedule: DailyPrayerSchedule,
        now: Instant,
        zoneId: ZoneId
    ): RemoteViews {
        val activeLocale = LocaleContextHelper.resolveActiveLocale(context, prefs.appLanguage)
        val localizedCtx = LocaleContextHelper.localizedContext(context, prefs.appLanguage)
        val isRtl = activeLocale.language.lowercase(Locale.ROOT) in RTL_LANGUAGES
        val is24Hour = DateFormat.is24HourFormat(context)

        val layoutRes = if (isRtl) R.layout.widget_pill_rtl else R.layout.widget_pill
        val views = RemoteViews(context.packageName, layoutRes)

        val activeIqamah = if (prefs.showIqamahCountdown) schedule.activeIqamah else null
        if (activeIqamah != null) {
            val prayerName = localizedCtx.getString(prayerNameRes(activeIqamah.prayerType))
            views.setTextViewText(
                R.id.widget_pill_prayer_name,
                localizedCtx.getString(R.string.widget_iqamah_prayer_format, prayerName)
            )
            views.setTextColor(R.id.widget_pill_prayer_name, COLOR_GOLD_BRIGHT)
            views.setTextViewText(
                R.id.widget_pill_prayer_time,
                formatLtrTime(activeIqamah.iqamahTime, zoneId, activeLocale, is24Hour, compact = false)
            )
            views.setTextColor(R.id.widget_pill_prayer_time, COLOR_EMERALD_BRIGHT)
            views.setTextColor(R.id.widget_pill_countdown, COLOR_GOLD_BRIGHT)
            bindCountdownChronometer(views, R.id.widget_pill_countdown, now, activeIqamah.iqamahTime)
        } else {
            val nextPrayer = schedule.nextPrayer
            if (nextPrayer != null) {
                views.setTextViewText(
                    R.id.widget_pill_prayer_name,
                    localizedCtx.getString(prayerNameRes(nextPrayer.type))
                )
                views.setTextColor(R.id.widget_pill_prayer_name, COLOR_WHITE)
                views.setTextViewText(
                    R.id.widget_pill_prayer_time,
                    formatLtrTime(nextPrayer.time, zoneId, activeLocale, is24Hour, compact = false)
                )
                views.setTextColor(R.id.widget_pill_prayer_time, COLOR_GOLD_BRIGHT)
                views.setTextColor(R.id.widget_pill_countdown, COLOR_EMERALD_BRIGHT)
                bindCountdownChronometer(views, R.id.widget_pill_countdown, now, nextPrayer.time)
            }
        }

        views.setOnClickPendingIntent(R.id.widget_root, buildOpenAppPendingIntent(context))
        return views
    }

    private fun buildSquareRemoteViews(
        context: Context,
        prefs: UserPreferences,
        schedule: DailyPrayerSchedule,
        now: Instant,
        zoneId: ZoneId
    ): RemoteViews {
        val activeLocale = LocaleContextHelper.resolveActiveLocale(context, prefs.appLanguage)
        val localizedCtx = LocaleContextHelper.localizedContext(context, prefs.appLanguage)
        val isRtl = activeLocale.language.lowercase(Locale.ROOT) in RTL_LANGUAGES
        val is24Hour = DateFormat.is24HourFormat(context)

        val layoutRes = if (isRtl) R.layout.widget_square_rtl else R.layout.widget_square
        val views = RemoteViews(context.packageName, layoutRes)

        val activeIqamah = if (prefs.showIqamahCountdown) schedule.activeIqamah else null
        if (activeIqamah != null) {
            val prayerName = localizedCtx.getString(prayerNameRes(activeIqamah.prayerType))
            views.setInt(R.id.widget_square_hero, "setBackgroundResource", R.drawable.bg_widget_hero_iqamah)
            views.setTextViewText(
                R.id.widget_square_next_name,
                localizedCtx.getString(R.string.widget_iqamah_prayer_format, prayerName)
            )
            views.setTextColor(R.id.widget_square_next_name, COLOR_GOLD_BRIGHT)
            views.setTextViewText(
                R.id.widget_square_next_time,
                formatLtrTime(activeIqamah.iqamahTime, zoneId, activeLocale, is24Hour, compact = false)
            )
            views.setTextColor(R.id.widget_square_next_time, COLOR_EMERALD_BRIGHT)
            views.setTextColor(R.id.widget_square_countdown, COLOR_GOLD_BRIGHT)
            bindCountdownChronometer(views, R.id.widget_square_countdown, now, activeIqamah.iqamahTime)
        } else {
            views.setInt(R.id.widget_square_hero, "setBackgroundResource", R.drawable.bg_widget_hero_inset)
            val nextPrayer = schedule.nextPrayer
            if (nextPrayer != null) {
                views.setTextViewText(
                    R.id.widget_square_next_name,
                    localizedCtx.getString(prayerNameRes(nextPrayer.type))
                )
                views.setTextColor(R.id.widget_square_next_name, COLOR_WHITE)
                views.setTextViewText(
                    R.id.widget_square_next_time,
                    formatLtrTime(nextPrayer.time, zoneId, activeLocale, is24Hour, compact = false)
                )
                views.setTextColor(R.id.widget_square_next_time, COLOR_GOLD_BRIGHT)
                views.setTextColor(R.id.widget_square_countdown, COLOR_EMERALD_BRIGHT)
                bindCountdownChronometer(views, R.id.widget_square_countdown, now, nextPrayer.time)
            }
        }

        val entriesByType = schedule.entries.associateBy { it.type }
        val highlightedType = activeIqamah?.prayerType ?: schedule.nextPrayer?.type

        val rows = listOf(
            Triple(PrayerType.FAJR, R.id.widget_row_fajr, R.id.widget_name_fajr to R.id.widget_time_fajr),
            Triple(PrayerType.DHUHR, R.id.widget_row_dhuhr, R.id.widget_name_dhuhr to R.id.widget_time_dhuhr),
            Triple(PrayerType.ASR, R.id.widget_row_asr, R.id.widget_name_asr to R.id.widget_time_asr),
            Triple(PrayerType.MAGHRIB, R.id.widget_row_maghrib, R.id.widget_name_maghrib to R.id.widget_time_maghrib),
            Triple(PrayerType.ISHA, R.id.widget_row_isha, R.id.widget_name_isha to R.id.widget_time_isha)
        )

        for ((type, rowId, textIds) in rows) {
            val (nameId, timeId) = textIds
            val entry = entriesByType[type]
            val isHighlighted = type == highlightedType
            val prayerLabel = localizedCtx.getString(prayerNameRes(type))
            val timeLabel = entry?.let {
                formatLtrTime(it.time, zoneId, activeLocale, is24Hour, compact = false)
            }.orEmpty()

            views.setInt(
                rowId,
                "setBackgroundResource",
                if (isHighlighted) R.drawable.bg_widget_row_active else 0
            )
            views.setTextViewText(nameId, styledText(prayerLabel, bold = isHighlighted))
            views.setTextColor(nameId, if (isHighlighted) COLOR_GOLD_BRIGHT else COLOR_MUTED_NAME)
            views.setTextViewText(timeId, styledText(timeLabel, bold = isHighlighted))
            views.setTextColor(timeId, if (isHighlighted) COLOR_WHITE else COLOR_MUTED_TIME)
        }

        views.setOnClickPendingIntent(R.id.widget_root, buildOpenAppPendingIntent(context))
        return views
    }

    private fun buildWideRemoteViews(
        context: Context,
        prefs: UserPreferences,
        schedule: DailyPrayerSchedule,
        now: Instant,
        zoneId: ZoneId
    ): RemoteViews {
        val activeLocale = LocaleContextHelper.resolveActiveLocale(context, prefs.appLanguage)
        val localizedCtx = LocaleContextHelper.localizedContext(context, prefs.appLanguage)
        val isRtl = activeLocale.language.lowercase(Locale.ROOT) in RTL_LANGUAGES
        val is24Hour = DateFormat.is24HourFormat(context)
        val todayDate = now.atZone(zoneId).toLocalDate()

        val layoutRes = if (isRtl) R.layout.widget_wide_rtl else R.layout.widget_wide
        val views = RemoteViews(context.packageName, layoutRes)

        val activeIqamah = if (prefs.showIqamahCountdown) schedule.activeIqamah else null
        if (activeIqamah != null) {
            val prayerName = localizedCtx.getString(prayerNameRes(activeIqamah.prayerType))
            views.setTextViewText(
                R.id.widget_wide_next_name,
                localizedCtx.getString(R.string.widget_iqamah_prayer_format, prayerName)
            )
            views.setTextColor(R.id.widget_wide_next_name, COLOR_GOLD_BRIGHT)
            views.setTextViewText(
                R.id.widget_wide_next_time,
                formatLtrTime(activeIqamah.iqamahTime, zoneId, activeLocale, is24Hour, compact = false)
            )
            views.setTextColor(R.id.widget_wide_next_time, COLOR_EMERALD_BRIGHT)
            views.setTextColor(R.id.widget_wide_countdown, COLOR_GOLD_BRIGHT)
            bindCountdownChronometer(views, R.id.widget_wide_countdown, now, activeIqamah.iqamahTime)
        } else {
            val nextPrayer = schedule.nextPrayer
            if (nextPrayer != null) {
                views.setTextViewText(
                    R.id.widget_wide_next_name,
                    localizedCtx.getString(prayerNameRes(nextPrayer.type))
                )
                views.setTextColor(R.id.widget_wide_next_name, COLOR_WHITE)
                views.setTextViewText(
                    R.id.widget_wide_next_time,
                    formatLtrTime(nextPrayer.time, zoneId, activeLocale, is24Hour, compact = false)
                )
                views.setTextColor(R.id.widget_wide_next_time, COLOR_GOLD_BRIGHT)
                views.setTextColor(R.id.widget_wide_countdown, COLOR_WHITE)
                bindCountdownChronometer(views, R.id.widget_wide_countdown, now, nextPrayer.time)
            }
        }

        // City & offline Hijri/Gregorian dates
        views.setTextViewText(R.id.widget_wide_location, prefs.displayCityName(isRtl))

        val hijriSuffix = localizedCtx.getString(R.string.hijri_era_suffix)
        val hijriText = PrayerTimeCalculator.formatHijriDate(todayDate, activeLocale, hijriSuffix)
        val compactGregorianFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", activeLocale)
            .withDecimalStyle(DecimalStyle.STANDARD)
        val gregorianText = compactGregorianFormatter.format(todayDate)

        views.setTextViewText(R.id.widget_wide_hijri, hijriText)
        views.setTextViewText(R.id.widget_wide_gregorian, gregorianText)

        // Centered circular quick-action button wired to Full Adhan / Takbir 2x toggle
        val isTakbir = prefs.playbackMode == PlaybackMode.TAKBIR_TWICE
        views.setInt(
            R.id.widget_wide_action_circle,
            "setBackgroundResource",
            if (isTakbir) R.drawable.bg_widget_action_takbir else R.drawable.bg_widget_action_full
        )
        views.setImageViewResource(
            R.id.widget_wide_action_icon,
            if (isTakbir) R.drawable.ic_widget_mode_takbir else R.drawable.ic_widget_mode_full
        )
        views.setTextViewText(
            R.id.widget_wide_action_label,
            localizedCtx.getString(
                if (isTakbir) R.string.widget_mode_takbir_short else R.string.widget_mode_full_short
            )
        )
        views.setTextColor(
            R.id.widget_wide_action_label,
            if (isTakbir) COLOR_GOLD_BRIGHT else COLOR_EMERALD_BRIGHT
        )
        views.setContentDescription(
            R.id.widget_wide_action_container,
            localizedCtx.getString(R.string.widget_toggle_mode_cd)
        )

        // Compact horizontal 5-prayer strip
        val entriesByType = schedule.entries.associateBy { it.type }
        val highlightedType = activeIqamah?.prayerType ?: schedule.nextPrayer?.type

        val stripItems = listOf(
            Triple(PrayerType.FAJR, R.id.widget_strip_fajr, R.id.widget_strip_name_fajr to R.id.widget_strip_time_fajr),
            Triple(PrayerType.DHUHR, R.id.widget_strip_dhuhr, R.id.widget_strip_name_dhuhr to R.id.widget_strip_time_dhuhr),
            Triple(PrayerType.ASR, R.id.widget_strip_asr, R.id.widget_strip_name_asr to R.id.widget_strip_time_asr),
            Triple(PrayerType.MAGHRIB, R.id.widget_strip_maghrib, R.id.widget_strip_name_maghrib to R.id.widget_strip_time_maghrib),
            Triple(PrayerType.ISHA, R.id.widget_strip_isha, R.id.widget_strip_name_isha to R.id.widget_strip_time_isha)
        )

        for ((type, cellId, textIds) in stripItems) {
            val (nameId, timeId) = textIds
            val entry = entriesByType[type]
            val isHighlighted = type == highlightedType
            val prayerLabel = localizedCtx.getString(prayerNameRes(type))
            val timeLabel = entry?.let {
                formatLtrTime(it.time, zoneId, activeLocale, is24Hour, compact = true)
            }.orEmpty()

            views.setInt(
                cellId,
                "setBackgroundResource",
                if (isHighlighted) R.drawable.bg_widget_strip_item_active else 0
            )
            views.setTextViewText(nameId, styledText(prayerLabel, bold = isHighlighted))
            views.setTextColor(nameId, if (isHighlighted) COLOR_GOLD_BRIGHT else COLOR_STRIP_MUTED_NAME)
            views.setTextViewText(timeId, styledText(timeLabel, bold = isHighlighted))
            views.setTextColor(timeId, if (isHighlighted) COLOR_WHITE else COLOR_STRIP_MUTED_TIME)
        }

        // Body opens MainActivity; circular button toggles playback mode via broadcast
        views.setOnClickPendingIntent(R.id.widget_root, buildOpenAppPendingIntent(context))
        views.setOnClickPendingIntent(
            R.id.widget_wide_action_container,
            buildTogglePlaybackModePendingIntent(context)
        )
        return views
    }

    private fun bindCountdownChronometer(
        views: RemoteViews,
        chronometerId: Int,
        now: Instant,
        target: Instant
    ) {
        val remainingMillis = (target.toEpochMilli() - now.toEpochMilli()).coerceAtLeast(0L)
        val baseElapsedRealtime = SystemClock.elapsedRealtime() + remainingMillis
        views.setChronometerCountDown(chronometerId, true)
        views.setChronometer(chronometerId, baseElapsedRealtime, null, true)
    }

    private fun styledText(text: String, bold: Boolean): CharSequence {
        if (!bold || text.isEmpty()) return text
        return SpannableString(text).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun prayerNameRes(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> R.string.prayer_fajr
        PrayerType.SUNRISE -> R.string.prayer_sunrise
        PrayerType.DHUHR -> R.string.prayer_dhuhr
        PrayerType.ASR -> R.string.prayer_asr
        PrayerType.MAGHRIB -> R.string.prayer_maghrib
        PrayerType.ISHA -> R.string.prayer_isha
    }

    private fun buildOpenAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildTogglePlaybackModePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AlNilWideWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_PLAYBACK_MODE
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TOGGLE_MODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildRefreshAlarmPendingIntent(
        context: Context,
        flags: Int
    ): PendingIntent? {
        val intent = Intent(context, AlNilWidgetRefreshReceiver::class.java).apply {
            action = ACTION_WIDGET_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_WIDGET_REFRESH_ALARM,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
