package com.example.astrology

import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.kundali.NakshatraLords
import com.example.astrology.kundali.ResponsibleAstrologyNotice
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import com.example.screens.kundali.SouthIndianChartLayout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

/**
 * PHASE 5B.2-C PART B/D/E VALIDATION SUITE:
 * - All 28 real NASA JPL Horizons DE441 synthetic reference fixtures (196 planetary vectors)
 * - Mean Lahiri vs J2000 Spica reference quantification
 * - All 12 Rashi, 27 Nakshatra & 108 Pada boundaries
 * - Rahu/Ketu exact 180° opposition & non-physical node flags
 * - Ascendant 4-quadrant analytical checks, polar undefined guard, high-latitude flag
 * - Whole-Sign 12-house mapping & South Indian fixed-sign grid layout
 * - Approximate interval stability & Unknown-time noon/midnight non-fabrication
 * - Responsible astrology notice & historical-review blocking
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2CKundaliValidationTest {

    private val engine = JanmaKundaliEngine(AstronomyEngineProvider)

    private fun loadJplFixtureDocument(): JSONObject {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("astrology/jpl_kundali_reference_fixtures.json")) {
            "Missing jpl_kundali_reference_fixtures.json test resource"
        }
        return JSONObject(stream.bufferedReader().use { it.readText() })
    }

    private fun angularDiffDeg(a: Double, b: Double): Double {
        val d = ((a - b + 540.0) % 360.0) - 180.0
        return abs(d)
    }

    @Test
    fun all28JplHorizonsReferenceFixtures_matchTropicalLongitudesAndRetrogradeFlags() {
        val doc = loadJplFixtureDocument()
        val fixtures = doc.getJSONArray("fixtures")
        assertTrue("Expected >= 25 independent fixtures", fixtures.length() >= 25)
        assertEquals(28, fixtures.length())

        // Pre-declared conservative tolerances for apparent geocentric ecliptic-of-date longitudes:
        // Astronomy Engine MIT vs JPL DE441 should be well within 0.02° (72″) for Sun/planets
        // and 0.025° (90″) for Moon (accounting for TT/TDB + minor aberration convention differences).
        val planetToleranceDeg = 0.02
        val moonToleranceDeg = 0.025

        var maxErrSun = 0.0
        var maxErrMoon = 0.0
        var maxErrPlanets = 0.0
        var retrogradeChecks = 0

        for (i in 0 until fixtures.length()) {
            val f = fixtures.getJSONObject(i)
            val id = f.getString("id")
            val utc = Instant.parse(f.getString("utc"))
            val bodies = f.getJSONObject("bodies")
            val grahas = engine.computeNavagrahas(utc).associateBy { it.id }

            assertEquals("Expected 9 Navagrahas for $id", 9, grahas.size)

            // Verify exact 180° opposition between Rahu and Ketu for every epoch
            val rahu = grahas.getValue(GrahaId.RAHU)
            val ketu = grahas.getValue(GrahaId.KETU)
            assertFalse(rahu.id.isPhysicalPlanet)
            assertFalse(ketu.id.isPhysicalPlanet)
            assertFalse("Rahu must not use planetary retrograde marker", rahu.isRetrogradeForChart)
            assertFalse("Ketu must not use planetary retrograde marker", ketu.isRetrogradeForChart)
            val nodeOpp = angularDiffDeg((rahu.siderealLongitudeDeg + 180.0) % 360.0, ketu.siderealLongitudeDeg)
            assertTrue("Rahu/Ketu opposition violated on $id: $nodeOpp", nodeOpp < 1e-6)

            for ((jsonName, grahaId) in listOf(
                "SUN" to GrahaId.SUN,
                "MOON" to GrahaId.MOON,
                "MERCURY" to GrahaId.MERCURY,
                "VENUS" to GrahaId.VENUS,
                "MARS" to GrahaId.MARS,
                "JUPITER" to GrahaId.JUPITER,
                "SATURN" to GrahaId.SATURN,
            )) {
                val expected = bodies.getJSONObject(jsonName)
                val expLon = expected.getDouble("tropicalLongitudeDeg")
                val expRetro = expected.getBoolean("isRetrograde")
                val expSpeed = expected.getDouble("speedDegPerDay")
                val actual = grahas.getValue(grahaId)
                val err = angularDiffDeg(actual.tropicalLongitudeDeg, expLon)

                when (grahaId) {
                    GrahaId.SUN -> maxErrSun = maxOf(maxErrSun, err)
                    GrahaId.MOON -> maxErrMoon = maxOf(maxErrMoon, err)
                    else -> maxErrPlanets = maxOf(maxErrPlanets, err)
                }

                val tol = if (grahaId == GrahaId.MOON) moonToleranceDeg else planetToleranceDeg
                assertTrue(
                    "JPL mismatch on $id / $jsonName: actual=${actual.tropicalLongitudeDeg}, exp=$expLon, err=$err° > tol=$tol°",
                    err <= tol,
                )

                // Check retrograde agreement whenever speed is clearly away from stationarity (>= 0.015°/day)
                if (grahaId != GrahaId.SUN && grahaId != GrahaId.MOON && abs(expSpeed) >= 0.015) {
                    assertEquals(
                        "Retrograde flag mismatch on $id / $jsonName (speed=$expSpeed)",
                        expRetro,
                        actual.isRetrogradeForChart,
                    )
                    retrogradeChecks++
                }
            }
        }

        // Log concise summary for QA report capture (visible via Gradle --info or stdout)
        println(
            "PHASE5B2C_JPL_SUMMARY fixtures=${fixtures.length()} vectors=${fixtures.length() * 7} " +
                "maxErrSunDeg=${"%.5f".format(maxErrSun)} maxErrMoonDeg=${"%.5f".format(maxErrMoon)} " +
                "maxErrPlanetsDeg=${"%.5f".format(maxErrPlanets)} retrogradeChecks=$retrogradeChecks",
        )
        assertTrue("Expected retrograde/motion checks", retrogradeChecks >= 100)
    }

    @Test
    fun spicaReference_quantifiesMeanLahiriOffsetHonestly() {
        val doc = loadJplFixtureDocument()
        val spica = doc.getJSONObject("spicaReference")
        val j2000Tt = 2451545.0
        val computedMeanLahiri = LahiriAyanamsaCalculator.calculateDegrees(j2000Tt)
        val jsonMeanLahiri = spica.getDouble("shubhodayamMeanLahiriJ2000Deg")
        val exactSpicaOpposite = spica.getDouble("exactOppositeSpicaAyanamsaJ2000Deg")
        assertEquals(jsonMeanLahiri, computedMeanLahiri, 0.0005)
        // Known constant offset between CRC/IAE Mean Lahiri anchor and pure Spica-180 (~56.6″)
        val diffArcsec = (computedMeanLahiri - exactSpicaOpposite) * 3600.0
        assertTrue("Unexpected Lahiri-Spica offset: $diffArcsec″", diffArcsec in 50.0..65.0)
    }

    @Test
    fun all12Rashis_27Nakshatras_108Padas_andLords_classifyCleanlyAtBoundaries() {
        for (i in 0 until 12) {
            val mid = i * 30.0 + 15.0
            val r = VedicClassifier.classifyRashi(mid)
            assertEquals(i, r.index)
            assertEquals(i, VedicClassifier.classifyRashi(i * 30.0 + 0.001).index)
            assertEquals(i, VedicClassifier.classifyRashi(i * 30.0 + 29.999).index)
        }
        // Wraparound 359.999° -> Pisces (11), 360.0° -> Aries (0)
        assertEquals(11, VedicClassifier.classifyRashi(359.999).index)
        assertEquals(0, VedicClassifier.classifyRashi(360.0).index)

        val nakSpan = 360.0 / 27.0
        val padaSpan = nakSpan / 4.0
        for (n in 1..27) {
            val base = (n - 1) * nakSpan
            val nak = VedicClassifier.classifyNakshatra(base + 0.001)
            assertEquals(n, nak.number)
            assertEquals(1, nak.pada)
            assertNotNull(NakshatraLords.lordForNakshatraNumber(n))
            for (p in 1..4) {
                val sample = base + (p - 1) * padaSpan + 0.001
                val classified = VedicClassifier.classifyNakshatra(sample)
                assertEquals(n, classified.number)
                assertEquals(p, classified.pada)
            }
        }
        // Exact Vimshottari lord sequence checks
        assertEquals(GrahaId.KETU, NakshatraLords.lordForNakshatraNumber(1)) // Ashwini
        assertEquals(GrahaId.VENUS, NakshatraLords.lordForNakshatraNumber(2)) // Bharani
        assertEquals(GrahaId.MERCURY, NakshatraLords.lordForNakshatraNumber(9)) // Ashlesha
        assertEquals(GrahaId.KETU, NakshatraLords.lordForNakshatraNumber(10)) // Magha
        assertEquals(GrahaId.MERCURY, NakshatraLords.lordForNakshatraNumber(27)) // Revati
    }

    @Test
    fun ascendant_handlesPolarUndefined_highLatitudeFlag_andEquatorialQuadrants() {
        val j2000 = 2451545.0
        // Polar undefined guard
        val northPole = com.example.astrology.kundali.AscendantCalculator.calculate(
            gastHours = 6.0,
            julianDayTt = j2000,
            latitudeDeg = 90.0,
            longitudeDeg = 0.0,
            ayanamsaDeg = 23.857,
        )
        assertTrue(northPole is AscendantCalculationResult.Undefined)

        // Tromso high latitude warning flag
        val tromso = com.example.astrology.kundali.AscendantCalculator.calculate(
            gastHours = 12.0,
            julianDayTt = j2000,
            latitudeDeg = 69.6492,
            longitudeDeg = 18.9553,
            ayanamsaDeg = 23.857,
        )
        assertTrue(tromso is AscendantCalculationResult.Computed)
        assertTrue((tromso as AscendantCalculationResult.Computed).isHighLatitude)

        // Equatorial 4-quadrant analytical checks (RAMC = 0 -> 90°, 90 -> 180°, 180 -> 270°, 270 -> 0°)
        val quadrants = listOf(
            0.0 to 90.0,
            6.0 to 180.0,
            12.0 to 270.0,
            18.0 to 0.0,
        )
        for ((gastH, expectedTropAsc) in quadrants) {
            val res = com.example.astrology.kundali.AscendantCalculator.calculate(
                gastHours = gastH,
                julianDayTt = j2000,
                latitudeDeg = 0.0,
                longitudeDeg = 0.0,
                ayanamsaDeg = 23.857,
            ) as AscendantCalculationResult.Computed
            val err = angularDiffDeg(res.tropicalAscendantDeg, expectedTropAsc)
            assertTrue("Equatorial quadrant mismatch for GAST=${gastH}h: ${res.tropicalAscendantDeg} vs $expectedTropAsc", err < 0.01)
            assertFalse(res.isHighLatitude)
        }
    }

    @Test
    fun wholeSignHouses_andSouthIndianFixedSignLayout_areConsistent() {
        val profile = BirthProfile(
            id = "ongole-1",
            displayName = "Synthetic Ongole",
            birthDate = LocalDate.of(1995, 5, 14),
            birthTime = LocalTime.of(8, 30),
            birthTimeAccuracy = BirthTimeAccuracy.EXACT,
            birthplace = SelectedBirthplace(
                name = "Ongole",
                district = "Prakasam",
                state = "Andhra Pradesh",
                country = "India",
                latitude = 15.5057,
                longitude = 80.0499,
                timeZoneId = "Asia/Kolkata",
                precision = CoordinatePrecision.CITY_CENTROID,
            ),
        )
        val result = engine.generate(profile) as JanmaKundaliResult.FullChart
        val chart = result.chart
        val asc = chart.ascendant as AscendantCalculationResult.Computed

        assertEquals(12, chart.wholeSignHouses.size)
        assertEquals(1, chart.wholeSignHouses.first().houseNumber)
        assertEquals(asc.rashi.index, chart.wholeSignHouses.first().rashi.index)
        assertEquals(12, chart.wholeSignHouses.last().houseNumber)
        assertEquals((asc.rashi.index + 11) % 12, chart.wholeSignHouses.last().rashi.index)
        // Every one of the 9 Navagrahas must appear in exactly one Whole-Sign House
        val totalOccupants = chart.wholeSignHouses.sumOf { it.occupyingGrahas.size }
        assertEquals(9, totalOccupants)

        // Verify South Indian fixed-sign grid layout has all 12 signs in unique perimeter positions
        assertEquals(12, SouthIndianChartLayout.CELLS.size)
        assertEquals(11, SouthIndianChartLayout.rashiAt(0, 0)) // Meena top-left
        assertEquals(0, SouthIndianChartLayout.rashiAt(0, 1)) // Mesha
        assertEquals(2, SouthIndianChartLayout.rashiAt(0, 3)) // Mithuna
        assertEquals(5, SouthIndianChartLayout.rashiAt(3, 3)) // Kanya
        assertEquals(8, SouthIndianChartLayout.rashiAt(3, 0)) // Dhanu
        assertNull(SouthIndianChartLayout.rashiAt(1, 1)) // Center panel

        // Badge formatting: Rahu/Ketu get node marker '*', never planetary retrograde '(R)'
        val rahuBadgeEn = SouthIndianChartLayout.formatGrahaBadge(chart.graha(GrahaId.RAHU), Language.ENGLISH)
        assertTrue(rahuBadgeEn.contains("*"))
        assertFalse(rahuBadgeEn.contains("(R)"))
    }

    @Test
    fun approximateBirthTime_detectsLagnaInstability_acrossLargeWindow() {
        val approx = BirthProfile(
            id = "approx-1",
            displayName = "Approx Test",
            birthDate = LocalDate.of(2025, 3, 30),
            birthTime = LocalTime.of(6, 15),
            birthTimeAccuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 120,
            birthplace = SelectedBirthplace(
                name = "Tirupati",
                district = "Tirupati",
                state = "Andhra Pradesh",
                country = "India",
                latitude = 13.6288,
                longitude = 79.4192,
                timeZoneId = "Asia/Kolkata",
                precision = CoordinatePrecision.CITY_CENTROID,
            ),
        )
        val res = engine.generate(approx) as JanmaKundaliResult.FullChart
        assertEquals(BirthTimeAccuracy.APPROXIMATE, res.chart.uncertainty.accuracyMode)
        assertFalse("±120 min window must cross Lagna boundary", res.chart.uncertainty.isLagnaStable)
        assertTrue(res.chart.uncertainty.candidateLagnaRashis.size >= 2)
        assertTrue(res.chart.uncertainty.warningsEn.any { it.contains("Lagna changes") })
        assertTrue(res.chart.uncertainty.warningsTe.isNotEmpty())
    }

    @Test
    fun unknownBirthTime_neverFabricatesNoonOrMidnight_andBlocksLagna() {
        val unknown = BirthProfile(
            id = "unk-1",
            displayName = "Unknown Time Test",
            birthDate = LocalDate.of(2025, 5, 10),
            birthTime = null,
            birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
            birthplace = SelectedBirthplace(
                name = "Hyderabad",
                district = "Hyderabad",
                state = "Telangana",
                country = "India",
                latitude = 17.3850,
                longitude = 78.4867,
                timeZoneId = "Asia/Kolkata",
                precision = CoordinatePrecision.CITY_CENTROID,
            ),
        )
        val res = engine.generate(unknown)
        assertTrue(res is JanmaKundaliResult.UnknownTimeSummary)
        val summary = (res as JanmaKundaliResult.UnknownTimeSummary).summary
        assertFalse(summary.uncertainty.isLagnaStable)
        assertTrue(summary.uncertainty.warningsEn.any { it.contains("No noon or midnight") })
    }

    @Test
    fun pre1906India_isBlockedPendingHistoricalReview_and1943WarTimeUsesUtcPlus630() {
        val pre1906 = BirthProfile(
            id = "hist-1900",
            displayName = "Historical 1900",
            birthDate = LocalDate.of(1900, 6, 15),
            birthTime = LocalTime.of(11, 53),
            birthTimeAccuracy = BirthTimeAccuracy.EXACT,
            birthplace = SelectedBirthplace(
                name = "Kolkata",
                district = "Kolkata",
                state = "West Bengal",
                country = "India",
                latitude = 22.5726,
                longitude = 88.3639,
                timeZoneId = "Asia/Kolkata",
                precision = CoordinatePrecision.CITY_CENTROID,
            ),
        )
        val blockedRes = engine.generate(pre1906)
        assertTrue(blockedRes is JanmaKundaliResult.Blocked)
        assertTrue((blockedRes as JanmaKundaliResult.Blocked).readiness is CalculationReadiness.HistoricalVerificationRequired)

        val warTime1943 = BirthProfile(
            id = "hist-1943",
            displayName = "India War Time 1943",
            birthDate = LocalDate.of(1943, 7, 1),
            birthTime = LocalTime.of(12, 0),
            birthTimeAccuracy = BirthTimeAccuracy.EXACT,
            birthplace = SelectedBirthplace(
                name = "Chennai",
                district = "Chennai",
                state = "Tamil Nadu",
                country = "India",
                latitude = 13.0827,
                longitude = 80.2707,
                timeZoneId = "Asia/Kolkata",
                precision = CoordinatePrecision.CITY_CENTROID,
            ),
        )
        val warRes = engine.generate(warTime1943)
        assertTrue(warRes is JanmaKundaliResult.FullChart)
        assertEquals(23400, (warRes as JanmaKundaliResult.FullChart).chart.input.appliedOffsetSeconds)
    }

    @Test
    fun responsibleAstrologyNotice_containsBilingualNonPredictiveDisclaimers() {
        assertTrue(ResponsibleAstrologyNotice.NOTICE_EN.contains("not scientifically established"))
        assertTrue(ResponsibleAstrologyNotice.NOTICE_EN.contains("no predictions"))
        assertTrue(ResponsibleAstrologyNotice.NOTICE_TE.contains("శాస్త్రీయంగా నిరూపితమైనవి కావు"))
    }
}
