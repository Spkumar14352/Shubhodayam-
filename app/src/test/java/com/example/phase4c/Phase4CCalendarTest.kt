package com.example.phase4c

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.phase4c.CalendarPanchangCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4CCalendarTest {

    private lateinit var context: Context
    private val hyderabad = CityData.defaultCity
    private val sanFrancisco = City(
        id = "sfo",
        nameEn = "San Francisco",
        nameTe = "శాన్ ఫ్రాన్సిస్కో",
        stateEn = "California",
        stateTe = "కాలిఫోర్నియా",
        latitude = 37.7749,
        longitude = -122.4194
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun newlyAddedFestivalRulesComputeOncePerYearAcross2025To2028() {
        val years = listOf(2025, 2026, 2027, 2028)
        for (year in years) {
            val items = FestivalCalendar.forYear(context, year, hyderabad.latitude, hyderabad.longitude)

            val guru = items.filter { it.baseId == "guru_purnima" }
            assertEquals("Expected 1 Guru Purnima in $year", 1, guru.size)
            assertEquals(year, guru.first().date.year)

            val ratha = items.filter { it.baseId == "ratha_saptami" }
            assertEquals("Expected 1 Ratha Saptami in $year", 1, ratha.size)
            assertEquals(year, ratha.first().date.year)

            val nav = items.filter { it.baseId == "navaratri" }
            assertEquals("Expected 1 Navaratri start in $year", 1, nav.size)
            val navStart = nav.first().date
            assertEquals(year, navStart.year)

            val durgashtami = items.filter { it.baseId == "durgashtami" }
            val mahanavami = items.filter { it.baseId == "mahanavami" }
            val dasara = items.filter { it.baseId == "dasara" }
            assertEquals("Expected 1 Durgashtami in $year", 1, durgashtami.size)
            assertEquals("Expected 1 Mahanavami in $year", 1, mahanavami.size)
            assertEquals("Expected 1 Vijaya Dasami in $year", 1, dasara.size)
            assertTrue("Durgashtami must occur after Navaratri start in $year", !durgashtami.first().date.isBefore(navStart.plusDays(6)))
            assertTrue("Mahanavami must occur on or after Durgashtami in $year", !mahanavami.first().date.isBefore(durgashtami.first().date))
            assertTrue("Vijaya Dasami must occur on or after Mahanavami in $year", !dasara.first().date.isBefore(mahanavami.first().date))
            assertTrue("Durgashtami must be within 9 days of Navaratri start in $year", !durgashtami.first().date.isAfter(navStart.plusDays(9)))
        }
    }

    @Test
    fun monthAndYearBoundaryCalculationsRemainValid() {
        val cache = CalendarPanchangCache(maxEntries = 10)
        val dates = listOf(
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2028, 2, 29),
            LocalDate.of(2028, 3, 1)
        )
        for (date in dates) {
            val p = cache.getOrCompute(date, hyderabad, ZoneId.of("Asia/Kolkata"))
            assertEquals(date, p.date)
            assertTrue("tithiEn blank on $date", p.tithiEn.isNotBlank())
            assertTrue("nakshatramEn blank on $date", p.nakshatramEn.isNotBlank())
            assertTrue("sunrise blank on $date", p.sunrise.isNotBlank())
            assertTrue("sunset blank on $date", p.sunset.isNotBlank())
            assertTrue("maasamEn blank on $date", p.maasamEn.isNotBlank())
        }
    }

    @Test
    fun cacheIsolatesByCityDateZoneAndVersionAndRespectsLruBound() {
        val cache = CalendarPanchangCache(maxEntries = 3)
        val d1 = LocalDate.of(2026, 7, 15)
        val d2 = LocalDate.of(2026, 7, 16)
        val d3 = LocalDate.of(2026, 7, 17)
        val ist = ZoneId.of("Asia/Kolkata")
        val pst = ZoneId.of("America/Los_Angeles")

        val keyHyd = cache.keyFor(d1, hyderabad, ist, "v1")
        val keySfo = cache.keyFor(d1, sanFrancisco, pst, "v1")
        val keyVer = cache.keyFor(d1, hyderabad, ist, "v2")
        val keyDate = cache.keyFor(d2, hyderabad, ist, "v1")

        assertNotEquals(keyHyd, keySfo)
        assertNotEquals(keyHyd, keyVer)
        assertNotEquals(keyHyd, keyDate)

        // Populate 3 entries
        cache.getOrCompute(d1, hyderabad, ist)
        cache.getOrCompute(d2, hyderabad, ist)
        cache.getOrCompute(d1, sanFrancisco, pst)
        assertEquals(3, cache.size())

        // Touch d1/hyd so d2/hyd becomes eldest
        assertNotNull(cache.get(d1, hyderabad, ist))

        // Insert 4th entry -> evicts eldest (d2/hyd)
        cache.getOrCompute(d3, hyderabad, ist)
        assertEquals(3, cache.size())
        assertNull(cache.get(d2, hyderabad, ist))
        assertNotNull(cache.get(d1, hyderabad, ist))
        assertNotNull(cache.get(d1, sanFrancisco, pst))
        assertNotNull(cache.get(d3, hyderabad, ist))

        // invalidateCity removes only matching city
        cache.invalidateCity(hyderabad.id)
        assertEquals(1, cache.size())
        assertNotNull(cache.get(d1, sanFrancisco, pst))

        // invalidateAll clears remainder
        cache.invalidateAll()
        assertEquals(0, cache.size())
    }

    @Test
    fun cityCoordinatesYieldValidDistinctFestivalSetsAcrossLocations() {
        val hyd2026 = FestivalCalendar.forYear(context, 2026, hyderabad.latitude, hyderabad.longitude)
        val sfo2026 = FestivalCalendar.forYear(context, 2026, sanFrancisco.latitude, sanFrancisco.longitude)
        assertTrue(hyd2026.isNotEmpty())
        assertTrue(sfo2026.isNotEmpty())
        assertTrue(sfo2026.any { it.baseId == "guru_purnima" })
        assertTrue(sfo2026.any { it.baseId == "navaratri" })
        assertTrue(sfo2026.any { it.baseId == "ratha_saptami" })
    }
}
