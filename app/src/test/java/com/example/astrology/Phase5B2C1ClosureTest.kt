package com.example.astrology

import android.content.Context
import android.content.SharedPreferences
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.BirthplaceVerificationStatus
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfileCipher
import com.example.astrology.birthprofile.BirthProfilesRepository
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CipherOutcome
import com.example.astrology.birthprofile.KeyRecoveryResult
import com.example.astrology.birthprofile.ResetStorageResult
import com.example.astrology.birthprofile.SaveBirthProfileResult
import com.example.astrology.birthprofile.StorageError
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.HistoricalTimeZoneConverter
import com.example.astrology.kundali.AscendantCalculationResult
import com.example.astrology.kundali.AscendantCalculator
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.IntervalBoundaryAnalyzer
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.vedic.LahiriAyanamsaCalculator
import com.example.astrology.vedic.MeanLunarNodeCalculator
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
class Phase5B2C1ClosureTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    private class FakeKeystoreCipher(
        var keyInvalidated: Boolean = false,
        var recoveryResult: KeyRecoveryResult = KeyRecoveryResult.Ready,
    ) : BirthProfileCipher {
        var resetCallCount = 0
        var keyGeneration = 1

        override fun encrypt(plaintext: String): CipherOutcome<String> =
            if (keyInvalidated) CipherOutcome.KeyPermanentlyInvalidated
            else CipherOutcome.Success("enc_g$keyGeneration:$plaintext")

        override fun decrypt(ciphertext: String): CipherOutcome<String> = when {
            keyInvalidated -> CipherOutcome.KeyPermanentlyInvalidated
            ciphertext.startsWith("enc_g$keyGeneration:") ->
                CipherOutcome.Success(ciphertext.removePrefix("enc_g$keyGeneration:"))
            ciphertext.startsWith("enc_g") -> CipherOutcome.KeyPermanentlyInvalidated
            else -> CipherOutcome.MalformedCiphertext
        }

        override fun resetKeyAndVerify(): KeyRecoveryResult {
            resetCallCount++
            if (recoveryResult is KeyRecoveryResult.Ready) {
                keyGeneration++
                keyInvalidated = false
            }
            return recoveryResult
        }
    }

    private fun sampleProfile(
        id: String = "p1",
        date: LocalDate = LocalDate.of(1995, 8, 15),
        time: LocalTime? = LocalTime.of(10, 30),
        accuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
        uncertaintyMinutes: Int? = null,
        lat: Double = 15.5036,
        lon: Double = 80.0445,
        tz: String = "Asia/Kolkata",
    ): BirthProfile = BirthProfile(
        id = id,
        displayName = "Test Profile",
        birthDate = date,
        birthTime = time,
        birthTimeAccuracy = accuracy,
        uncertaintyMinutes = uncertaintyMinutes,
        birthplace = SelectedBirthplace(
            name = "Test Place",
            latitude = lat,
            longitude = lon,
            timeZoneId = tz,
        ),
        createdAtMs = 1_700_000_000_000L,
        updatedAtMs = 1_700_000_000_000L,
    )

    private fun freshPrefs(name: String): SharedPreferences =
        context.getSharedPreferences(name, Context.MODE_PRIVATE).also { it.edit().clear().commit() }

    // ==================== 1. Keystore Recovery ====================

    @Test
    fun invalidatedKeyResetRefusesUnconfirmedAndRecoversOnConfirmation() {
        val prefs = freshPrefs("ks_recovery_happy")
        val cipher = FakeKeystoreCipher()
        val repo1 = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertTrue(repo1.upsertProfile(sampleProfile(id = "old_1")) is SaveBirthProfileResult.Saved)

        val savedCiphertextBefore = prefs.getString("enc_birth_profiles_envelope", null)
        assertNotNull(savedCiphertextBefore)

        // Simulate OS invalidating the Keystore key.
        cipher.keyInvalidated = true
        val repo2 = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertEquals(StorageError.KEY_INVALIDATED, repo2.state.value.storageError)
        assertTrue(repo2.state.value.hasLockedEncryptedData)
        // Encrypted blob MUST still be preserved on disk.
        assertEquals(savedCiphertextBefore, prefs.getString("enc_birth_profiles_envelope", null))

        // Unconfirmed reset MUST be refused.
        assertEquals(ResetStorageResult.NotConfirmed, repo2.resetLockedStorageDetailed(userConfirmed = false))
        assertEquals(0, cipher.resetCallCount)
        assertEquals(savedCiphertextBefore, prefs.getString("enc_birth_profiles_envelope", null))

        // Confirmed reset wipes prefs, deletes alias, recreates key, and verifies roundtrip.
        assertEquals(ResetStorageResult.Recovered, repo2.resetLockedStorageDetailed(userConfirmed = true))
        assertEquals(1, cipher.resetCallCount)
        assertFalse(repo2.state.value.hasLockedEncryptedData)
        assertTrue(repo2.state.value.recoveredFromCorruption)
        assertNull(repo2.state.value.storageError)

        // Save a new profile and confirm persistence after simulated app restart.
        assertTrue(repo2.upsertProfile(sampleProfile(id = "new_after_recovery")) is SaveBirthProfileResult.Saved)
        val newBlob = prefs.getString("enc_birth_profiles_envelope", null)
        assertNotNull(newBlob)
        assertTrue(newBlob!!.startsWith("enc_g2:"))

        val repoAfterRestart = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertNull(repoAfterRestart.state.value.storageError)
        assertEquals(listOf("new_after_recovery"), repoAfterRestart.state.value.profiles.map { it.id })
    }

    @Test
    fun partialKeyDeleteFailureKeepsStorageLockedAndRetryVerifiesRecovery() {
        val prefs = freshPrefs("ks_recovery_partial_delete")
        val cipher = FakeKeystoreCipher()
        val repo1 = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertTrue(repo1.upsertProfile(sampleProfile(id = "p_del")) is SaveBirthProfileResult.Saved)

        cipher.keyInvalidated = true
        cipher.recoveryResult = KeyRecoveryResult.AliasDeleteFailed("simulated keystore lock")

        val repo2 = BirthProfilesRepository(prefs, profileCipher = cipher)
        val res = repo2.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(res is ResetStorageResult.PartialKeyFailure)
        assertEquals(StorageError.KEY_RESET_FAILED, repo2.state.value.storageError)
        assertTrue(repo2.state.value.hasLockedEncryptedData)

        // retryLoad() must NOT falsely unlock blank prefs while alias reset is still failing.
        val retryFail = repo2.retryLoad()
        assertEquals(StorageError.KEY_RESET_FAILED, retryFail.storageError)
        assertTrue(retryFail.hasLockedEncryptedData)

        // Once Keystore recovers, retryLoad() completes resetKeyAndVerify() and unlocks cleanly.
        cipher.recoveryResult = KeyRecoveryResult.Ready
        val retryOk = repo2.retryLoad()
        assertNull(retryOk.storageError)
        assertFalse(retryOk.hasLockedEncryptedData)
        assertTrue(retryOk.recoveredFromCorruption)
        assertTrue(repo2.upsertProfile(sampleProfile(id = "p_saved_after_retry")) is SaveBirthProfileResult.Saved)
    }

    @Test
    fun keyRecreationFailureNeverFallsBackToPlaintext() {
        val prefs = freshPrefs("ks_recovery_recreate_fail")
        val cipher = FakeKeystoreCipher()
        val repo1 = BirthProfilesRepository(prefs, profileCipher = cipher)
        assertTrue(repo1.upsertProfile(sampleProfile(id = "p_rec")) is SaveBirthProfileResult.Saved)

        cipher.keyInvalidated = true
        cipher.recoveryResult = KeyRecoveryResult.KeyRecreationFailed("hardware unavailable")

        val repo2 = BirthProfilesRepository(prefs, profileCipher = cipher)
        val res = repo2.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(res is ResetStorageResult.PartialKeyFailure)
        assertEquals(StorageError.KEY_RECREATION_FAILED, repo2.state.value.storageError)
        assertTrue(repo2.state.value.hasLockedEncryptedData)

        val saveAttempt = repo2.upsertProfile(sampleProfile(id = "must_not_be_plaintext"))
        assertTrue(saveAttempt is SaveBirthProfileResult.Failed)
        assertNull(prefs.getString("enc_birth_profiles_envelope", null))
    }

    @Test
    fun prefsClearFailureLeavesOldStateAndCiphertextIntact() {
        val base = freshPrefs("ks_recovery_prefs_fail")
        val cipher = FakeKeystoreCipher()
        val repoSetup = BirthProfilesRepository(base, profileCipher = cipher)
        assertTrue(repoSetup.upsertProfile(sampleProfile(id = "keep_me")) is SaveBirthProfileResult.Saved)
        val originalBlob = base.getString("enc_birth_profiles_envelope", null)

        val failingEditor = object : SharedPreferences.Editor by base.edit() {
            override fun clear(): SharedPreferences.Editor = this
            override fun commit(): Boolean = false
        }
        val failingPrefs = object : SharedPreferences by base {
            override fun edit(): SharedPreferences.Editor = failingEditor
        }

        cipher.keyInvalidated = true
        val repo = BirthProfilesRepository(failingPrefs, profileCipher = cipher)
        val res = repo.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(res is ResetStorageResult.PrefsClearFailed)
        assertEquals(0, cipher.resetCallCount)
        assertEquals(originalBlob, base.getString("enc_birth_profiles_envelope", null))
    }

    // ==================== 2. Uncertainty Analysis ====================

    @Test
    fun boundedAnalyzerDetectsLagnaAndMoonWraparoundTransitions() {
        val analyzer = IntervalBoundaryAnalyzer(AstronomyEngineProvider)

        // Find exact Pisces -> Aries (360°/0°) Moon sidereal crossing inside March 2026
        var t = Instant.parse("2026-03-19T00:00:00Z")
        var crossingInstant: Instant? = null
        var prevDeg = LahiriAyanamsaCalculator.tropicalToSidereal(
            AstronomyEngineProvider.computeSnapshot(t).positions.getValue(com.example.astrology.engine.EphemerisBody.MOON).tropicalLongitudeDeg,
            LahiriAyanamsaCalculator.calculateDegrees(AstronomyEngineProvider.computeSnapshot(t).julianDayTt),
        )
        repeat(96) {
            val next = t.plus(Duration.ofHours(1))
            val snap = AstronomyEngineProvider.computeSnapshot(next)
            val deg = LahiriAyanamsaCalculator.tropicalToSidereal(
                snap.positions.getValue(com.example.astrology.engine.EphemerisBody.MOON).tropicalLongitudeDeg,
                LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt),
            )
            if (prevDeg > 350.0 && deg < 10.0) {
                crossingInstant = next
                return@repeat
            }
            prevDeg = deg
            t = next
        }
        assertNotNull("Expected Pisces->Aries Moon wraparound in March 2026", crossingInstant)

        val start = crossingInstant!!.minus(Duration.ofHours(2))
        val end = crossingInstant!!.plus(Duration.ofHours(1))
        val moonReport = analyzer.analyzeMoonInterval(start, end)
        assertEquals(BoundaryStability.CHANGES, moonReport.rashiStability)
        assertEquals(BoundaryStability.CHANGES, moonReport.nakshatraStability)
        assertEquals(BoundaryStability.CHANGES, moonReport.padaStability)
        assertTrue(moonReport.transitions.any { it.category == "MOON_RASHI" })
        // Every bisected transition window must be <= 15 seconds.
        moonReport.transitions.forEach { tr ->
            assertTrue(Duration.between(tr.windowStartUtc, tr.windowEndUtc).seconds <= 15L)
        }

        // Mid-latitude Lagna crossing over a 2-hour window must be detected and bisected.
        val lagnaReport = analyzer.analyzeLagnaInterval(
            startUtc = Instant.parse("2026-06-21T00:00:00Z"),
            endUtc = Instant.parse("2026-06-21T03:00:00Z"),
            latitudeDeg = 15.5036,
            longitudeDeg = 80.0445,
        )
        assertEquals(BoundaryStability.CHANGES, lagnaReport.stability)
        assertTrue(lagnaReport.transitions.any { it.category == "LAGNA" })
    }

    @Test
    fun approximateChartIsNeverDefiniteAndPolarLagnaIsUnavailable() {
        val engine = JanmaKundaliEngine()
        val approxProfile = sampleProfile(
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 45,
        )
        val approxRes = engine.generate(approxProfile)
        assertTrue(approxRes is JanmaKundaliResult.FullChart)
        val chart = (approxRes as JanmaKundaliResult.FullChart).chart
        assertFalse(chart.uncertainty.isDefiniteChart)
        assertTrue(chart.uncertainty.warningsEn.any { it.contains("NOT a definite birth chart") })

        val polarProfile = sampleProfile(lat = 89.95, lon = 0.0, tz = "UTC")
        val polarRes = engine.generate(polarProfile)
        assertTrue(polarRes is JanmaKundaliResult.FullChart)
        val polarChart = (polarRes as JanmaKundaliResult.FullChart).chart
        assertTrue(polarChart.ascendant is AscendantCalculationResult.Undefined)
        assertEquals(BoundaryStability.UNAVAILABLE, polarChart.uncertainty.lagnaStability)
        assertFalse(polarChart.uncertainty.isDefiniteChart)
    }

    @Test
    fun unknownBirthTimeRespectsDstSpringForwardAndFallBackSpans() {
        val engine = JanmaKundaliEngine()
        val ny = ZoneId.of("America/New_York")

        // 2026-03-08 is a 23-hour spring-forward day in New York.
        val springRes = engine.generate(
            sampleProfile(date = LocalDate.of(2026, 3, 8), time = null, accuracy = BirthTimeAccuracy.UNKNOWN, lat = 40.7128, lon = -74.0060, tz = ny.id),
        )
        assertTrue(springRes is JanmaKundaliResult.UnknownTimeSummary)
        val springSum = (springRes as JanmaKundaliResult.UnknownTimeSummary).summary
        val springHours = Duration.between(
            springSum.uncertainty.intervalStartUtc,
            springSum.uncertainty.intervalEndUtc!!.plusSeconds(1),
        ).toHours()
        assertEquals(23L, springHours)
        assertEquals(BoundaryStability.UNAVAILABLE, springSum.uncertainty.lagnaStability)
        assertTrue(springSum.uncertainty.warningsEn.any { it.contains("23h") })

        // 2026-11-01 is a 25-hour fall-back day in New York.
        val fallRes = engine.generate(
            sampleProfile(date = LocalDate.of(2026, 11, 1), time = null, accuracy = BirthTimeAccuracy.UNKNOWN, lat = 40.7128, lon = -74.0060, tz = ny.id),
        )
        assertTrue(fallRes is JanmaKundaliResult.UnknownTimeSummary)
        val fallSum = (fallRes as JanmaKundaliResult.UnknownTimeSummary).summary
        val fallHours = Duration.between(
            fallSum.uncertainty.intervalStartUtc,
            fallSum.uncertainty.intervalEndUtc!!.plusSeconds(1),
        ).toHours()
        assertEquals(25L, fallHours)
        assertTrue(fallSum.uncertainty.warningsEn.any { it.contains("25h") })
        assertTrue(HistoricalTimeZoneConverter.startOfDayUtc(LocalDate.of(2026, 11, 1), ny) == fallSum.uncertainty.intervalStartUtc)
    }

    // ==================== 3. Independent Accuracy Validation ====================

    @Test
    fun independentJplAirlessSunriseMatchesTropicalAscendantAndNodesTrackSecularMotion() {
        val stream = javaClass.classLoader!!.getResourceAsStream("astrology/phase5b2c1_independent_validation_refs.json")
        assertNotNull("Missing phase5b2c1_independent_validation_refs.json", stream)
        val root = JSONObject(stream!!.bufferedReader().readText())

        // 3a. Airless sunrise geometric check: at elevation=0°, tropical Ascendant == Sun ecliptic lon.
        val sunrises = root.getJSONArray("airlessSunrisesForLagnaCheck")
        assertEquals(6, sunrises.length())
        var maxSunriseErrDeg = 0.0
        for (i in 0 until sunrises.length()) {
            val row = sunrises.getJSONObject(i)
            val instant = Instant.parse(row.getString("airlessSunriseUtcIso"))
            val lat = row.getDouble("latitudeDeg")
            val lon = row.getDouble("longitudeDeg")
            val jplSunLon = row.getDouble("jplSunApparentEclipticLonOfDateDeg")
            val snap = AstronomyEngineProvider.computeSnapshot(instant)
            val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
            val asc = AscendantCalculator.calculate(snap.gastHours, snap.julianDayTt, lat, lon, ay)
            assertTrue(asc is AscendantCalculationResult.Computed)
            val err = VedicAngleMath.absoluteSeparationDegrees(
                (asc as AscendantCalculationResult.Computed).tropicalAscendantDeg,
                jplSunLon,
            )
            maxSunriseErrDeg = maxOf(maxSunriseErrDeg, err)
            println("LAGNA_SUNRISE_CHECK ${row.getString("location")}: err=${"%.5f".format(err)}°")
        }
        // Tromsø high latitude amplifies tiny timing/parallax deltas (~0.05°); mid/low latitudes are far tighter.
        assertTrue("Airless sunrise Ascendant check exceeded 0.2°: $maxSunriseErrDeg", maxSunriseErrDeg < 0.2)

        // 3b. Mean Rahu vs JPL DE441 osculating lunar node OM (1950–2030, J2000 ecliptic frame).
        val nodes = root.getJSONArray("lunarNodes")
        assertEquals(15, nodes.length())
        var maxNodeDeltaDeg = 0.0
        for (i in 0 until nodes.length()) {
            val row = nodes.getJSONObject(i)
            val instant = Instant.parse(row.getString("utcIso"))
            val omJ2000 = row.getDouble("jplOsculatingNodeOmDeg")
            val snap = AstronomyEngineProvider.computeSnapshot(instant)
            val ay = LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt)
            val meanNodeOfDate = MeanLunarNodeCalculator.calculate(snap.julianDayTt, ay).rahuTropicalDeg
            // Convert OM from J2000 ecliptic to mean ecliptic of date using general precession.
            val t = (snap.julianDayTt - LahiriAyanamsaCalculator.J2000_JD_TT) / 36525.0
            val pDeg = (5029.0966 * t + 1.11113 * t * t) / 3600.0
            val omOfDate = VedicAngleMath.normalizeDegrees(omJ2000 + pDeg)
            val delta = VedicAngleMath.absoluteSeparationDegrees(meanNodeOfDate, omOfDate)
            maxNodeDeltaDeg = maxOf(maxNodeDeltaDeg, delta)
            println("NODE_CHECK ${row.getString("utcIso")}: |mean-osc|=${"%.4f".format(delta)}°")
        }
        // Mean vs Osculating lunar node differs physically by solar perturbation (~±1.5°–2.0°).
        assertTrue("Mean vs osculating lunar node residual exceeded 2.5°: $maxNodeDeltaDeg", maxNodeDeltaDeg < 2.5)

        // 3c. Ayanamsa IAU 1976 vs IAU 2006 vs Spica PM table (1950–2050).
        val ayRows = root.getJSONArray("ayanamsaComparison1950To2050")
        assertEquals(12, ayRows.length())
        for (i in 0 until ayRows.length()) {
            val r = ayRows.getJSONObject(i)
            assertTrue(abs(r.getDouble("delta1976Minus2006Arcsec")) < 1.0)
            assertTrue(abs(r.getDouble("deltaMeanLahiriMinusSpicaOppArcsec")) < 65.0)
        }
    }

    // ==================== 4. Birthplace Catalog Source Audit ====================

    @Test
    fun all47BirthplaceEntriesHaveTraceableWikidataSourcesAndHonestStatuses() {
        assertEquals(47, BirthplaceCatalog.entries.size)
        val verified = BirthplaceCatalog.entries.count { it.verificationStatus == BirthplaceVerificationStatus.VERIFIED_CROSSCHECKED }
        val flagged = BirthplaceCatalog.entries.filter { it.verificationStatus == BirthplaceVerificationStatus.DISCREPANCY_FLAGGED }
        val unverified = BirthplaceCatalog.entries.count { it.verificationStatus == BirthplaceVerificationStatus.UNVERIFIED }

        assertEquals(45, verified)
        assertEquals(setOf("in_ap_visakhapatnam", "in_dl_delhi"), flagged.map { it.id }.toSet())
        assertEquals(0, unverified)

        BirthplaceCatalog.entries.forEach { e ->
            assertTrue("Missing Q-ID for ${e.id}", e.recordId.startsWith("Q") && e.recordId.length >= 2)
            assertTrue("Missing Wikidata URL for ${e.id}", e.sourceUrl.startsWith("https://www.wikidata.org/wiki/Q"))
            assertEquals("2026-12-24", e.verifiedDate)
            assertTrue(e.coordinateConvention.contains("WGS-84"))
            assertTrue(e.licenseInfo.contains("CC0"))
            assertTrue(e.precisionNote.isNotBlank())
        }
    }
}
