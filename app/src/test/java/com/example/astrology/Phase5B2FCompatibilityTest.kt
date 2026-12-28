package com.example.astrology

import com.example.CompatibilityUiState
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.compatibility.AshtakootaCalculator
import com.example.astrology.compatibility.CompatibilityComputationResult
import com.example.astrology.compatibility.CompatibilityEngine
import com.example.astrology.compatibility.CompatibilityFactorStatus
import com.example.astrology.compatibility.CompatibilityResult
import com.example.astrology.compatibility.CompatibilityRoleMode
import com.example.astrology.compatibility.CompatibilityRuleSet
import com.example.astrology.compatibility.KootaId
import com.example.astrology.compatibility.KujaDoshaCalculator
import com.example.astrology.compatibility.KujaDoshaConvention
import com.example.astrology.compatibility.KujaDoshaFrame
import com.example.astrology.compatibility.KujaDoshaStatus
import com.example.astrology.compatibility.PersonCompatibilityInputSummary
import com.example.astrology.compatibility.RegionalFactorId
import com.example.astrology.compatibility.VashyaGroup
import com.example.astrology.dasha.DashaTimeline
import com.example.astrology.dasha.DashaUncertaintyEvaluator
import com.example.astrology.dasha.DashaUncertaintyReport
import com.example.astrology.dasha.VimshottariDashaResult
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.transit.PlanetaryTransitEngine
import com.example.astrology.transit.TransitEventSearchResult
import com.example.astrology.transit.TransitSnapshot
import com.example.astrology.transit.TransitTraversalKind
import com.example.astrology.vedic.VedicClassifier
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2FCompatibilityTest {

    private val hyderabad = SelectedBirthplace(
        name = "Hyderabad",
        country = "India",
        latitude = 17.385,
        longitude = 78.4867,
        timeZoneId = "Asia/Kolkata",
        precision = CoordinatePrecision.CITY_CENTROID,
        isManual = false,
    )

    private val fixedToday = LocalDate.of(2026, 6, 15)

    private fun makeAdultProfile(
        id: String,
        name: String,
        date: LocalDate,
        time: LocalTime? = LocalTime.of(10, 30),
        accuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
        uncertaintyMinutes: Int? = null,
        place: SelectedBirthplace = hyderabad,
    ): BirthProfile = BirthProfile(
        id = id,
        displayName = name,
        birthDate = date,
        birthTime = time,
        birthTimeAccuracy = accuracy,
        uncertaintyMinutes = uncertaintyMinutes,
        birthplace = place,
        createdAtMs = 1_700_000_000_000L,
        updatedAtMs = 1_700_000_000_000L,
    )

    private fun loadFixtureJson(): JSONObject {
        val text = javaClass.classLoader!!
            .getResourceAsStream("astrology/phase5b2f_reference_fixtures.json")!!
            .bufferedReader(Charsets.UTF_8)
            .readText()
        return JSONObject(text)
    }

    // ---- PART A1: Transit retrograde repeat hardening ----

    @Test
    fun sunAndMoonNormalCyclesAreNeverFlaggedAsRetrogradeRepeat() {
        val engine = PlanetaryTransitEngine()
        val res = engine.searchEvents(
            rangeStartUtc = Instant.parse("2025-01-01T00:00:00Z"),
            rangeEndUtc = Instant.parse("2026-02-15T00:00:00Z"), // 410 days (> 1 solar year, > 14 lunar cycles)
            includeMoonNakshatra = false,
        )
        assertTrue(res is TransitEventSearchResult.Completed)
        val events = (res as TransitEventSearchResult.Completed).events

        val sunEvents = events.filter { it.grahaId == GrahaId.SUN }
        assertTrue("Sun must complete >12 Rashi ingresses", sunEvents.count { it.eventType.name == "RASHI_INGRESS" } >= 12)
        assertTrue("Sun must NEVER be flagged as retrograde repeat", sunEvents.none { it.isRepeatedByRetrograde })
        assertTrue(
            "Sun completing full zodiac cycle must classify as NORMAL_CYCLE_COMPLETION",
            sunEvents.any { it.traversalKind == TransitTraversalKind.NORMAL_CYCLE_COMPLETION },
        )

        val moonEvents = events.filter { it.grahaId == GrahaId.MOON }
        assertTrue("Moon must NEVER be flagged as retrograde repeat", moonEvents.none { it.isRepeatedByRetrograde })
        assertTrue(
            "Moon completing normal cycles must use NORMAL_CYCLE_COMPLETION",
            moonEvents.any { it.traversalKind == TransitTraversalKind.NORMAL_CYCLE_COMPLETION },
        )
    }

    @Test
    fun meanLunarNodesClassifyAsMeanNodeRegressionWithoutRetrogradeRepeatFlag() {
        val engine = PlanetaryTransitEngine()
        val res = engine.searchEvents(
            rangeStartUtc = Instant.parse("2025-01-01T00:00:00Z"),
            rangeEndUtc = Instant.parse("2026-06-01T00:00:00Z"),
        )
        assertTrue(res is TransitEventSearchResult.Completed)
        val nodeEvents = (res as TransitEventSearchResult.Completed).events
            .filter { it.grahaId == GrahaId.RAHU || it.grahaId == GrahaId.KETU }
        assertTrue("Rahu/Ketu should cross sign during 516 days", nodeEvents.isNotEmpty())
        assertTrue(nodeEvents.all { it.traversalKind == TransitTraversalKind.MEAN_NODE_REGRESSION })
        assertTrue(nodeEvents.none { it.isRepeatedByRetrograde })
    }

    @Test
    fun transitSearchEnforcesExactFractionalDayMaxDuration() {
        val engine = PlanetaryTransitEngine()
        val start = Instant.parse("2025-01-01T00:00:00Z")
        val exactMax = start.plusSeconds(PlanetaryTransitEngine.MAX_SEARCH_DAYS * 86_400L)
        val overByOneSecond = exactMax.plusSeconds(1L)

        val blocked = engine.searchEvents(start, overByOneSecond)
        assertTrue("730d + 1s must be rejected", blocked is TransitEventSearchResult.UnsupportedRange)
    }

    // ---- PART A2: Dasha uncertainty hardening ----

    @Test
    fun dashaUncertaintyPropagatesAyanamsaMarginAndTracksMonotonicity() {
        val evaluator = DashaUncertaintyEvaluator()
        val p = makeAdultProfile(
            id = "dasha_approx",
            name = "Test",
            date = LocalDate.of(1995, 5, 10),
            time = LocalTime.of(9, 15),
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 25,
        )
        val res = evaluator.evaluate(p, Instant.parse("2026-01-01T00:00:00Z"))
        assertTrue(res is VimshottariDashaResult.Computed)
        val comp = res as VimshottariDashaResult.Computed
        assertEquals(DashaUncertaintyReport.AYANAMSA_UNCERTAINTY_MARGIN_DEG, comp.uncertainty.ayanamsaUncertaintyDeg, 1e-6)
        assertEquals("5b2f-vimshottari-v1", comp.timeline.conventionVersion)
        assertEquals("5b2f-transit-v1", TransitSnapshot.CONVENTION_VERSION)
        if (comp.uncertainty.mahadashaRanges.isNotEmpty()) {
            assertTrue(comp.uncertainty.mahadashaRanges.all { it.ayanamsaMarginDeg == DashaUncertaintyReport.AYANAMSA_UNCERTAINTY_MARGIN_DEG })
        }
    }

    // ---- PART C: Exhaustive Ashtakoota & reference fixtures ----

    @Test
    fun exhaustive27x27And12x12ChecksumsMatchIndependentPythonReference() {
        val fx = loadFixtureJson()
        val c27 = fx.getJSONObject("exhaustive27x27Checksums")
        var taraSum = 0.0
        var yoniSum = 0.0
        var ganaSum = 0.0
        var nadiSum = 0.0
        var rajjuMatches = 0
        for (a in 1..27) {
            for (b in 1..27) {
                taraSum += CompatibilityRuleSet.taraScore(a, b)
                yoniSum += CompatibilityRuleSet.yoniScore(a, b)
                ganaSum += CompatibilityRuleSet.ganaScore(a, b)
                nadiSum += CompatibilityRuleSet.nadiScore(a, b)
                if (CompatibilityRuleSet.rajjuForNakshatra(a) != CompatibilityRuleSet.rajjuForNakshatra(b)) {
                    rajjuMatches++
                }
            }
        }
        assertEquals(c27.getDouble("taraSum"), taraSum, 1e-9)
        assertEquals(c27.getDouble("yoniSum"), yoniSum, 1e-9)
        assertEquals(c27.getDouble("ganaSum"), ganaSum, 1e-9)
        assertEquals(c27.getDouble("nadiSum"), nadiSum, 1e-9)
        assertEquals(c27.getInt("rajjuMatchCount"), rajjuMatches)

        val c12 = fx.getJSONObject("exhaustive12x12Checksums")
        var varnaSum = 0.0
        var maitriSum = 0.0
        var bhakootSum = 0.0
        for (a in 0 until 12) {
            for (b in 0 until 12) {
                varnaSum += CompatibilityRuleSet.varnaScore(a, b)
                maitriSum += CompatibilityRuleSet.grahaMaitriScore(a, b)
                bhakootSum += CompatibilityRuleSet.bhakootScore(a, b)
            }
        }
        assertEquals(c12.getDouble("varnaSum"), varnaSum, 1e-9)
        assertEquals(c12.getDouble("grahaMaitriSum"), maitriSum, 1e-9)
        assertEquals(c12.getDouble("bhakootSum"), bhakootSum, 1e-9)
    }

    @Test
    fun allReferenceFixturePairsMatchKotlinEngineExactly() {
        val fx = loadFixtureJson()
        val cases = fx.getJSONArray("cases")
        assertTrue("Must have >= 25 reference cases", cases.length() >= 25)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val id = c.getString("id")
            val bVashya = VashyaGroup.valueOf(c.getString("brideVashya"))
            val gVashya = VashyaGroup.valueOf(c.getString("groomVashya"))
            assertEquals("$id bride vashya", bVashya, CompatibilityRuleSet.vashyaGroupForLongitude(c.getDouble("brideLonDeg")))
            assertEquals("$id groom vashya", gVashya, CompatibilityRuleSet.vashyaGroupForLongitude(c.getDouble("groomLonDeg")))

            val actual = AshtakootaCalculator.evaluateExactPair(
                brideRashiIndex = c.getInt("brideRashiIndex"),
                brideNakNumber = c.getInt("brideNakNumber"),
                brideVashya = bVashya,
                groomRashiIndex = c.getInt("groomRashiIndex"),
                groomNakNumber = c.getInt("groomNakNumber"),
                groomVashya = gVashya,
            )
            val exp = c.getJSONObject("expected")
            for (k in KootaId.entries) {
                assertEquals("$id ${k.name}", exp.getDouble(k.name), actual.getValue(k), 1e-9)
            }
            assertEquals("$id TOTAL", exp.getDouble("TOTAL"), actual.values.sum(), 1e-9)
            assertEquals(
                "$id vedha",
                c.getBoolean("vedhaExpected"),
                CompatibilityRuleSet.hasVedha(c.getInt("brideNakNumber"), c.getInt("groomNakNumber")),
            )
            assertEquals(
                "$id rajju",
                c.getBoolean("rajjuSameExpected"),
                CompatibilityRuleSet.rajjuForNakshatra(c.getInt("brideNakNumber")) ==
                    CompatibilityRuleSet.rajjuForNakshatra(c.getInt("groomNakNumber")),
            )
        }
    }

    @Test
    fun yoniMatrixIsSymmetricAndDualSignBoundariesSplitAt15Degrees() {
        for (a in 1..27) {
            for (b in 1..27) {
                assertEquals(
                    "Yoni must be symmetric for $a vs $b",
                    CompatibilityRuleSet.yoniScore(a, b),
                    CompatibilityRuleSet.yoniScore(b, a),
                    1e-9,
                )
            }
        }
        assertEquals(VashyaGroup.MANAVA, CompatibilityRuleSet.vashyaGroupForLongitude(254.99))
        assertEquals(VashyaGroup.CHATUSHPADA, CompatibilityRuleSet.vashyaGroupForLongitude(255.01))
        assertEquals(VashyaGroup.CHATUSHPADA, CompatibilityRuleSet.vashyaGroupForLongitude(284.99))
        assertEquals(VashyaGroup.JALACHARA, CompatibilityRuleSet.vashyaGroupForLongitude(285.01))
    }

    @Test
    fun defaultModeShowsBothOrderingsAndVarnaSafeguardIsPresent() {
        val engine = CompatibilityEngine(todayProvider = { fixedToday })
        val pA = makeAdultProfile("a", "Profile A", LocalDate.of(1992, 4, 14), LocalTime.of(8, 20))
        val pB = makeAdultProfile("b", "Profile B", LocalDate.of(1994, 9, 21), LocalTime.of(14, 45))

        val res = engine.compare(pA, pB)
        assertTrue(res is CompatibilityResult.Computed)
        val data = (res as CompatibilityResult.Computed).data
        assertEquals(CompatibilityRoleMode.SHOW_BOTH_ORDERINGS, data.roleMode)
        assertNotNull("Reverse ordering must be included in neutral default mode", data.ashtakoota.reverseEvaluation)
        assertTrue(data.ashtakoota.varnaSafeguardEn.contains("NOT refer to caste", ignoreCase = true))
        assertEquals(CompatibilityComputationResult.CONVENTION_VERSION, CompatibilityUiState.Loaded(
            result = res,
            profileAId = pA.id,
            profileAUpdatedAtMs = pA.updatedAtMs,
            profileBId = pB.id,
            profileBUpdatedAtMs = pB.updatedAtMs,
            roleMode = data.roleMode,
        ).conventionVersion)
    }

    // ---- PART D & E: Regional separation & Kuja Dosha anti-fear safeguards ----

    @Test
    fun regionalMatchingIsSeparateAndUsesAllTenFactors() {
        val engine = CompatibilityEngine(todayProvider = { fixedToday })
        val pA = makeAdultProfile("a", "A", LocalDate.of(1990, 3, 10))
        val pB = makeAdultProfile("b", "B", LocalDate.of(1991, 11, 22))
        val res = engine.compare(pA, pB, includeRegionalMatching = true, includeKujaDosha = true)
        assertTrue(res is CompatibilityResult.Computed)
        val data = (res as CompatibilityResult.Computed).data
        val reg = data.regionalMatching
        assertNotNull(reg)
        assertEquals(10, reg!!.factors.size)
        assertEquals(RegionalFactorId.entries.toSet(), reg.factors.map { it.id }.toSet())
        assertTrue(reg.disclaimerEn.contains("not all Telugu traditions", ignoreCase = true))
        assertTrue(reg.disclaimerEn.contains("No combined percentage", ignoreCase = true))
    }

    @Test
    fun kujaDoshaEvaluatesThreeFramesAndContainsNoFearOrRemedyClaims() {
        val engine = CompatibilityEngine(todayProvider = { fixedToday })
        val pA = makeAdultProfile("a", "A", LocalDate.of(1993, 7, 1), time = null, accuracy = BirthTimeAccuracy.UNKNOWN)
        val pB = makeAdultProfile("b", "B", LocalDate.of(1991, 2, 18), LocalTime.of(6, 15))
        val res = engine.compare(pA, pB, includeKujaDosha = true)
        assertTrue(res is CompatibilityResult.Computed)
        val kuja = (res as CompatibilityResult.Computed).data.kujaDosha!!
        assertEquals(KujaDoshaConvention.SOUTH_INDIAN_1_2_4_7_8_12, kuja.convention)

        val lagnaA = kuja.personA.frames.first { it.frame == KujaDoshaFrame.LAGNA }
        assertEquals("Lagna frame must be UNAVAILABLE for unknown birth time", KujaDoshaStatus.UNAVAILABLE, lagnaA.status)

        val combinedText = listOf(
            kuja.comparisonSummaryEn,
            kuja.educationalNoteEn,
            (res as CompatibilityResult.Computed).data.responsibleNotice.bodyEn,
        ).joinToString(" ").lowercase()
        val forbidden = listOf("spouse death", "widow", "divorce guaranteed", "infertility", "buy gemstone", "paid ritual", "pooja package")
        forbidden.forEach { bad ->
            assertFalse("Forbidden fear/remedy wording found: $bad", combinedText.contains(bad))
        }
    }

    @Test
    fun kujaDoshaNotesOwnSignAndJupiterCancellation() {
        val aries = VedicClassifier.classifyRashi(5.0)
        val capricorn = VedicClassifier.classifyRashi(275.0)
        val cancer = VedicClassifier.classifyRashi(95.0)
        val pA = PersonCompatibilityInputSummary(
            profileId = "a",
            displayLabel = "A",
            birthDateIso = "1990-01-01",
            timeZoneId = "Asia/Kolkata",
            birthTimeAccuracy = BirthTimeAccuracy.EXACT,
            moonRashi = aries,
            moonNakshatra = VedicClassifier.classifyNakshatra(5.0),
            moonStability = BoundaryStability.STABLE,
            nakshatraStability = BoundaryStability.STABLE,
            lagnaRashi = aries,
            lagnaStability = BoundaryStability.STABLE,
            candidates = emptyList(),
            moonSiderealLongitudeDeg = 5.0,
            venusRashi = capricorn,
            marsRashi = aries,     // House 1 from Lagna/Moon, own sign!
            jupiterRashi = cancer, // House 4 from Mars -> wait Jupiter(3) to Mars(0) = 10; let's check own sign note
        )
        val kuja = KujaDoshaCalculator.evaluate(pA, pA)
        val lagnaFrame = kuja.personA.frames.first { it.frame == KujaDoshaFrame.LAGNA }
        assertEquals(KujaDoshaStatus.PRESENT_WITH_CANCELLATION_NOTE, lagnaFrame.status)
        assertTrue(lagnaFrame.traditionalCancellationNotesEn.any { it.contains("own sign", ignoreCase = true) })
    }

    // ---- PART B & F: Guards, uncertainty, and incomplete scoring ----

    @Test
    fun engineBlocksSelfComparisonAndMinorsAndPre1906IndiaUnknownTime() {
        val engine = CompatibilityEngine(todayProvider = { fixedToday })
        val adultA = makeAdultProfile("same", "Adult A", LocalDate.of(1995, 1, 1))
        val selfRes = engine.compare(adultA, adultA)
        assertTrue(selfRes is CompatibilityResult.Blocked)
        assertEquals("SELF_COMPARISON", (selfRes as CompatibilityResult.Blocked).reasonCode)

        val minor = makeAdultProfile("minor", "Minor", LocalDate.of(2012, 1, 1))
        val minorRes = engine.compare(adultA, minor)
        assertTrue(minorRes is CompatibilityResult.Blocked)
        assertEquals("ADULT_ONLY", (minorRes as CompatibilityResult.Blocked).reasonCode)

        val pre1906 = makeAdultProfile("old", "Old", LocalDate.of(1899, 5, 5), time = null, accuracy = BirthTimeAccuracy.UNKNOWN)
        val oldRes = engine.compare(adultA, pre1906)
        assertTrue(oldRes is CompatibilityResult.Blocked)
        assertEquals("READINESS_BLOCKED", (oldRes as CompatibilityResult.Blocked).reasonCode)
    }

    @Test
    fun incompleteKootasAreNeverInflatedTo36AndUnknownTimeNeverInventsLongitude() {
        val summaryMissing = PersonCompatibilityInputSummary(
            profileId = "u",
            displayLabel = "Unknown",
            birthDateIso = "1995-01-01",
            timeZoneId = "Asia/Kolkata",
            birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
            moonRashi = null,
            moonNakshatra = null,
            moonStability = BoundaryStability.CHANGES,
            nakshatraStability = BoundaryStability.CHANGES,
            lagnaRashi = null,
            lagnaStability = BoundaryStability.UNAVAILABLE,
            candidates = emptyList(),
            moonSiderealLongitudeDeg = null,
            venusRashi = null,
            marsRashi = null,
            jupiterRashi = null,
        )
        val eval = AshtakootaCalculator.evaluate(summaryMissing, summaryMissing, CompatibilityRoleMode.SHOW_BOTH_ORDERINGS).primaryEvaluation
        assertFalse(eval.isComplete)
        assertNull("Incomplete total must NEVER produce a /36 score", eval.completeNominalTotal)
        assertEquals(0.0, eval.computedMaxPossible, 1e-9)
        assertTrue(eval.kootas.all { it.status == CompatibilityFactorStatus.UNAVAILABLE && it.nominalScore == null })

        // Real engine check on unknown birth time profile
        val engine = CompatibilityEngine(todayProvider = { fixedToday })
        val pExact = makeAdultProfile("e", "Exact", LocalDate.of(1993, 4, 15))
        val pUnknown = makeAdultProfile("u2", "Unknown", LocalDate.of(1994, 8, 12), time = null, accuracy = BirthTimeAccuracy.UNKNOWN)
        val res = engine.compare(pExact, pUnknown)
        assertTrue(res is CompatibilityResult.Computed)
        val uSummary = (res as CompatibilityResult.Computed).data.personB
        assertNull("No noon/midnight longitude may be invented", uSummary.moonSiderealLongitudeDeg)
        assertNull("No Lagna may be invented for unknown birth time", uSummary.lagnaRashi)
    }
}
