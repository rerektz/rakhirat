package com.rakhirat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PrayerTest {
    @Test fun normalizePadsHourAndStripsSuffix() {
        assertEquals("05:12", Prayer.normalize("5:12"))
        assertEquals("05:12", Prayer.normalize("05:12 (+07)"))
        assertEquals("18:07", Prayer.normalize(" 18:07 "))
    }
    @Test fun invalidTimeIsMinusOneNotCrash() {
        assertEquals(-1L, Prayer.at("abc"))
        assertEquals(-1L, Prayer.at(""))
        assertEquals(-1L, Prayer.at("12"))
        assertEquals(-1L, Prayer.at("24:00"))
        assertEquals(-1L, Prayer.at("12:60"))
        assertEquals(-1L, Prayer.at("25:99"))
        assertEquals("25:99", Prayer.normalize("25:99"))
        assertTrue(Prayer.at("23:59") > Prayer.at("00:01"))
    }
    @Test fun sunriseHasNoAzanAlarm() {
        assertTrue("Sunrise" !in Prayer.alarmNames)
        assertEquals(5, Prayer.alarmNames.size)
    }
    @Test fun qiblaFromJakartaAboutNorthwest() {
        val b = Prayer.qiblaBearing(-6.2088, 106.8456)
        assertTrue("bearing=$b", b in 293.0..297.0)
    }
    @Test fun apiDateParsesAladhanFormat() {
        assertEquals("2024-12-24", Prayer.apiDate("24 Dec 2024"))
        assertEquals("2026-12-25", Prayer.apiDate("25-12-2026")) // format live Aladhan: dd-MM-yyyy
        assertEquals(null, Prayer.apiDate("kemarin"))
    }
    @Test fun nextAtRollsToTomorrowWhenPast() {
        val now = Prayer.at("12:00")
        assertEquals(Prayer.at("13:00"), Prayer.nextAt("13:00", now))
        assertEquals(Prayer.at("11:00", 1), Prayer.nextAt("11:00", now))
        assertEquals(-1L, Prayer.nextAt("25:00", now))
    }
    @Test fun nextPrayerWrapsToTomorrowAfterIsha() {
        val times = mapOf("Fajr" to "05:00", "Sunrise" to "06:00", "Dhuhr" to "12:00", "Asr" to "15:00", "Maghrib" to "18:00", "Isha" to "19:00")
        val evening = Prayer.nextPrayer(times, Prayer.at("20:00"))!!
        assertEquals("Fajr", evening.first); assertTrue(evening.third)
        val morning = Prayer.nextPrayer(times, Prayer.at("11:00"))!!
        assertEquals("Dhuhr", morning.first); assertTrue(!morning.third)
        assertEquals(null, Prayer.nextPrayer(emptyMap(), Prayer.at("11:00")))
    }
    @Test fun angleDeltaAndUnwrapCrossNorthAnd180() {
        assertEquals(10.0, Prayer.angleDelta(10.0, 0.0), 0.001)
        assertEquals(-10.0, Prayer.angleDelta(350.0, 0.0), 0.001)
        assertEquals(180.0, abs(Prayer.angleDelta(180.0, 0.0)), 0.001)
        assertEquals(190.0, Prayer.unwrap(-170.0, 170.0), 0.001) // dekat 170, bukan loncat -170
        assertEquals(-190.0, Prayer.unwrap(170.0, -170.0), 0.001)
    }
    @Test fun labelsIndonesian() {
        assertEquals("Subuh", Prayer.label("Fajr"))
        assertEquals("Isya", Prayer.label("Isha"))
    }
}
