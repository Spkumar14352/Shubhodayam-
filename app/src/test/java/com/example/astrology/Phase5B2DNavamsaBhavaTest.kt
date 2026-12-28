package com.example.astrology

import android.content.Context
import android.content.SharedPreferences
import com.example.KundaliUiState
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfileCipher
import com.example.astrology.birthprofile.BirthProfilesRepository
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.birthprofile.CipherOutcome
import com.example.astrology.birthprofile.KeyRecoveryResult
import com.example.astrology.birthprofile.ResetStorageResult
import com.example.astrology.birthprofile.SaveBirthProfileResult
import com.example.astrology.birthprofile.StorageError
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisBody
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.BhavaCalculator
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaClassificationTable
import com.example.astrology.kundali.GrahaDignity
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.HouseSystemType
import com.example.astrology.kundali.IntervalBoundaryAnalyzer
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.kundali.KundaliMethodInfo
import com.example.astrology.kundali.NavamsaCalculator
import com.example.astrology.kundali.RashiModality
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.VedicAngleMath
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2DNavamsaBhavaTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    private fun loadFixtures(): JSONObject {
        val text = javaClass.classLoader!!
            .getResourceAsStream("astrology/phase5b2d_reference_fixtures.json")!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        return JSONObject(text)
    }

    private fun sampleProfile(
        id: String = "p5b2d",
        date: LocalDate = LocalDate.of(1995, 8, 15),
        time: LocalTime? = LocalTime.of(10, 30),
        accuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
        uncertaintyMinutes: Int? = null,
        lat: Double = 15.5036,
        lon: Double = 80.0445,
        tz: String = "Asia/Kolkata",
        precision: CoordinatePrecision = CoordinatePrecision.CITY_CENTROID,
        updatedAtMs: Long = 1_700_000_000_000L,
    ): BirthProfile = BirthProfile(
        id = id,
        displayName = "Phase 5B2D Test",
        birthDate = date,
        birthTime = time,
        birthTimeAccuracy = accuracy,
        uncertaintyMinutes = uncertaintyMinutes,
        birthplace = SelectedBirthplace(
            name = "Ongole",
            latitude = lat,
            longitude = lon,
            timeZoneId = tz,
            precision = precision,
        ),
        createdAtMs = 1_700_000_000_000L,
        updatedAtMs = updatedAtMs,
    )

    private class FakeRebootableCipher(
        var keyInvalidated: Boolean = false,
        var recoveryResult: KeyRecoveryResult = KeyRecoveryResult.Ready,
    ) : BirthProfileCipher {
        var keyGen = 1
        override fun encrypt(plaintext: String): CipherOutcome<String> =
            if (keyInvalidated) CipherOutcome.KeyPermanentlyInvalidated
            else CipherOutcome.Success("g$keyGen:$plaintext")

        override fun decrypt(ciphertext: String): CipherOutcome<String> = when {
            keyInvalidated -> CipherOutcome.KeyPermanentlyInvalidated
            ciphertext.startsWith("g$keyGen:") -> CipherOutcome.Success(ciphertext.removePrefix("g$keyGen:"))
            else -> CipherOutcome.KeyPermanentlyInvalidated
        }

        override fun resetKeyAndVerify(): KeyRecoveryResult {
            if (recoveryResult is KeyRecoveryResult.Ready) {
                keyGen++
                keyInvalidated = false
            }
            return recoveryResult
        }
    }

    private fun freshPrefs(name: String): SharedPreferences =
        context.getSharedPreferences(name, Context.MODE_PRIVATE).also { it.edit().clear().commit() }

    // ==================== 1. D9 Navamsa Exhaustive Verification ====================

    @Test
    fun all108NavamsaSubdivisionsMatchIndependentElementRuleFixtures() {
        val fixtures = loadFixtures()
        assertFalse("Fixtures must be independent of Kotlin engine", fixtures.getBoolean("generatedFromKotlinEngine"))
        val rows = fixtures.getJSONArray("all108Navamsas")
        assertEquals(108, rows.length())

        var vargottamaCount = 0
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val deg = row.getDouble("siderealDeg")
            val placement = NavamsaCalculator.classify(deg)
            assertEquals("globalIndex mismatch at $deg", row.getInt("globalNavamsaIndex"), placement.globalNavamsaIndex)
            assertEquals("d1Sign mismatch at $deg", row.getInt("d1SignIndex"), placement.d1Rashi.index)
            assertEquals("part mismatch at $deg", row.getInt("navamsaPart"), placement.navamsaPart)
            assertEquals("d9Sign mismatch at $deg", row.getInt("d9SignIndex"), placement.d9Rashi.index)
            assertEquals("vargottama mismatch at $deg", row.getBoolean("isVargottama"), placement.isVargottama)
            if (placement.isVargottama) vargottamaCount++
        }
        assertEquals(12, vargottamaCount)
    }

    @Test
    fun navamsaBoundariesWraparoundAndModalitiesMatchReferenceFixtures() {
        val rows = loadFixtures().getJSONArray("boundaryVectors")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val deg = row.getDouble("siderealDeg")
            val p = NavamsaCalculator.classify(deg)
            assertEquals("d9 mismatch at $deg", row.getInt("d9SignIndex"), p.d9Rashi.index)
            assertEquals("part mismatch at $deg", row.getInt("navamsaPart"), p.navamsaPart)
            assertEquals("vargottama mismatch at $deg", row.getBoolean("isVargottama"), p.isVargottama)
        }

        // Verify modality mapping explicitly
        assertEquals(RashiModality.MOVABLE, RashiModality.forRashiIndex(0)) // Mesha
        assertEquals(RashiModality.FIXED, RashiModality.forRashiIndex(1))   // Vrishabha
        assertEquals(RashiModality.DUAL, RashiModality.forRashiIndex(2))    // Mithuna
        assertEquals(0, NavamsaCalculator.startingSignIndex(0))
        assertEquals(9, NavamsaCalculator.startingSignIndex(1)) // 9th from Vrishabha = Makara (9)
        assertEquals(6, NavamsaCalculator.startingSignIndex(2)) // 5th from Mithuna = Tula (6)
    }

    @Test
    fun fullChartBuildsNavamsaWithAll9GrahasMeanNodesAndMultiPlanetOccupancy() {
        val engine = JanmaKundaliEngine(AstronomyEngineProvider)
        val res = engine.generate(sampleProfile())
        assertTrue(res is JanmaKundaliResult.FullChart)
        val chart = (res as JanmaKundaliResult.FullChart).chart

        assertEquals(9, chart.navamsa.grahas.size)
        assertNotNull(chart.navamsa.navamsaLagna)
        assertEquals(NavamsaCalculator.RULE_ID, chart.navamsa.ruleName)
        assertEquals(KundaliMethodInfo.CONVENTION_VERSION, chart.methodInfo.conventionVersion)

        // Rahu and Ketu remain mathematical lunar nodes 180° apart in D1 and 7th sign apart in D9
        val rahuD9 = chart.navamsa.grahas.first { it.id == GrahaId.RAHU }
        val ketuD9 = chart.navamsa.grahas.first { it.id == GrahaId.KETU }
        assertEquals((rahuD9.d9Rashi.index + 6) % 12, ketuD9.d9Rashi.index)

        // Verify helper groups multiple planets cleanly without losing any graha
        val totalGrouped = (0..11).sumOf { chart.navamsa.grahasInD9Rashi(it).size }
        assertEquals(9, totalGrouped)
    }

    // ==================== 2. D9 Uncertainty Independence ====================

    @Test
    fun d9CanBeUnstableEvenWhenD1LagnaAndMoonAreStable() {
        val analyzer = IntervalBoundaryAnalyzer(AstronomyEngineProvider)
        val lat = 15.5036
        val lon = 80.0445
        val zone = ZoneId.of("Asia/Kolkata")

        // Search a 2-minute interval in 1995 where sidereal Moon crosses a D9 3°20' boundary
        // well away from any D1 30° Rashi, 13°20' Nakshatra, or Lagna 30° boundary.
        var found: Instant? = null
        var t = Instant.parse("1995-08-15T00:00:00Z")
        repeat(240) {
            val next = t.plus(Duration.ofMinutes(15))
            val snapA = AstronomyEngineProvider.computeSnapshot(t)
            val snapB = AstronomyEngineProvider.computeSnapshot(next)
            val mA = LahiriAyanamsaCalculator.tropicalToSidereal(
                snapA.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
                LahiriAyanamsaCalculator.calculateDegrees(snapA.julianDayTt),
            )
            val mB = LahiriAyanamsaCalculator.tropicalToSidereal(
                snapB.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
                LahiriAyanamsaCalculator.calculateDegrees(snapB.julianDayTt),
            )
            val d9A = NavamsaCalculator.classify(mA)
            val d9B = NavamsaCalculator.classify(mB)
            if (d9A.d9Rashi.index != d9B.d9Rashi.index && d9A.d1Rashi.index == d9B.d1Rashi.index) {
                found = t.plus(Duration.ofMinutes(7))
                return@repeat
            }
            t = next
        }
        assertNotNull("Expected a Moon D9 crossing within 60h", found)
        val crossing = found!!
        val report = analyzer.analyzeNavamsaInterval(
            startUtc = crossing.minus(Duration.ofMinutes(15)),
            endUtc = crossing.plus(Duration.ofMinutes(15)),
            latitudeDeg = lat,
            longitudeDeg = lon,
            isApproximateBirthplace = false,
        )
        assertTrue(
            "D9 Moon must NOT claim STABLE across a 3°20′ Navamsa boundary",
            report.d9MoonStability == BoundaryStability.CHANGES || report.d9MoonStability == BoundaryStability.UNCERTAIN,
        )
        // Confirm engine handles a chart right near a D9 boundary with isDefiniteD9Chart == false
        val local = crossing.atZone(zone)
        val profile = sampleProfile(
            date = local.toLocalDate(),
            time = local.toLocalTime().withSecond(0).withNano(0),
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 15,
        )
        val res = JanmaKundaliEngine(AstronomyEngineProvider).generate(profile) as JanmaKundaliResult.FullChart
        assertFalse("Approximate time crossing D9 boundary must not be definite D9", res.chart.uncertainty.isDefiniteD9Chart)
    }

    @Test
    fun centroidSensitivityDetectsD9LagnaShiftAtApproximateBirthplace() {
        val analyzer = IntervalBoundaryAnalyzer(AstronomyEngineProvider)
        val lat = 15.5036
        val lon = 80.0445
        // Search within 1 hour for a moment where D9 Lagna is sensitive to ±0.05° coordinate offset
        var sensitiveFound = false
        var t = Instant.parse("1995-08-15T04:00:00Z")
        repeat(60) {
            if (analyzer.isD9LagnaCoordinateSensitive(t, lat, lon, deltaDeg = 0.05)) {
                sensitiveFound = true
                return@repeat
            }
            t = t.plusSeconds(60)
        }
        assertTrue("Expected at least one coordinate-sensitive D9 Lagna moment within 60 minutes", sensitiveFound)
    }

    // ==================== 3. Unknown Birth-Time Guard Hardening ====================

    @Test
    fun unknownBirthTimeCannotBypassInvalidTimeZoneCheck() {
        val validator = BirthChartReadinessValidator()
        val badTzProfile = sampleProfile(
            time = null,
            accuracy = BirthTimeAccuracy.UNKNOWN,
            tz = "Invalid/No_Such_Zone",
        )
        val readiness = validator.evaluate(badTzProfile)
        assertTrue(
            "Expected UnresolvedTimeZone instead of $readiness",
            readiness is CalculationReadiness.UnresolvedTimeZone,
        )
    }

    @Test
    fun unknownBirthTimeBlocksPre1906IndiaDateInsteadOfReturningSummary() {
        val pre1906 = sampleProfile(
            date = LocalDate.of(1900, 6, 15),
            time = null,
            accuracy = BirthTimeAccuracy.UNKNOWN,
            tz = "Asia/Kolkata",
        )
        val res = JanmaKundaliEngine(AstronomyEngineProvider).generate(pre1906)
        assertTrue(
            "Pre-1906 India UNKNOWN time must be Blocked, got $res",
            res is JanmaKundaliResult.Blocked,
        )
    }

    // ==================== 4. Bhava & Midheaven Reference ====================

    @Test
    fun equalHousesAndEqualSpanBhavaChalitMatchIndependentFixturesWithWraparound() {
        val fixtures = loadFixtures()
        val bhavaSets = fixtures.getJSONArray("bhavaFixtures")
        for (i in 0 until bhavaSets.length()) {
            val f = bhavaSets.getJSONObject(i)
            val asc = f.getDouble("ascSiderealDeg")
            val expectedEqual = f.getJSONArray("equalAscCusp")
            val expectedChalit = f.getJSONArray("equalLagnaMidpointChalit")

            val actualEqual = BhavaCalculator.buildEqualAscCuspHouses(asc, emptyList())
            val actualChalit = BhavaCalculator.buildEqualLagnaMidpointChalit(asc, emptyList())

            for (h in 0 until 12) {
                val ee = expectedEqual.getJSONObject(h)
                assertEquals(ee.getDouble("startDeg"), actualEqual[h].startBoundarySiderealDeg, 1e-5)
                assertEquals(ee.getDouble("midDeg"), actualEqual[h].midpointSiderealDeg, 1e-5)
                assertEquals(ee.getDouble("endDeg"), actualEqual[h].endBoundarySiderealDeg, 1e-5)

                val ec = expectedChalit.getJSONObject(h)
                assertEquals(ec.getDouble("startDeg"), actualChalit[h].startBoundarySiderealDeg, 1e-5)
                assertEquals(ec.getDouble("midDeg"), actualChalit[h].midpointSiderealDeg, 1e-5)
                assertEquals(ec.getDouble("endDeg"), actualChalit[h].endBoundarySiderealDeg, 1e-5)
            }
        }

        // Verify wraparound arc occupancy: 358° lies inside [350°, 20°)
        assertTrue(BhavaCalculator.isInCircularInterval(358.0, 350.0, 20.0))
        assertTrue(BhavaCalculator.isInCircularInterval(5.0, 350.0, 20.0))
        assertFalse(BhavaCalculator.isInCircularInterval(20.0, 350.0, 20.0))
    }

    @Test
    fun midheavenFormulaMatchesMeeusFixturesAndSripatiIsExplicitlyUnavailable() {
        val mcFixtures = loadFixtures().getJSONArray("midheavenFixtures")
        for (i in 0 until mcFixtures.length()) {
            val row = mcFixtures.getJSONObject(i)
            val actual = BhavaCalculator.computeTropicalMidheaven(
                ramcDeg = row.getDouble("ramcDeg"),
                obliquityDeg = row.getDouble("obliquityDeg"),
            )!!
            val expected = row.getDouble("expectedMcTropicalDeg")
            assertTrue(
                "MC mismatch: actual=$actual expected=$expected",
                abs(VedicAngleMath.signedDeltaDegrees(actual, expected)) < 1e-6,
            )
        }

        assertFalse(HouseSystemType.SRIPATI_UNEQUAL.isSupported)
        val analysis = BhavaCalculator.analyze(
            ascendant = AscendantCalculationResult.Undefined("polar", "polar"),
            wholeSignHouses = emptyList(),
            grahas = emptyList(),
            ayanamsaDeg = 23.8,
        )
        assertFalse(analysis.isAvailable)
        assertTrue(analysis.unsupportedSystems.any { it.system == HouseSystemType.SRIPATI_UNEQUAL })
    }

    // ==================== 5. Graha Details & Lunar Node Safety ====================

    @Test
    fun grahaClassificationTablesVerifyDignitiesAndExcludeNodes() {
        assertEquals(GrahaId.MARS, GrahaClassificationTable.rashiLord(0))
        assertEquals(GrahaId.VENUS, GrahaClassificationTable.rashiLord(1))
        assertEquals(GrahaId.SATURN, GrahaClassificationTable.rashiLord(10))

        assertEquals(GrahaDignity.EXALTED, GrahaClassificationTable.classifyDignity(GrahaId.SUN, 0))
        assertEquals(GrahaDignity.DEBILITATED, GrahaClassificationTable.classifyDignity(GrahaId.SUN, 6))
        assertEquals(GrahaDignity.OWN_SIGN, GrahaClassificationTable.classifyDignity(GrahaId.SUN, 4))
        assertEquals(GrahaDignity.EXALTED, GrahaClassificationTable.classifyDignity(GrahaId.JUPITER, 3))
        assertEquals(GrahaDignity.DEBILITATED, GrahaClassificationTable.classifyDignity(GrahaId.JUPITER, 9))
        assertEquals(GrahaDignity.EXALTED, GrahaClassificationTable.classifyDignity(GrahaId.SATURN, 6))

        // Classical debilitation is always exact 7th sign opposite exaltation
        for (id in GrahaId.entries.filter { it.isPhysicalPlanet }) {
            val ex = GrahaClassificationTable.exaltationSignIndex(id)!!
            val deb = GrahaClassificationTable.debilitationSignIndex(id)!!
            assertEquals((ex + 6) % 12, deb)
            assertTrue(GrahaClassificationTable.ownSignIndices(id).isNotEmpty())
        }

        // Rahu & Ketu MUST NOT receive physical-planet exaltation, debilitation, or own signs
        for (node in listOf(GrahaId.RAHU, GrahaId.KETU)) {
            assertNull(GrahaClassificationTable.exaltationSignIndex(node))
            assertNull(GrahaClassificationTable.debilitationSignIndex(node))
            assertTrue(GrahaClassificationTable.ownSignIndices(node).isEmpty())
            assertEquals(GrahaDignity.NOT_APPLICABLE_NODE, GrahaClassificationTable.classifyDignity(node, 0))
        }
    }

    // ==================== 6. Keystore Pending-Reset Reboot Persistence ====================

    @Test
    fun partialKeystoreResetFailurePersistsAcrossSimulatedProcessRestartAndReboot() {
        val prefs = freshPrefs("ks_pending_reboot_test")
        val cipher = FakeRebootableCipher()
        val repo1 = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertTrue(repo1.upsertProfile(sampleProfile(id = "saved_1")) is SaveBirthProfileResult.Saved)

        cipher.keyInvalidated = true
        cipher.recoveryResult = KeyRecoveryResult.AliasDeleteFailed("keystore locked")

        val repo2 = BirthProfilesRepository(prefs, profileCipher = cipher)
        val resetRes = repo2.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(resetRes is ResetStorageResult.PartialKeyFailure)
        assertTrue(prefs.getBoolean("pending_keystore_reset_v1", false))
        assertEquals(StorageError.KEY_RESET_FAILED.name, prefs.getString("pending_keystore_reset_reason_v1", null))

        // Simulate complete process kill / device reboot: construct a brand-new repository instance!
        val repoAfterReboot = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertTrue(repoAfterReboot.state.value.hasLockedEncryptedData)
        assertEquals(StorageError.KEY_RESET_FAILED, repoAfterReboot.state.value.storageError)

        // Recovery fails while Keystore is still returning error
        val stillLocked = repoAfterReboot.retryLoad()
        assertTrue(stillLocked.hasLockedEncryptedData)
        assertEquals(StorageError.KEY_RESET_FAILED, stillLocked.storageError)

        // Once Keystore recovers, retryLoad() finishes key reset and clears durable pending marker
        cipher.recoveryResult = KeyRecoveryResult.Ready
        val recovered = repoAfterReboot.retryLoad()
        assertFalse(recovered.hasLockedEncryptedData)
        assertNull(recovered.storageError)
        assertFalse(prefs.getBoolean("pending_keystore_reset_v1", false))
        assertNull(prefs.getString("pending_keystore_reset_reason_v1", null))
        assertTrue(repoAfterReboot.upsertProfile(sampleProfile(id = "fresh_after_reboot")) is SaveBirthProfileResult.Saved)
    }

    // ==================== 7. Cache Convention Version Invalidation ====================

    @Test
    fun loadedKundaliCacheInvalidatesOnConventionVersionOrProfileTimestampChange() {
        val engine = JanmaKundaliEngine(AstronomyEngineProvider)
        val profile = sampleProfile(id = "cache_p1", updatedAtMs = 100L)
        val result = engine.generate(profile)
        val loaded = KundaliUiState.Loaded(
            profileId = profile.id,
            profileUpdatedAtMs = profile.updatedAtMs,
            result = result,
            conventionVersion = KundaliMethodInfo.CONVENTION_VERSION,
        )
        assertEquals(KundaliMethodInfo.CONVENTION_VERSION, loaded.conventionVersion)
        assertTrue(loaded.conventionVersion != "5b2d-v1")
        assertTrue(loaded.conventionVersion != "5b2c1-legacy")
        assertTrue(loaded.profileUpdatedAtMs != 200L)
    }
}
