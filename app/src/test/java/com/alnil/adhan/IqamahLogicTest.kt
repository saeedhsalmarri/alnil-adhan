package com.alnil.adhan

import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.FridayIqamahMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.widget.AlNilWidgetUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class IqamahLogicTest {

    private val dubaiZone = ZoneId.of("Asia/Dubai")

    @Test
    fun defaultIqamahDelaysMatchExpectedValues() {
        val prefs = UserPreferences()
        assertTrue(prefs.iqamahEnabled)
        assertTrue(prefs.showIqamahCountdown)
        assertEquals(20, prefs.iqamahDelayMinutesFor(PrayerType.FAJR))
        assertEquals(15, prefs.iqamahDelayMinutesFor(PrayerType.DHUHR))
        assertEquals(15, prefs.iqamahDelayMinutesFor(PrayerType.ASR))
        assertEquals(5, prefs.iqamahDelayMinutesFor(PrayerType.MAGHRIB))
        assertEquals(15, prefs.iqamahDelayMinutesFor(PrayerType.ISHA))
    }

    @Test
    fun activatesIqamahWindowBetweenAdhanAndIqamahAndSchedulesWidgetRefreshAtEnd() {
        val prefs = UserPreferences()
        val tuesday = LocalDate.of(2026, 12, 29) // Tuesday
        val entries = PrayerTimeCalculator.calculateForDate(tuesday, prefs).associateBy { it.type }
        val maghribAdhan = entries[PrayerType.MAGHRIB]!!.time

        // 2 minutes after Maghrib Adhan (delay is 5 min -> 3 min left to Iqamah)
        val duringIqamah = maghribAdhan.plusSeconds(120)
        val schedule = PrayerTimeCalculator.calculateSchedule(duringIqamah, dubaiZone, prefs)

        assertNotNull(schedule.activeIqamah)
        assertEquals(PrayerType.MAGHRIB, schedule.activeIqamah!!.prayerType)
        assertEquals(maghribAdhan.plusSeconds(5 * 60L), schedule.activeIqamah!!.iqamahTime)

        // Widget refresh alarm should fire 2s after Iqamah ends to switch back to Next Adhan (Isha)
        val widgetRefresh = AlNilWidgetUpdater.computeNextWidgetRefreshInstant(
            now = duringIqamah,
            zoneId = dubaiZone,
            schedule = schedule,
            showIqamahCountdown = true
        )
        assertEquals(maghribAdhan.plusSeconds(5 * 60L + 2L), widgetRefresh)

        // When showIqamahCountdown is off, widget refresh ignores Iqamah and targets Next Adhan
        val widgetRefreshNoCountdown = AlNilWidgetUpdater.computeNextWidgetRefreshInstant(
            now = duringIqamah,
            zoneId = dubaiZone,
            schedule = schedule,
            showIqamahCountdown = false
        )
        assertEquals(schedule.nextPrayer!!.time.plusSeconds(2), widgetRefreshNoCountdown)

        // Immediately after Iqamah expires, activeIqamah becomes null
        val afterIqamah = maghribAdhan.plusSeconds(5 * 60L + 1L)
        val postSchedule = PrayerTimeCalculator.calculateSchedule(afterIqamah, dubaiZone, prefs)
        assertNull(postSchedule.activeIqamah)
    }

    @Test
    fun respectsFridaySkipAndFridayCustomDelayForDhuhr() {
        val friday = LocalDate.of(2027, 1, 1)
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)

        val skipPrefs = UserPreferences(iqamahFridayMode = FridayIqamahMode.SKIP)
        assertNull(skipPrefs.effectiveIqamahDelayFor(PrayerType.DHUHR, friday))
        assertEquals(15, skipPrefs.effectiveIqamahDelayFor(PrayerType.ASR, friday))

        val dhuhrAdhan = PrayerTimeCalculator.calculateForDate(friday, skipPrefs)
            .first { it.type == PrayerType.DHUHR }.time
        val duringFridayDhuhr = dhuhrAdhan.plusSeconds(300)
        val skipSchedule = PrayerTimeCalculator.calculateSchedule(duringFridayDhuhr, dubaiZone, skipPrefs)
        assertNull(skipSchedule.activeIqamah)

        val customPrefs = UserPreferences(
            iqamahFridayMode = FridayIqamahMode.CUSTOM_DELAY,
            iqamahFridayDelay = 35
        )
        assertEquals(35, customPrefs.effectiveIqamahDelayFor(PrayerType.DHUHR, friday))
        val customSchedule = PrayerTimeCalculator.calculateSchedule(duringFridayDhuhr, dubaiZone, customPrefs)
        assertNotNull(customSchedule.activeIqamah)
        assertEquals(35, customSchedule.activeIqamah!!.delayMinutes)
        assertEquals(dhuhrAdhan.plusSeconds(35 * 60L), customSchedule.activeIqamah!!.iqamahTime)
    }

    @Test
    fun disablesAllIqamahsWhenMasterToggleIsOff() {
        val prefs = UserPreferences(iqamahEnabled = false)
        val tuesday = LocalDate.of(2026, 12, 29)
        val entries = PrayerTimeCalculator.calculateForDate(tuesday, prefs).associateBy { it.type }
        val fajrAdhan = entries[PrayerType.FAJR]!!.time

        val schedule = PrayerTimeCalculator.calculateSchedule(fajrAdhan.plusSeconds(60), dubaiZone, prefs)
        assertNull(schedule.activeIqamah)
        assertTrue(PrayerTimeCalculator.upcomingEnabledIqamahs(fajrAdhan, dubaiZone, prefs).isEmpty())
    }

    @Test
    fun defaultsToVocalIqamahAndMigratesLegacyChimeKeys() {
        assertEquals(
            com.alnil.adhan.model.IqamahSoundMode.VOCAL_IQAMAH,
            UserPreferences().iqamahSoundMode
        )
        assertEquals(
            com.alnil.adhan.model.IqamahSoundMode.VOCAL_IQAMAH,
            com.alnil.adhan.model.IqamahSoundMode.fromKey("soft_chime")
        )
        assertEquals(
            com.alnil.adhan.model.IqamahSoundMode.VOCAL_IQAMAH,
            com.alnil.adhan.model.IqamahSoundMode.fromKey("chime")
        )
        assertEquals(
            com.alnil.adhan.model.IqamahSoundMode.VOCAL_IQAMAH,
            com.alnil.adhan.model.IqamahSoundMode.fromKey(null)
        )
        assertEquals(
            com.alnil.adhan.model.IqamahSoundMode.TAKBIR_CLIP,
            com.alnil.adhan.model.IqamahSoundMode.fromKey("takbir_clip")
        )
    }
}
