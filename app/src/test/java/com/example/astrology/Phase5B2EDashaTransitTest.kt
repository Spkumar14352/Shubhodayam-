package com.example.astrology

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.DashaUiState
import com.example.TransitUiState
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.BirthplaceInputValidator
import com.example.astrology.birthplace.CoordinatePrecision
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
import com.example.astrology.dasha.DashaUncertaintyEvaluator
import com.example.astrology.dasha.DashaYearConvention
import com.example.astrology.dasha.VimshottariDashaCalculator
import com.example.astrology.dasha.VimshottariDashaResult
import com.example.astrology.dasha.VimshottariSequence
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisBody
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.kundali.GrahaId
import com.example.astrology.kundali.GrahaMotionStatus
import com.example.astrology.kundali.JanmaKundaliEngine
import com.example.astrology.kundali.JanmaKundaliResult
import com.example.astrology.kundali.KundaliMethodInfo
import com.example.astrology.transit.PlanetaryTransitEngine
import com.example.astrology.transit.SaturnTransitClassification
import com.example.astrology.transit.TransitEventSearchResult
import com.example.astrology.transit.TransitEventType
import com.example.astrology.transit.TransitSnapshot
import com.example.astrology.vedic.LahiriAyanamsaCalculator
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
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2EDashaTransitTest {

    // ==================== Fault-Injecting Helpers ====================

    private class FaultInjectingSharedPreferences(
        private val delegate: SharedPreferences,
        private val failClear: () -> Boolean = { false },
        private val failPutKey: (String) -> Boolean = { false },
        private val failRemoveKey: (String) -> Boolean = { false },
    ) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor =
            FaultInjectingEditor(delegate.edit(), failClear, failPutKey, failRemoveKey)
    }

    private class FaultInjectingEditor(
        private val delegate: SharedPreferences.Editor,
        private val failClear: () -> Boolean,
        private val failPutKey: (String) -> Boolean,
        private val failRemoveKey: (String) -> Boolean,
    ) : SharedPreferences.Editor by delegate {
        private var shouldFailCommit = false

        override fun clear(): SharedPreferences.Editor {
            if (failClear()) shouldFailCommit = true
            delegate.clear()
            return this
        }

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null && failPutKey(key)) shouldFailCommit = true
            delegate.putString(key, value)
            return this
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            if (key != null && failPutKey(key)) shouldFailCommit = true
            delegate.putBoolean(key, value)
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null && failRemoveKey(key)) shouldFailCommit = true
            delegate.remove(key)
            return this
        }

        override fun commit(): Boolean {
            if (shouldFailCommit) return false
            return delegate.commit()
        }
    }

    private class FakeCipher(
        var resetResult: KeyRecoveryResult = KeyRecoveryResult.Ready,
        var failDecryptWith: StorageError? = null,
    ) : BirthProfileCipher {
        val resetCalls = AtomicInteger(0)

        override fun encrypt(plaintext: String): CipherOutcome<String> =
            CipherOutcome.Success("enc:$plaintext")

        override fun decrypt(ciphertext: String): CipherOutcome<String> {
            failDecryptWith?.let {
                return when (it) {
                    StorageError.KEY_INVALIDATED -> CipherOutcome.KeyPermanentlyInvalidated
                    StorageError.ENCRYPTION_UNAVAILABLE -> CipherOutcome.KeystoreTemporarilyUnavailable
                    else -> CipherOutcome.AuthOrDecryptionFailed
                }
            }
            return if (ciphertext.startsWith("enc:")) {
                CipherOutcome.Success(ciphertext.removePrefix("enc:"))
            } else {
                CipherOutcome.MalformedCiphertext
            }
        }

        override fun resetKeyAndVerify(): KeyRecoveryResult {
            resetCalls.incrementAndGet()
            return resetResult
        }
    }

    private fun testProfile(
        id: String = "p_test",
        date: LocalDate = LocalDate.of(1992, 8, 21),
        time: LocalTime? = LocalTime.of(8, 45),
        accuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
        uncertaintyMinutes: Int? = null,
        lat: Double = 17.385,
        lon: Double = 78.4867,
        tz: String = "Asia/Kolkata",
        country: String = "India",
        radiusKm: Double? = null,
        updatedAtMs: Long = 1000L,
    ) = BirthProfile(
        id = id,
        displayName = "Test Native",
        birthDate = date,
        birthTime = time,
        birthTimeAccuracy = accuracy,
        uncertaintyMinutes = uncertaintyMinutes,
        birthplace = SelectedBirthplace(
            name = "Hyderabad",
            country = country,
            latitude = lat,
            longitude = lon,
            timeZoneId = tz,
            precision = CoordinatePrecision.CITY_CENTROID,
            isManual = false,
            uncertaintyRadiusKm = radiusKm,
        ),
        createdAtMs = 1000L,
        updatedAtMs = updatedAtMs,
    )

    // ==================== Part A1: Keystore Recovery Hardening ====================

    @Test
    fun markerPersistFailureAbortsWithoutMutatingKeystore() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backing = ctx.getSharedPreferences("test_5b2e_marker_fail", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val seedCipher = FakeCipher()
        val seedRepo = BirthProfilesRepository(backing, seedCipher)
        assertTrue(seedRepo.upsertProfile(testProfile("seed")) is SaveBirthProfileResult.Saved)

        val lockedCipher = FakeCipher(failDecryptWith = StorageError.KEY_INVALIDATED)
        val faultPrefs = FaultInjectingSharedPreferences(
            delegate = backing,
            failPutKey = { it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_RESET || it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_REASON },
        )
        val repo = BirthProfilesRepository(faultPrefs, lockedCipher)
        assertTrue(repo.state.value.hasLockedEncryptedData)

        val res = repo.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue("Expected MarkerPersistFailed, got $res", res is ResetStorageResult.MarkerPersistFailed)
        assertEquals("Keystore must NOT be mutated if marker persistence failed", 0, lockedCipher.resetCalls.get())
        assertTrue(repo.state.value.hasLockedEncryptedData)
        assertEquals(StorageError.PERSISTENCE_FAILED, repo.state.value.storageError)
    }

    @Test
    fun prefsClearFailurePreservesLockAndKey() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backing = ctx.getSharedPreferences("test_5b2e_clear_fail", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val seedRepo = BirthProfilesRepository(backing, FakeCipher())
        assertTrue(seedRepo.upsertProfile(testProfile("seed")) is SaveBirthProfileResult.Saved)

        val lockedCipher = FakeCipher(failDecryptWith = StorageError.KEY_INVALIDATED)
        val faultPrefs = FaultInjectingSharedPreferences(backing, failClear = { true })
        val repo = BirthProfilesRepository(faultPrefs, lockedCipher)
        val res = repo.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(res is ResetStorageResult.PrefsClearFailed)
        assertEquals(0, lockedCipher.resetCalls.get())
        assertTrue(repo.state.value.hasLockedEncryptedData)
    }

    @Test
    fun aliasDeleteAndKeyRecreationFailuresStayLockedAcrossRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backing = ctx.getSharedPreferences("test_5b2e_partial_key_fail", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val seedRepo = BirthProfilesRepository(backing, FakeCipher())
        assertTrue(seedRepo.upsertProfile(testProfile("seed")) is SaveBirthProfileResult.Saved)

        // Alias delete failure
        val deleteFailCipher = FakeCipher(
            resetResult = KeyRecoveryResult.AliasDeleteFailed("busy"),
            failDecryptWith = StorageError.KEY_INVALIDATED,
        )
        val repo1 = BirthProfilesRepository(backing, deleteFailCipher)
        val r1 = repo1.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(r1 is ResetStorageResult.PartialKeyFailure)
        assertEquals(StorageError.KEY_RESET_FAILED, repo1.state.value.storageError)

        // Simulated restart with still-broken cipher
        val repoAfterReboot1 = BirthProfilesRepository(backing, deleteFailCipher)
        assertTrue(repoAfterReboot1.state.value.hasLockedEncryptedData)

        // Key recreation failure
        val recreateFailCipher = FakeCipher(
            resetResult = KeyRecoveryResult.KeyRecreationFailed("tee"),
            failDecryptWith = StorageError.KEY_INVALIDATED,
        )
        val repo2 = BirthProfilesRepository(backing, recreateFailCipher)
        val r2 = repo2.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(r2 is ResetStorageResult.PartialKeyFailure)
        assertEquals(StorageError.KEY_RECREATION_FAILED, repo2.state.value.storageError)

        // Full recovery with healthy cipher + persistence across restart
        val healthyCipher = FakeCipher(resetResult = KeyRecoveryResult.Ready)
        val repoRecovered = BirthProfilesRepository(backing, healthyCipher)
        val r3 = repoRecovered.resetLockedStorageDetailed(userConfirmed = true)
        assertEquals(ResetStorageResult.Recovered, r3)
        assertFalse(repoRecovered.state.value.hasLockedEncryptedData)
        assertTrue(repoRecovered.upsertProfile(testProfile("after_recovery")) is SaveBirthProfileResult.Saved)

        val repoRestarted = BirthProfilesRepository(backing, healthyCipher)
        assertEquals(1, repoRestarted.state.value.profiles.size)
        assertEquals("after_recovery", repoRestarted.state.value.profiles.first().id)
    }

    @Test
    fun markerCleanupFailureAfterKeyReadyDoesNotReportSuccess() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backing = ctx.getSharedPreferences("test_5b2e_cleanup_fail", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val seedRepo = BirthProfilesRepository(backing, FakeCipher())
        assertTrue(seedRepo.upsertProfile(testProfile("seed")) is SaveBirthProfileResult.Saved)

        val lockedCipher = FakeCipher(
            resetResult = KeyRecoveryResult.Ready,
            failDecryptWith = StorageError.KEY_INVALIDATED,
        )
        val faultPrefs = FaultInjectingSharedPreferences(
            delegate = backing,
            failRemoveKey = { it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_RESET || it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_REASON },
        )
        val repo = BirthProfilesRepository(faultPrefs, lockedCipher)
        val res = repo.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue("Must not report Recovered when marker cleanup fails, got $res", res is ResetStorageResult.MarkerPersistFailed)
        assertTrue(repo.state.value.hasLockedEncryptedData)
    }

    @Test
    fun nonKeyResetMarkerCleanupFailureReturnsMarkerPersistFailed() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backing = ctx.getSharedPreferences("test_5b2e_nonkey_cleanup_fail", Context.MODE_PRIVATE)
        backing.edit().clear().commit()
        val faultPrefs = FaultInjectingSharedPreferences(
            delegate = backing,
            failRemoveKey = { it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_RESET || it == BirthProfilesRepository.KEY_PENDING_KEYSTORE_REASON },
        )
        val repo = BirthProfilesRepository(faultPrefs, FakeCipher())
        val res = repo.resetLockedStorageDetailed(userConfirmed = true)
        assertTrue(res is ResetStorageResult.MarkerPersistFailed)
        assertTrue(repo.state.value.hasLockedEncryptedData)
    }

    // ==================== Part A2: Birthplace Radius & Full-Graha D9 Uncertainty ====================

    @Test
    fun birthplaceCentroidRadiiAndKmScalingAreConsistent() {
        val vizag = BirthplaceCatalog.entries.first { it.recordId == "Q200016" }
        val delhi = BirthplaceCatalog.entries.first { it.recordId == "Q1353" }
        assertEquals(8.0, vizag.uncertaintyRadiusKm!!, 1e-6)
        assertEquals(17.0, delhi.uncertaintyRadiusKm!!, 1e-6)

        val eqDeg = BirthplaceInputValidator.coordinateOffsetDeg(0.0, 111.32)
        assertEquals(1.0, eqDeg.second, 0.02)
        val highLatDeg = BirthplaceInputValidator.coordinateOffsetDeg(60.0, 111.32)
        assertTrue("Longitude degree span must expand at 60° latitude", highLatDeg.second > eqDeg.second * 1.8)
    }

    @Test
    fun fullChartPopulatesAllNineGrahaD9StabilitiesAndMotionStatuses() {
        val engine = JanmaKundaliEngine(AstronomyEngineProvider)
        val res = engine.generate(testProfile(radiusKm = 12.5))
        assertTrue(res is JanmaKundaliResult.FullChart)
        val chart = (res as JanmaKundaliResult.FullChart).chart
        assertEquals(9, chart.uncertainty.d9PlanetStabilities.size)
        assertEquals(9, chart.uncertainty.d9PlanetMotionStatuses.size)
        assertEquals(GrahaMotionStatus.MEAN_RETROGRADE_NODE, chart.uncertainty.d9PlanetMotionStatuses[GrahaId.RAHU])
        assertEquals(GrahaMotionStatus.MEAN_RETROGRADE_NODE, chart.uncertainty.d9PlanetMotionStatuses[GrahaId.KETU])
        assertEquals(12.5, chart.uncertainty.birthplaceUncertaintyRadiusKm!!, 1e-6)
    }

    // ==================== Parts B–C: Independent Vimshottari Fixtures ====================

    @Test
    fun vimshottariSequenceSumsTo120Years() {
        assertEquals(9, VimshottariSequence.CYCLE.size)
        assertEquals(120, VimshottariSequence.CYCLE.sumOf { it.years })
    }

    @Test
    fun all27NakshatrasAnd28ProfilesMatchIndependentPythonFixtures() {
        val jsonText = javaClass.classLoader!!
            .getResourceAsStream("astrology/phase5b2e_reference_fixtures.json")!!
            .bufferedReader().readText()
        val root = JSONObject(jsonText)

        // 1. All 27 Nakshatra midpoints
        val naks = root.getJSONArray("nakshatraMidpoints")
        assertEquals(27, naks.length())
        for (i in 0 until naks.length()) {
            val item = naks.getJSONObject(i)
            val bal = VimshottariDashaCalculator.computeBirthBalance(
                birthUtc = Instant.parse("2000-01-01T00:00:00Z"),
                moonSiderealDeg = item.getDouble("midpointDeg"),
            )
            assertEquals(item.getInt("number"), bal.birthNakshatra.number)
            assertEquals(item.getString("expectedLord"), bal.birthNakshatraLord.name)
            assertEquals(item.getInt("expectedYears"), bal.fullMahadashaYears)
        }

        // 2. All 28 synthetic profiles across all 3 conventions
        val profiles = root.getJSONArray("profiles")
        assertTrue(profiles.length() >= 25)
        for (i in 0 until profiles.length()) {
            val p = profiles.getJSONObject(i)
            val id = p.getString("id")
            val birthUtc = Instant.parse(p.getString("birthIsoUtc"))
            val moonDeg = p.getDouble("moonSiderealDeg")
            val conv = DashaYearConvention.valueOf(p.getString("yearConvention"))

            val timeline = VimshottariDashaCalculator.buildTimeline(
                profileId = id,
                birthUtc = birthUtc,
                moonSiderealDeg = moonDeg,
                referenceInstantUtc = birthUtc.plusSeconds(86_400L * 365 * 20),
                displayTimeZoneId = p.getString("displayTimeZoneId"),
                yearConvention = conv,
            )

            assertEquals("$id nakshatra", p.getInt("expectedNakshatraNumber"), timeline.balance.birthNakshatra.number)
            assertEquals("$id lord", p.getString("expectedStartingLord"), timeline.balance.birthNakshatraLord.name)
            assertEquals("$id elapsedSec", p.getLong("elapsedSeconds"), timeline.balance.elapsedDurationSeconds)
            assertEquals("$id remainingSec", p.getLong("remainingSeconds"), timeline.balance.remainingDurationSeconds)
            assertEquals("$id theoStart", p.getLong("theoreticalFullStartSec"), timeline.balance.theoreticalFullStartUtc.epochSecond)
            assertEquals("$id firstEnd", p.getLong("firstMahadashaEndSec"), timeline.balance.firstMahadashaEndUtc.epochSecond)

            // Exact 120-year coverage with zero gaps or overlaps
            val totalSec = timeline.mahadashas.sumOf { it.effectiveDurationSeconds }
            assertEquals("$id total 120y sec", p.getLong("expectedTotalTimelineSeconds"), totalSec)
            for (j in 1 until timeline.mahadashas.size) {
                assertEquals(
                    "$id contiguous [$j]",
                    timeline.mahadashas[j - 1].endUtc,
                    timeline.mahadashas[j].startUtc,
                )
            }

            // Mahadashas match independent Python list
            val refMahas = p.getJSONArray("mahadashas")
            assertEquals("$id maha count", refMahas.length(), timeline.mahadashas.size)
            for (j in 0 until refMahas.length()) {
                val rm = refMahas.getJSONObject(j)
                val km = timeline.mahadashas[j]
                assertEquals("$id m[$j] lord", rm.getString("lord"), km.lord.name)
                assertEquals("$id m[$j] start", rm.getLong("startSec"), km.startUtc.epochSecond)
                assertEquals("$id m[$j] end", rm.getLong("endSec"), km.endUtc.epochSecond)
                assertEquals("$id m[$j] theoStart", rm.getLong("theoreticalFullStartSec"), km.theoreticalFullStartUtc.epochSecond)
                assertEquals("$id m[$j] partial", rm.getBoolean("isPartialBirthPeriod"), km.isPartialBirthPeriod)
            }

            // Nested Antardasha & Pratyantardasha exact match (no restart at birth!)
            val refAntars = p.getJSONArray("birthMahadashaAntardashas")
            if (refAntars.length() > 0) {
                val kAntars = VimshottariDashaCalculator.antardashasFor(
                    mahadasha = timeline.mahadashas.first(),
                    birthUtc = birthUtc,
                    referenceInstantUtc = timeline.referenceInstantUtc,
                    yearConvention = conv,
                )
                assertEquals("$id antar count", refAntars.length(), kAntars.size)
                for (j in 0 until refAntars.length()) {
                    val ra = refAntars.getJSONObject(j)
                    val ka = kAntars[j]
                    assertEquals("$id a[$j] lord", ra.getString("lord"), ka.lord.name)
                    assertEquals("$id a[$j] start", ra.getLong("startSec"), ka.startUtc.epochSecond)
                    assertEquals("$id a[$j] end", ra.getLong("endSec"), ka.endUtc.epochSecond)
                    assertEquals("$id a[$j] theoStart", ra.getLong("theoreticalFullStartSec"), ka.theoreticalFullStartUtc.epochSecond)
                    assertEquals("$id a[$j] partial", ra.getBoolean("isPartialBirthPeriod"), ka.isPartialBirthPeriod)
                }

                val refPrats = p.getJSONArray("birthAntardashaPratyantardashas")
                if (refPrats.length() > 0) {
                    val kPrats = VimshottariDashaCalculator.pratyantardashasFor(
                        antardasha = kAntars.first(),
                        birthUtc = birthUtc,
                        referenceInstantUtc = timeline.referenceInstantUtc,
                        yearConvention = conv,
                    )
                    assertEquals("$id prat count", refPrats.length(), kPrats.size)
                    for (j in 0 until refPrats.length()) {
                        val rp = refPrats.getJSONObject(j)
                        val kp = kPrats[j]
                        assertEquals("$id p[$j] lord", rp.getString("lord"), kp.lord.name)
                        assertEquals("$id p[$j] start", rp.getLong("startSec"), kp.startUtc.epochSecond)
                        assertEquals("$id p[$j] end", rp.getLong("endSec"), kp.endUtc.epochSecond)
                        assertEquals("$id p[$j] theoStart", rp.getLong("theoreticalFullStartSec"), kp.theoreticalFullStartUtc.epochSecond)
                    }
                }
            }
        }
    }

    @Test
    fun fullPostBirthMahadashaNestedChildrenSumExactlyToParent() {
        val birthUtc = Instant.parse("1995-03-14T09:20:00Z")
        val timeline = VimshottariDashaCalculator.buildTimeline(
            profileId = "nested_sum",
            birthUtc = birthUtc,
            moonSiderealDeg = 86.0,
            referenceInstantUtc = Instant.parse("2025-01-01T00:00:00Z"),
            displayTimeZoneId = "Asia/Kolkata",
            yearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
        )
        val fullMaha = timeline.mahadashas[1]
        assertFalse(fullMaha.isPartialBirthPeriod)
        val antars = VimshottariDashaCalculator.antardashasFor(fullMaha, birthUtc, timeline.referenceInstantUtc)
        assertEquals(9, antars.size)
        assertEquals(fullMaha.effectiveDurationSeconds, antars.sumOf { it.effectiveDurationSeconds })

        for (a in antars) {
            val prats = VimshottariDashaCalculator.pratyantardashasFor(a, birthUtc, timeline.referenceInstantUtc)
            assertEquals(9, prats.size)
            assertEquals(a.effectiveDurationSeconds, prats.sumOf { it.effectiveDurationSeconds })
        }
    }

    @Test
    fun distinctYearConventionsNeverProduceIdenticalEndDates() {
        val birthUtc = Instant.parse("1990-01-15T06:00:00Z")
        val julian = VimshottariDashaCalculator.buildTimeline("c1", birthUtc, 10.0, birthUtc, "UTC", DashaYearConvention.MEAN_JULIAN_365_25)
        val savana = VimshottariDashaCalculator.buildTimeline("c1", birthUtc, 10.0, birthUtc, "UTC", DashaYearConvention.SAVANA_360)
        val tropical = VimshottariDashaCalculator.buildTimeline("c1", birthUtc, 10.0, birthUtc, "UTC", DashaYearConvention.MEAN_TROPICAL_365_2422)
        assertTrue(julian.mahadashas.last().endUtc != savana.mahadashas.last().endUtc)
        assertTrue(julian.mahadashas.last().endUtc != tropical.mahadashas.last().endUtc)
        assertTrue(savana.mahadashas.last().endUtc.isBefore(tropical.mahadashas.last().endUtc))
    }

    // ==================== Part D: Dasha Uncertainty ====================

    @Test
    fun approximateBirthTimeAcrossNakshatraBoundaryFlagsMultipleCandidateLords() {
        // Find an actual Moon Nakshatra crossing in Jan 2024
        val start = Instant.parse("2024-01-10T00:00:00Z")
        var crossing: Instant? = null
        var prevNak = -1
        for (h in 0..48) {
            val t = start.plusSeconds(h * 3600L)
            val snap = AstronomyEngineProvider.computeSnapshot(t)
            val moonSid = LahiriAyanamsaCalculator.tropicalToSidereal(
                snap.positions.getValue(EphemerisBody.MOON).tropicalLongitudeDeg,
                LahiriAyanamsaCalculator.calculateDegrees(snap.julianDayTt),
            )
            val nak = (moonSid / (40.0 / 3.0)).toInt() + 1
            if (prevNak != -1 && nak != prevNak) {
                crossing = t
                break
            }
            prevNak = nak
        }
        assertNotNull("Expected a Moon Nakshatra crossing within 48h", crossing)
        val local = crossing!!.atZone(java.time.ZoneId.of("UTC"))
        val profile = testProfile(
            id = "approx_cross",
            date = local.toLocalDate(),
            time = local.toLocalTime().withSecond(0).withNano(0),
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 120,
            tz = "UTC",
            country = "United Kingdom",
            lat = 51.5074,
            lon = -0.1278,
        )
        val res = DashaUncertaintyEvaluator().evaluate(profile, crossing.plusSeconds(86_400L * 365))
        assertTrue(res is VimshottariDashaResult.Computed)
        val comp = res as VimshottariDashaResult.Computed
        assertTrue("Expected >1 candidate starting lords", comp.uncertainty.candidateStartingLords.size > 1)
        assertTrue(comp.uncertainty.mahadashaRanges.isEmpty())
        assertTrue(comp.timeline.mahadashas.all { it.isUncertain })
    }

    @Test
    fun approximateBirthTimeWithinSingleNakshatraProducesDateRanges() {
        val profile = testProfile(
            id = "approx_stable",
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 30,
        )
        val res = DashaUncertaintyEvaluator().evaluate(profile, Instant.parse("2025-01-01T00:00:00Z"))
        assertTrue(res is VimshottariDashaResult.Computed)
        val comp = res as VimshottariDashaResult.Computed
        if (comp.uncertainty.candidateStartingLords.size == 1) {
            assertTrue(comp.uncertainty.mahadashaRanges.isNotEmpty())
            assertTrue(comp.uncertainty.mahadashaRanges.all { !it.latestStartUtc.isBefore(it.earliestStartUtc) })
        }
        assertTrue(comp.timeline.mahadashas.all { it.isUncertain })
    }

    @Test
    fun unknownBirthTimeWithholdsDatesAndBlocksPre1906India() {
        val unknown = testProfile(id = "unk", time = null, accuracy = BirthTimeAccuracy.UNKNOWN)
        val res = DashaUncertaintyEvaluator().evaluate(unknown)
        assertTrue(res is VimshottariDashaResult.UnknownTimeSummary)
        val sum = res as VimshottariDashaResult.UnknownTimeSummary
        assertTrue(sum.uncertainty.warningsEn.any { it.contains("No noon or midnight") })

        val pre1906 = testProfile(id = "old", date = LocalDate.of(1900, 5, 1), time = null, accuracy = BirthTimeAccuracy.UNKNOWN)
        val blocked = DashaUncertaintyEvaluator().evaluate(pre1906)
        assertTrue(blocked is VimshottariDashaResult.Blocked)
    }

    // ==================== Part E: Gochara Transits & Saturn Classification ====================

    @Test
    fun wholeSignHouseSeparationAndSaturnClassificationsAreHonestAndNeutral() {
        assertEquals(1, PlanetaryTransitEngine.wholeSignHouse(3, 3))
        assertEquals(12, PlanetaryTransitEngine.wholeSignHouse(2, 3))
        assertEquals(2, PlanetaryTransitEngine.wholeSignHouse(4, 3))

        assertEquals(SaturnTransitClassification.SADE_SATI_PHASE_1, PlanetaryTransitEngine.classifySaturnTransit(5, 4))
        assertEquals(SaturnTransitClassification.SADE_SATI_PHASE_2, PlanetaryTransitEngine.classifySaturnTransit(5, 5))
        assertEquals(SaturnTransitClassification.SADE_SATI_PHASE_3, PlanetaryTransitEngine.classifySaturnTransit(5, 6))
        assertEquals(SaturnTransitClassification.ARDHA_ASHTAMA_SHANI, PlanetaryTransitEngine.classifySaturnTransit(5, 8))
        assertEquals(SaturnTransitClassification.ASHTAMA_SHANI, PlanetaryTransitEngine.classifySaturnTransit(5, 0))
        assertEquals(SaturnTransitClassification.NONE, PlanetaryTransitEngine.classifySaturnTransit(5, 1))

        val forbidden = listOf("death", "disaster", "ruin", "curse", "bankrupt", "divorce")
        for (sc in SaturnTransitClassification.entries) {
            val lower = sc.descriptionEn.lowercase()
            for (word in forbidden) {
                assertFalse("Forbidden predictive term '$word' in ${sc.name}", lower.contains(word))
            }
            if (lower.contains("guaranteed")) {
                assertTrue("Only negated disclaimer allowed in ${sc.name}", lower.contains("no guaranteed"))
            }
        }
    }

    @Test
    fun generalTransitSnapshotWithholdsPersonalizedHousesWhenNoNatalChart() {
        val snap = PlanetaryTransitEngine(AstronomyEngineProvider).computeSnapshot(
            referenceInstantUtc = Instant.parse("2025-03-15T12:00:00Z"),
            displayTimeZoneId = "Asia/Kolkata",
            natalChart = null,
        )
        assertEquals(9, snap.grahas.size)
        assertFalse(snap.hasPersonalizedMoonMapping)
        assertFalse(snap.hasPersonalizedLagnaMapping)
        assertNull(snap.saturnClassification)
        assertTrue(snap.grahas.all { it.houseFromMoon == null && it.houseFromLagna == null })
    }

    @Test
    fun transitSnapshotSeparatesMoonAndLagnaHousesForValidNatalChart() {
        val chartRes = JanmaKundaliEngine(AstronomyEngineProvider).generate(testProfile())
        assertTrue(chartRes is JanmaKundaliResult.FullChart)
        val chart = (chartRes as JanmaKundaliResult.FullChart).chart
        val snap = PlanetaryTransitEngine(AstronomyEngineProvider).computeSnapshot(
            referenceInstantUtc = Instant.parse("2025-03-15T12:00:00Z"),
            displayTimeZoneId = "Asia/Kolkata",
            natalChart = chart,
        )
        assertTrue(snap.hasPersonalizedMoonMapping)
        assertTrue(snap.hasPersonalizedLagnaMapping)
        assertNotNull(snap.saturnClassification)
        assertTrue(snap.grahas.all { it.houseFromMoon in 1..12 && it.houseFromLagna in 1..12 })
    }

    @Test
    fun transitEventSearchBoundsCancellationAndMercuryRetrogradeStations() {
        val engine = PlanetaryTransitEngine(AstronomyEngineProvider)
        val start = Instant.parse("2025-03-01T00:00:00Z")

        // Bounds check
        assertTrue(engine.searchEvents(start, start) is TransitEventSearchResult.UnsupportedRange)
        assertTrue(engine.searchEvents(start, start.plusSeconds(731L * 86_400L)) is TransitEventSearchResult.UnsupportedRange)

        // Cooperative cancellation check
        var checks = 0
        val cancelled = engine.searchEvents(
            start,
            start.plusSeconds(30L * 86_400L),
            isCancelled = { ++checks > 2 },
        )
        assertTrue(cancelled is TransitEventSearchResult.Cancelled)

        // Real Mercury retrograde window (Mar–Apr 2025)
        val completed = engine.searchEvents(
            start,
            Instant.parse("2025-04-30T00:00:00Z"),
            includeMoonNakshatra = false,
        )
        assertTrue(completed is TransitEventSearchResult.Completed)
        val events = (completed as TransitEventSearchResult.Completed).events
        assertTrue(events.any { it.grahaId == GrahaId.MERCURY && it.eventType == TransitEventType.STATION_RETROGRADE })
        assertTrue(events.any { it.grahaId == GrahaId.MERCURY && it.eventType == TransitEventType.STATION_DIRECT })
    }

    @Test
    fun conventionVersionConstantsMatchPhase5B2E() {
        assertEquals("5b2e-v1", KundaliMethodInfo.CONVENTION_VERSION)
        val dState = DashaUiState.Loaded(
            result = VimshottariDashaResult.Blocked(
                com.example.astrology.birthprofile.CalculationReadiness.InvalidBirthplace("test", "test"),
            ),
            profileId = "p",
            profileUpdatedAtMs = 1L,
            yearConvention = DashaYearConvention.MEAN_JULIAN_365_25,
            referenceDateEpochDay = 20000L,
        )
        assertEquals("5b2f-vimshottari-v1", dState.conventionVersion)
        assertTrue(dState.conventionVersion != "5b2e-vimshottari-v1")
        val tState = TransitUiState.Loaded(
            snapshot = TransitSnapshot(
                referenceInstantUtc = Instant.parse("2025-01-01T00:00:00Z"),
                displayTimeZoneId = "UTC",
                ayanamsaDeg = 24.2,
                grahas = emptyList(),
                hasPersonalizedMoonMapping = false,
                hasPersonalizedLagnaMapping = false,
                saturnClassification = null,
                mappingNoteEn = "",
                mappingNoteTe = "",
            ),
            profileId = null,
            profileUpdatedAtMs = null,
            referenceDateEpochDay = 20000L,
        )
        assertEquals("5b2f-transit-v1", tState.conventionVersion)
        assertTrue(tState.conventionVersion != "5b2e-transit-v1")
    }
}
