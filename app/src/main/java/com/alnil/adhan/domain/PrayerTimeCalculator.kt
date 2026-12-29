package com.alnil.adhan.domain

import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.model.ActiveIqamahWindow
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityCatalog
import com.alnil.adhan.model.DailyPrayerSchedule
import com.alnil.adhan.model.PrayerTimeEntry
import com.alnil.adhan.model.PrayerType
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Pure offline astronomical prayer time & Qibla calculation engine powered by
 * Batoul Apps Adhan (com.batoulapps.adhan:adhan).
 */
object PrayerTimeCalculator {

    fun calculateForDate(
        date: LocalDate,
        preferences: UserPreferences
    ): List<PrayerTimeEntry> {
        val coordinates = Coordinates(preferences.latitude, preferences.longitude)
        val dateComponents = DateComponents(date.year, date.monthValue, date.dayOfMonth)
        val params = buildParameters(preferences)
        val prayerTimes = PrayerTimes(coordinates, dateComponents, params)

        return listOf(
            PrayerTimeEntry(
                type = PrayerType.FAJR,
                time = prayerTimes.fajr.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = preferences.fajrOffset,
                isEnabled = preferences.fajrEnabled
            ),
            PrayerTimeEntry(
                type = PrayerType.SUNRISE,
                time = prayerTimes.sunrise.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = 0,
                isEnabled = false
            ),
            PrayerTimeEntry(
                type = PrayerType.DHUHR,
                time = prayerTimes.dhuhr.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = preferences.dhuhrOffset,
                isEnabled = preferences.dhuhrEnabled
            ),
            PrayerTimeEntry(
                type = PrayerType.ASR,
                time = prayerTimes.asr.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = preferences.asrOffset,
                isEnabled = preferences.asrEnabled
            ),
            PrayerTimeEntry(
                type = PrayerType.MAGHRIB,
                time = prayerTimes.maghrib.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = preferences.maghribOffset,
                isEnabled = preferences.maghribEnabled
            ),
            PrayerTimeEntry(
                type = PrayerType.ISHA,
                time = prayerTimes.isha.toInstant().truncatedTo(ChronoUnit.SECONDS),
                offsetMinutes = preferences.ishaOffset,
                isEnabled = preferences.ishaEnabled
            )
        )
    }

    fun calculateSchedule(
        now: Instant,
        zoneId: ZoneId,
        preferences: UserPreferences
    ): DailyPrayerSchedule {
        val today = now.atZone(zoneId).toLocalDate()
        val todayEntries = calculateForDate(today, preferences)
        val todayAlarmEntries = todayEntries.filter { it.type.isAlarmEligible }

        val upcomingToday = todayAlarmEntries.firstOrNull { it.time.isAfter(now) }
        val nextPrayer: PrayerTimeEntry?
        val previousPrayerTime: Instant?
        val isTomorrow: Boolean
        val yesterdayEntries by lazy { calculateForDate(today.minusDays(1), preferences) }

        if (upcomingToday != null) {
            nextPrayer = upcomingToday
            isTomorrow = false
            val idx = todayAlarmEntries.indexOf(upcomingToday)
            previousPrayerTime = if (idx > 0) {
                todayAlarmEntries[idx - 1].time
            } else {
                yesterdayEntries.firstOrNull { it.type == PrayerType.ISHA }?.time
            }
        } else {
            val tomorrowEntries = calculateForDate(today.plusDays(1), preferences)
            nextPrayer = tomorrowEntries.firstOrNull { it.type == PrayerType.FAJR }
            previousPrayerTime = todayAlarmEntries.lastOrNull()?.time
            isTomorrow = true
        }

        val activeIqamah = resolveActiveIqamahWindow(
            now = now,
            today = today,
            todayAlarmEntries = todayAlarmEntries,
            yesterdayIsha = yesterdayEntries.firstOrNull { it.type == PrayerType.ISHA },
            preferences = preferences
        )

        val qiblaDegrees = calculateQiblaDirection(preferences.latitude, preferences.longitude)
        val distanceKm = CityCatalog.distanceToMakkahKm(preferences.latitude, preferences.longitude)

        return DailyPrayerSchedule(
            entries = todayEntries,
            nextPrayer = nextPrayer,
            previousPrayerTime = previousPrayerTime,
            isNextPrayerTomorrow = isTomorrow,
            qiblaDegrees = qiblaDegrees,
            distanceToMakkahKm = distanceKm,
            activeIqamah = activeIqamah
        )
    }

    /**
     * Resolves an active Iqamah window if [now] falls within [adhanTime, adhanTime + delay)
     * for any enabled prayer (including yesterday's Isha if it spans across midnight).
     */
    private fun resolveActiveIqamahWindow(
        now: Instant,
        today: LocalDate,
        todayAlarmEntries: List<PrayerTimeEntry>,
        yesterdayIsha: PrayerTimeEntry?,
        preferences: UserPreferences
    ): ActiveIqamahWindow? {
        if (!preferences.iqamahEnabled) return null

        val candidates = buildList {
            if (yesterdayIsha != null) {
                add(yesterdayIsha to today.minusDays(1))
            }
            for (entry in todayAlarmEntries) {
                add(entry to today)
            }
        }

        for ((entry, prayerDate) in candidates) {
            val delayMinutes = preferences.effectiveIqamahDelayFor(entry.type, prayerDate)
                ?: continue
            if (delayMinutes <= 0) continue
            val iqamahTime = entry.time.plusSeconds(delayMinutes * 60L)
            if (!now.isBefore(entry.time) && now.isBefore(iqamahTime)) {
                return ActiveIqamahWindow(
                    prayerType = entry.type,
                    adhanTime = entry.time,
                    iqamahTime = iqamahTime,
                    delayMinutes = delayMinutes
                )
            }
        }
        return null
    }

    /**
     * Returns all upcoming enabled prayer alarms from [now] across today and tomorrow,
     * sorted chronologically so AlarmManager can schedule every daily prayer cleanly.
     */
    fun upcomingEnabledPrayers(
        now: Instant,
        zoneId: ZoneId,
        preferences: UserPreferences
    ): List<PrayerTimeEntry> {
        val today = now.atZone(zoneId).toLocalDate()
        val combined = calculateForDate(today, preferences) +
            calculateForDate(today.plusDays(1), preferences)

        return combined
            .filter { it.type.isAlarmEligible && it.isEnabled && it.time.isAfter(now) }
            .sortedBy { it.time }
    }

    /**
     * Returns all upcoming enabled Iqamah alerts from [now] across yesterday's Isha (for midnight
     * wrap), today, and tomorrow, respecting per-prayer toggles and Friday Dhuhr rules.
     */
    fun upcomingEnabledIqamahs(
        now: Instant,
        zoneId: ZoneId,
        preferences: UserPreferences
    ): List<ActiveIqamahWindow> {
        if (!preferences.iqamahEnabled) return emptyList()
        val today = now.atZone(zoneId).toLocalDate()
        val days = listOf(today.minusDays(1), today, today.plusDays(1))

        val windows = mutableListOf<ActiveIqamahWindow>()
        for (date in days) {
            for (entry in calculateForDate(date, preferences)) {
                if (!entry.type.isAlarmEligible) continue
                val delayMinutes = preferences.effectiveIqamahDelayFor(entry.type, date)
                    ?: continue
                val iqamahTime = entry.time.plusSeconds(delayMinutes * 60L)
                if (iqamahTime.isAfter(now)) {
                    windows.add(
                        ActiveIqamahWindow(
                            prayerType = entry.type,
                            adhanTime = entry.time,
                            iqamahTime = iqamahTime,
                            delayMinutes = delayMinutes
                        )
                    )
                }
            }
        }
        return windows.sortedBy { it.iqamahTime }
    }

    fun calculateQiblaDirection(latitude: Double, longitude: Double): Double {
        return Qibla(Coordinates(latitude, longitude)).direction
    }

    fun formatHijriDate(date: LocalDate, locale: Locale, eraSuffix: String): String {
        return runCatching {
            val hijrahDate = HijrahDate.from(date)
            val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
            val formatted = formatter.format(hijrahDate)
            if (eraSuffix.isNotBlank()) "$formatted $eraSuffix" else formatted
        }.getOrDefault("")
    }

    fun formatGregorianDate(date: LocalDate, locale: Locale): String {
        val formatter = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", locale)
        return formatter.format(date)
    }

    private fun buildParameters(preferences: UserPreferences) =
        preferences.calculationMethod.toAdhanMethod().parameters.apply {
            madhab = Madhab.SHAFI
            adjustments.fajr = preferences.offsetFor(PrayerType.FAJR)
            adjustments.dhuhr = preferences.offsetFor(PrayerType.DHUHR)
            adjustments.asr = preferences.offsetFor(PrayerType.ASR)
            adjustments.maghrib = preferences.offsetFor(PrayerType.MAGHRIB)
            adjustments.isha = preferences.offsetFor(PrayerType.ISHA)
        }
}
