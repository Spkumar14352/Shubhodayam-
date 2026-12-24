package com.example.astrology

import com.example.astrology.prototype.AstronomyEngineProbe
import com.example.astrology.prototype.AstronomyEngineProbe.ClassicalBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.abs

/**
 * PHASE 5B.1 PROTOTYPE SANITY TESTS.
 *
 * Verifies offline execution and coarse astronomical sanity of the bundled
 * `io.github.cosinekitty:astronomy:2.1.19` (MIT) library.
 * These are NOT full Vedic ephemeris validation tests; high-precision cross-checks
 * against JPL Horizons / Skyfield (DE421/DE440) and the Indian Astronomical Ephemeris
 * are scheduled in Phase 5B.2 (`docs/phase5b1/ACCURACY_VALIDATION_STRATEGY.md`).
 */
class Phase5B1AstronomyProbeTest {

    @Test
    fun j2000Epoch_returnsFiniteClassicalLongitudesAndExpectedDeltaT() {
        val j2000Utc = Instant.parse("2000-01-01T12:00:00Z")
        val snap = AstronomyEngineProbe.computeTropicalSnapshot(j2000Utc)

        assertEquals(2451545.0, snap.julianDayUt, 1e-9)
        // Accepted Delta-T at J2000.0 is ~63.83 seconds (Astronomical Almanac).
        assertTrue(
            "Expected Delta-T near 63.8 s at J2000, got ${snap.deltaTSeconds}",
            abs(snap.deltaTSeconds - 63.83) < 1.0,
        )
        assertTrue("GAST must be in [0, 24), got ${snap.gastHours}", snap.gastHours in 0.0..24.0)

        assertEquals(7, snap.positions.size)
        for ((body, pos) in snap.positions) {
            assertTrue("$body lon finite", pos.longitudeDeg.isFinite())
            assertTrue("$body lon in [0, 360)", pos.longitudeDeg >= 0.0 && pos.longitudeDeg < 360.0)
            assertTrue("$body lat in [-90, 90]", pos.latitudeDeg in -90.0..90.0)
            assertTrue("$body dist > 0", pos.distanceAu > 0.0)
        }

        // Known J2000.0 apparent tropical longitude of Sun is ~280.4° (Capricorn ~10.4°).
        val sunLon = snap.positions.getValue(ClassicalBody.SUN).longitudeDeg
        assertTrue("Expected Sun near 280.4 deg at J2000, got $sunLon", abs(sunLon - 280.4) < 0.25)

        // Earth-Sun distance at early January (near perihelion) is ~0.983 AU.
        val sunDist = snap.positions.getValue(ClassicalBody.SUN).distanceAu
        assertTrue("Expected Sun distance near 0.983 AU, got $sunDist", abs(sunDist - 0.983) < 0.01)

        // Moon distance is ~356,500–406,700 km = ~0.00238–0.00272 AU.
        val moonDist = snap.positions.getValue(ClassicalBody.MOON).distanceAu
        assertTrue("Expected Moon distance ~0.0023–0.0028 AU, got $moonDist", moonDist in 0.0023..0.0028)
    }

    @Test
    fun marchEquinox2024_placesSunNearZeroDegreesTropical() {
        // 2024 March equinox occurred around 2024-03-20T03:06:21Z.
        val equinoxUtc = Instant.parse("2024-03-20T03:06:21Z")
        val snap = AstronomyEngineProbe.computeTropicalSnapshot(equinoxUtc)
        val sunLon = snap.positions.getValue(ClassicalBody.SUN).longitudeDeg
        val distFromZero = minOf(sunLon, 360.0 - sunLon)
        assertTrue("Expected Sun within 0.05 deg of 0 deg at March 2024 equinox, got $sunLon", distFromZero < 0.05)
    }

    @Test
    fun historicalDate_1943WarTimeUtcOffsetIndependent() {
        // Demonstrates engine takes UTC Instant directly (independent of hardcoded +5:30 IST).
        // Caller must convert local civil time using historical ZoneId (e.g. Asia/Kolkata 1943 = +6:30).
        val utc = Instant.parse("1943-08-15T00:00:00Z")
        val snap = AstronomyEngineProbe.computeTropicalSnapshot(utc)
        val sunLon = snap.positions.getValue(ClassicalBody.SUN).longitudeDeg
        // Mid-August Sun is in tropical Leo (~141–143°).
        assertTrue("Expected Sun in tropical Leo (~141-143 deg), got $sunLon", sunLon in 140.0..144.0)
    }
}
