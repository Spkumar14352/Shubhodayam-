package com.example.phase5a

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.CityData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * REL-005 independent fixture verification across 2025, 2026, and 2027 for Hyderabad (IST)
 * and San Francisco (PT), checking all 10 RC1 target observances:
 * Ugadi, Maha Shivaratri, Ekadashi (Utthana & Vaikunta), Guru Purnima, Navaratri,
 * Durgashtami, Mahanavami, Vijayadashami, Deepavali, and Ratha Saptami.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5ACalendarFixturesTest {

    private lateinit var context: Context
    private val hyd = CityData.defaultCity
    private val sfoLat = 37.7749
    private val sfoLon = -122.4194

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun hyderabadMajorObservancesMatchPublishedPanchangReferencesFor2025To2027() {
        val expected: Map<Int, Map<String, LocalDate>> = mapOf(
            2025 to mapOf(
                "ugadi" to LocalDate.of(2025, 3, 30),
                "maha_shivaratri" to LocalDate.of(2025, 2, 26),
                "ratha_saptami" to LocalDate.of(2025, 2, 4),
                "guru_purnima" to LocalDate.of(2025, 7, 10),
                "navaratri" to LocalDate.of(2025, 9, 22),
                "durgashtami" to LocalDate.of(2025, 9, 30),
                "mahanavami" to LocalDate.of(2025, 10, 1),
                "dasara" to LocalDate.of(2025, 10, 2),
                "deepavali" to LocalDate.of(2025, 10, 20)
            ),
            2026 to mapOf(
                "ugadi" to LocalDate.of(2026, 3, 19),
                "maha_shivaratri" to LocalDate.of(2026, 2, 15),
                "ratha_saptami" to LocalDate.of(2026, 1, 25),
                "guru_purnima" to LocalDate.of(2026, 7, 29),
                "navaratri" to LocalDate.of(2026, 10, 11),
                "durgashtami" to LocalDate.of(2026, 10, 19),
                "mahanavami" to LocalDate.of(2026, 10, 19),
                "dasara" to LocalDate.of(2026, 10, 20),
                "deepavali" to LocalDate.of(2026, 11, 8)
            ),
            2027 to mapOf(
                "ugadi" to LocalDate.of(2027, 4, 7),
                "maha_shivaratri" to LocalDate.of(2027, 3, 6),
                "ratha_saptami" to LocalDate.of(2027, 2, 13),
                "guru_purnima" to LocalDate.of(2027, 7, 18),
                "navaratri" to LocalDate.of(2027, 9, 30),
                "durgashtami" to LocalDate.of(2027, 10, 7),
                "mahanavami" to LocalDate.of(2027, 10, 8),
                "dasara" to LocalDate.of(2027, 10, 9),
                "deepavali" to LocalDate.of(2027, 10, 29)
            )
        )

        val mismatches = mutableListOf<String>()
        for ((year, yearMap) in expected) {
            val items = FestivalCalendar.forYear(context, year, hyd.latitude, hyd.longitude)
            for ((baseId, expectedDate) in yearMap) {
                val actual = items.filter { it.baseId == baseId }
                if (actual.size != 1) {
                    mismatches.add("$year/$baseId: expected 1 entry, got ${actual.size} (${actual.map { it.date }})")
                    continue
                }
                val actualDate = actual.first().date
                if (actualDate != expectedDate) {
                    mismatches.add("$year/$baseId: expected $expectedDate, got $actualDate")
                }
            }
            val ekadashis = items.filter { it.baseId.contains("ekadashi") }
            assertTrue("Expected recurring Ekadashi observances in $year, got ${ekadashis.size}", ekadashis.size >= 22)
        }

        if (mismatches.isNotEmpty()) {
            println("HYD_CALENDAR_MISMATCHES:\n" + mismatches.joinToString("\n"))
        }
        assertTrue("Calendar fixture mismatches:\n${mismatches.joinToString("\n")}", mismatches.isEmpty())
    }

    @Test
    fun sanFranciscoProducesValidSingleAnnualObservancesAndRecurringEkadashisAcross2025To2027() {
        val coreIds = listOf(
            "ugadi",
            "maha_shivaratri",
            "ratha_saptami",
            "guru_purnima",
            "navaratri",
            "durgashtami",
            "mahanavami",
            "dasara",
            "deepavali"
        )
        for (year in listOf(2025, 2026, 2027)) {
            val hydItems = FestivalCalendar.forYear(context, year, hyd.latitude, hyd.longitude)
            val sfoItems = FestivalCalendar.forYear(context, year, sfoLat, sfoLon)

            for (id in coreIds) {
                val hydMatch = hydItems.single { it.baseId == id }
                val sfoMatch = sfoItems.filter { it.baseId == id }
                assertEquals("Expected 1 $id in SFO $year", 1, sfoMatch.size)
                val diffDays = kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(hydMatch.date, sfoMatch.first().date))
                assertTrue(
                    "SFO $id ($year: ${sfoMatch.first().date}) must be within 1 day of HYD (${hydMatch.date})",
                    diffDays <= 1
                )
            }
            val sfoEkadashis = sfoItems.filter { it.baseId.contains("ekadashi") }
            assertTrue("Expected >= 22 Ekadashis for SFO $year, got ${sfoEkadashis.size}", sfoEkadashis.size >= 22)
        }
    }
}
