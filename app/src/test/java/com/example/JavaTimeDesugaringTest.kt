package com.example

import com.example.data.LunarCalendar
import com.example.data.model.CityData
import com.example.data.model.PanchangProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Verifies that java.time APIs and core Panchangam / LunarCalendar calculations work
 * cleanly on Android API 24 and API 25 (minSdk = 24) with core library desugaring enabled.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class JavaTimeDesugaringTest {

    @Test
    fun javaTimeAndPanchangCalculationsWorkOnApi24And25() {
        val zone = ZoneId.of("Asia/Kolkata")
        val date = LocalDate.of(2026, 11, 8)
        val sunriseApprox = LocalTime.of(6, 15)
        val zdt = ZonedDateTime.of(date, sunriseApprox, zone)

        assertEquals("2026-11-08", date.format(DateTimeFormatter.ISO_LOCAL_DATE))
        assertEquals(6L, Duration.between(LocalTime.of(0, 15), sunriseApprox).toHours())
        assertEquals(14L, ChronoUnit.DAYS.between(date, date.plusDays(14)))
        assertEquals(zone, zdt.zone)
        assertFalse(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH).format(date).isBlank())

        val hyderabad = CityData.defaultCity
        val panchang = PanchangProvider.getPanchangForDate(date, hyderabad)
        assertTrue(panchang.sunrise.isNotBlank())
        assertTrue(panchang.sunset.isNotBlank())
        assertTrue(panchang.tithiTe.isNotBlank())

        val lunarDay = LunarCalendar.getLunarMonth(date, hyderabad.latitude, hyderabad.longitude)
        assertNotNull(lunarDay.month)
    }
}
