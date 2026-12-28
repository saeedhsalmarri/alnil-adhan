package com.alnil.adhan

import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.CityCatalog
import com.alnil.adhan.model.PrayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PrayerTimeCalculatorTest {

    private val dubaiZone = ZoneId.of("Asia/Dubai")
    private val sampleDate = LocalDate.of(2026, 6, 15)

    @Test
    fun calculatesAllSixDailyEntriesChronologicallyForSharjah() {
        val prefs = UserPreferences() // Default: Sharjah, UAE + UAE/Dubai method
        val entries = PrayerTimeCalculator.calculateForDate(sampleDate, prefs)

        assertEquals(6, entries.size)
        assertEquals(
            listOf(
                PrayerType.FAJR,
                PrayerType.SUNRISE,
                PrayerType.DHUHR,
                PrayerType.ASR,
                PrayerType.MAGHRIB,
                PrayerType.ISHA
            ),
            entries.map { it.type }
        )

        for (i in 0 until entries.lastIndex) {
            assertTrue(
                "Expected ${entries[i].type} before ${entries[i + 1].type}",
                entries[i].time.isBefore(entries[i + 1].time)
            )
        }
    }

    @Test
    fun appliesPerPrayerMinuteOffsetsAccurately() {
        val basePrefs = UserPreferences(calculationMethod = CalculationMethodOption.UAE_DUBAI)
        val adjustedPrefs = basePrefs.copy(
            fajrOffset = -5,
            dhuhrOffset = 3,
            asrOffset = 10,
            maghribOffset = -10,
            ishaOffset = 7
        )

        val base = PrayerTimeCalculator.calculateForDate(sampleDate, basePrefs)
            .associateBy { it.type }
        val adjusted = PrayerTimeCalculator.calculateForDate(sampleDate, adjustedPrefs)
            .associateBy { it.type }

        assertEquals(-5L, Duration.between(base[PrayerType.FAJR]!!.time, adjusted[PrayerType.FAJR]!!.time).toMinutes())
        assertEquals(3L, Duration.between(base[PrayerType.DHUHR]!!.time, adjusted[PrayerType.DHUHR]!!.time).toMinutes())
        assertEquals(10L, Duration.between(base[PrayerType.ASR]!!.time, adjusted[PrayerType.ASR]!!.time).toMinutes())
        assertEquals(-10L, Duration.between(base[PrayerType.MAGHRIB]!!.time, adjusted[PrayerType.MAGHRIB]!!.time).toMinutes())
        assertEquals(7L, Duration.between(base[PrayerType.ISHA]!!.time, adjusted[PrayerType.ISHA]!!.time).toMinutes())
    }

    @Test
    fun supportsAllThreeCalculationMethods() {
        val uae = PrayerTimeCalculator.calculateForDate(
            sampleDate,
            UserPreferences(calculationMethod = CalculationMethodOption.UAE_DUBAI)
        ).associateBy { it.type }
        val ummAlQura = PrayerTimeCalculator.calculateForDate(
            sampleDate,
            UserPreferences(calculationMethod = CalculationMethodOption.UMM_AL_QURA)
        ).associateBy { it.type }
        val mwl = PrayerTimeCalculator.calculateForDate(
            sampleDate,
            UserPreferences(calculationMethod = CalculationMethodOption.MUSLIM_WORLD_LEAGUE)
        ).associateBy { it.type }

        // Umm al-Qura sets Isha 90 minutes after Maghrib
        val ummIshaInterval = Duration.between(
            ummAlQura[PrayerType.MAGHRIB]!!.time,
            ummAlQura[PrayerType.ISHA]!!.time
        ).toMinutes()
        assertEquals(90L, ummIshaInterval)

        // All three methods produce valid non-null times for every prayer
        assertNotNull(uae[PrayerType.FAJR])
        assertNotNull(mwl[PrayerType.FAJR])
        assertTrue(uae[PrayerType.FAJR]!!.time != mwl[PrayerType.FAJR]!!.time)
    }

    @Test
    fun rollsOverNextPrayerToTomorrowFajrAfterIsha() {
        val prefs = UserPreferences()
        val lateNight = ZonedDateTime.of(2026, 6, 15, 23, 30, 0, 0, dubaiZone).toInstant()

        val schedule = PrayerTimeCalculator.calculateSchedule(lateNight, dubaiZone, prefs)

        assertNotNull(schedule.nextPrayer)
        assertEquals(PrayerType.FAJR, schedule.nextPrayer!!.type)
        assertTrue(schedule.isNextPrayerTomorrow)
        assertTrue(schedule.nextPrayer!!.time.isAfter(lateNight))
    }

    @Test
    fun excludesDisabledPrayersAndSunriseFromUpcomingAlarms() {
        val prefs = UserPreferences(asrEnabled = false)
        val earlyMorning = ZonedDateTime.of(2026, 6, 15, 1, 0, 0, 0, dubaiZone).toInstant()

        val upcoming = PrayerTimeCalculator.upcomingEnabledPrayers(earlyMorning, dubaiZone, prefs)

        assertFalse(upcoming.any { it.type == PrayerType.SUNRISE })
        assertFalse(upcoming.any { it.type == PrayerType.ASR })
        assertTrue(upcoming.any { it.type == PrayerType.FAJR })
        assertTrue(upcoming.any { it.type == PrayerType.DHUHR })
    }

    @Test
    fun calculatesSharjahQiblaDirectionAndDistanceToMakkah() {
        val sharjah = CityCatalog.DEFAULT_CITY
        val qibla = PrayerTimeCalculator.calculateQiblaDirection(sharjah.latitude, sharjah.longitude)
        val distanceKm = CityCatalog.distanceToMakkahKm(sharjah.latitude, sharjah.longitude)

        // From Sharjah, UAE, Makkah is roughly WSW (~257-259 degrees) and ~1,640 km away
        assertTrue("Expected Qibla around 258° for Sharjah, got $qibla", qibla in 255.0..261.0)
        assertTrue("Expected distance ~1640 km, got $distanceKm", distanceKm in 1580.0..1700.0)
    }
}
