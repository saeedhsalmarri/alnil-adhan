package com.alnil.adhan

import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.widget.AlNilWidgetUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class AlNilWidgetUpdaterTest {

    private val dubaiZone = ZoneId.of("Asia/Dubai")

    @Test
    fun schedulesNextWidgetRefreshAtUpcomingPrayerTransitionDuringDay() {
        val prefs = UserPreferences()
        val morning = ZonedDateTime.of(2026, 12, 29, 9, 0, 0, 0, dubaiZone).toInstant()
        val schedule = PrayerTimeCalculator.calculateSchedule(morning, dubaiZone, prefs)

        val refreshAt = AlNilWidgetUpdater.computeNextWidgetRefreshInstant(morning, dubaiZone, schedule)

        assertEquals(schedule.nextPrayer!!.time.plusSeconds(2), refreshAt)
    }

    @Test
    fun schedulesNextWidgetRefreshAtMidnightAfterIsha() {
        val prefs = UserPreferences()
        val lateNight = ZonedDateTime.of(2026, 12, 29, 23, 15, 0, 0, dubaiZone).toInstant()
        val schedule = PrayerTimeCalculator.calculateSchedule(lateNight, dubaiZone, prefs)

        val refreshAt = AlNilWidgetUpdater.computeNextWidgetRefreshInstant(lateNight, dubaiZone, schedule)
        val expectedMidnight = ZonedDateTime.of(2026, 12, 30, 0, 0, 5, 0, dubaiZone).toInstant()

        assertTrue(schedule.isNextPrayerTomorrow)
        assertEquals(expectedMidnight, refreshAt)
    }

    @Test
    fun formatsPrayerTimesStrictlyLtrWithStandardDigitsInRtlLocales() {
        val sampleInstant = ZonedDateTime.of(2026, 12, 29, 17, 42, 0, 0, dubaiZone).toInstant()

        val arabicFull = AlNilWidgetUpdater.formatLtrTime(
            instant = sampleInstant,
            zoneId = dubaiZone,
            locale = Locale("ar"),
            is24Hour = false,
            compact = false
        )
        val arabicCompact = AlNilWidgetUpdater.formatLtrTime(
            instant = sampleInstant,
            zoneId = dubaiZone,
            locale = Locale("ar"),
            is24Hour = false,
            compact = true
        )
        val arabic24h = AlNilWidgetUpdater.formatLtrTime(
            instant = sampleInstant,
            zoneId = dubaiZone,
            locale = Locale("ar"),
            is24Hour = true,
            compact = true
        )

        assertTrue(arabicFull.startsWith("\u2066") && arabicFull.endsWith("\u2069"))
        assertTrue("Expected standard ASCII time digits in '$arabicFull'", arabicFull.contains("5:42"))
        assertEquals("\u20665:42\u2069", arabicCompact)
        assertEquals("\u206617:42\u2069", arabic24h)
        assertFalse("Should not contain Arabic-Indic digits", arabicFull.any { it in '\u0660'..'\u0669' })
    }
}
