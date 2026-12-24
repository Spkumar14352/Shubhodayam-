package com.example.astrology

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.BirthplaceInputValidator
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.ManualBirthplaceValidation
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfilesRepository
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CalculationReadiness
import com.example.astrology.birthprofile.SaveBirthProfileResult
import com.example.astrology.birthprofile.StorageError
import com.example.data.model.CityData
import com.example.data.repository.AccountDeletionRepository
import com.example.data.repository.SessionCipher
import com.example.data.repository.UserPreferencesRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * PHASE 5B.2-B AUTOMATED QA SUITE:
 * Birth Profile Management, Birthplace Intelligence, Historical Timezones,
 * Calculation Readiness, Authenticated Encryption, Backup Exclusions & Deletion Integration.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2BBirthProfileTest {

    /** Real AES-256-GCM test cipher (fresh random 12-byte IV per write) matching Android Keystore format. */
    private class TestAesGcmCipher(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
    ) : SessionCipher {
        private val rng = SecureRandom()

        override fun encrypt(plaintext: String): String {
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val out = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            return "v1:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(out, Base64.NO_WRAP)}"
        }

        override fun decrypt(ciphertext: String): String? {
            return try {
                val parts = ciphertext.split(":")
                if (parts.size != 3 || parts[0] != "v1") return null
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val enc = Base64.decode(parts[2], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(enc), StandardCharsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun testContext(): Context = ApplicationProvider.getApplicationContext()

    private fun freshPrefs(name: String = "test_birth_profiles_${System.nanoTime()}") =
        testContext().getSharedPreferences(name, Context.MODE_PRIVATE).apply { edit().clear().commit() }

    private fun ongole(): SelectedBirthplace =
        BirthplaceCatalog.getById("in_ap_ongole")!!.toSelectedBirthplace()

    private fun hyderabad(): SelectedBirthplace =
        BirthplaceCatalog.getById("in_ts_hyderabad")!!.toSelectedBirthplace()

    @Test
    fun birthplaceCatalog_containsAllRequiredApTsTownsAndValidCoordinates() {
        val requiredTowns = listOf(
            // Andhra Pradesh
            "Ongole", "Vijayawada", "Guntur", "Visakhapatnam", "Tirupati", "Nellore",
            "Kurnool", "Kadapa", "Rajamahendravaram", "Kakinada", "Srikakulam",
            "Vizianagaram", "Eluru", "Bapatla", "Chirala", "Markapur", "Addanki",
            // Telangana
            "Hyderabad", "Secunderabad", "Warangal", "Karimnagar", "Khammam",
            "Nizamabad", "Nalgonda", "Mahabubnagar", "Siddipet", "Adilabad", "Suryapet",
        )
        assertEquals(47, BirthplaceCatalog.entries.size)
        val names = BirthplaceCatalog.entries.map { it.nameEn }.toSet()
        for (town in requiredTowns) {
            assertTrue("Missing required birthplace: $town", town in names)
        }
        val ids = BirthplaceCatalog.entries.map { it.id }
        assertEquals("Catalog IDs must be unique", ids.size, ids.toSet().size)
        BirthplaceCatalog.entries.forEach { entry ->
            assertTrue(
                "Invalid coordinates for ${entry.nameEn}",
                BirthplaceInputValidator.isValidCoordinate(entry.latitude, entry.longitude),
            )
            assertTrue(
                "Invalid timezone for ${entry.nameEn}",
                BirthplaceInputValidator.isValidTimeZoneId(entry.timeZoneId),
            )
            assertTrue("Centroid must be flagged approximate: ${entry.nameEn}", entry.precision.isApproximateCentroid)
        }
    }

    @Test
    fun birthplaceSearch_supportsTeluguEnglishAliasesAndDistricts() {
        // Telugu exact & partial
        assertEquals("in_ap_ongole", BirthplaceCatalog.search("ఒంగోలు").first().id)
        assertEquals("in_ts_hyderabad", BirthplaceCatalog.search("హైదరాబాద్").first().id)
        assertEquals("in_ap_rajamahendravaram", BirthplaceCatalog.search("రాజమండ్రి").first().id)

        // Alternate spellings & aliases
        assertEquals("in_ap_rajamahendravaram", BirthplaceCatalog.search("Rajahmundry").first().id)
        assertEquals("in_ap_vijayawada", BirthplaceCatalog.search("Bezwada").first().id)
        assertEquals("in_ap_visakhapatnam", BirthplaceCatalog.search("Vizag").first().id)
        assertEquals("in_ap_kadapa", BirthplaceCatalog.search("Cuddapah").first().id)
        assertEquals("in_ts_nizamabad", BirthplaceCatalog.search("Indur").first().id)
        assertEquals("in_ts_mahabubnagar", BirthplaceCatalog.search("Palamuru").first().id)
        assertEquals("in_ap_markapur", BirthplaceCatalog.search("Markapuram").first().id)
        assertEquals("in_up_varanasi", BirthplaceCatalog.search("Kashi").first().id)

        // District search & state filtering
        val bapatlaDistrict = BirthplaceCatalog.search("Bapatla").map { it.nameEn }.toSet()
        assertTrue("Bapatla" in bapatlaDistrict && "Chirala" in bapatlaDistrict && "Addanki" in bapatlaDistrict)

        val prakasamDistrict = BirthplaceCatalog.search("Prakasam").map { it.nameEn }.toSet()
        assertTrue("Ongole" in prakasamDistrict && "Markapur" in prakasamDistrict)

        val tsOnly = BirthplaceCatalog.search("", stateFilter = "Telangana")
        assertTrue(tsOnly.all { it.stateEn == "Telangana" })
        assertTrue(tsOnly.size >= 11)
    }

    @Test
    fun manualBirthplaceValidation_rejectsInvalidAndAcceptsValid() {
        assertTrue(
            BirthplaceInputValidator.validateManualEntry("", latitudeText = "15.5", longitudeText = "80.0", timeZoneId = "Asia/Kolkata")
                is ManualBirthplaceValidation.Invalid,
        )
        assertTrue(
            BirthplaceInputValidator.validateManualEntry("BadLat", latitudeText = "91.0", longitudeText = "80.0", timeZoneId = "Asia/Kolkata")
                is ManualBirthplaceValidation.Invalid,
        )
        assertTrue(
            BirthplaceInputValidator.validateManualEntry("BadLon", latitudeText = "15.5", longitudeText = "-181.0", timeZoneId = "Asia/Kolkata")
                is ManualBirthplaceValidation.Invalid,
        )
        assertTrue(
            BirthplaceInputValidator.validateManualEntry("NaN", latitudeText = "NaN", longitudeText = "80.0", timeZoneId = "Asia/Kolkata")
                is ManualBirthplaceValidation.Invalid,
        )
        assertTrue(
            BirthplaceInputValidator.validateManualEntry("BadTz", latitudeText = "15.5", longitudeText = "80.0", timeZoneId = "Invalid/Zone")
                is ManualBirthplaceValidation.Invalid,
        )

        val valid = BirthplaceInputValidator.validateManualEntry(
            name = "Custom Village",
            district = "Prakasam",
            state = "Andhra Pradesh",
            country = "India",
            latitudeText = "15.6123",
            longitudeText = "79.8876",
            timeZoneId = "Asia/Kolkata",
        )
        assertTrue(valid is ManualBirthplaceValidation.Valid)
        val bp = (valid as ManualBirthplaceValidation.Valid).birthplace
        assertTrue(bp.isManual)
        assertEquals(CoordinatePrecision.MANUAL_USER_ENTRY, bp.precision)
    }

    @Test
    fun readinessValidator_coversAllSevenStatesAndTimeEdgeCases() {
        val validator = BirthChartReadinessValidator(todayProvider = { LocalDate.of(2026, 12, 24) })

        // 1. Ready (exact + leap day)
        val leapReady = validator.evaluate(
            BirthProfile(
                id = "p1",
                displayName = "Leap",
                birthDate = LocalDate.of(2024, 2, 29),
                birthTime = LocalTime.of(6, 30),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = ongole(),
            ),
        )
        assertTrue(leapReady is CalculationReadiness.Ready)
        assertEquals(Instant.parse("2024-02-29T01:00:00Z"), (leapReady as CalculationReadiness.Ready).input.utcInstant)
        assertTrue(leapReady.isReadyForExactCalculations)

        // 2. Approximate birth time
        val approx = validator.evaluate(
            BirthProfile(
                id = "p2",
                displayName = "Approx",
                birthDate = LocalDate.of(1995, 5, 10),
                birthTime = LocalTime.of(14, 15),
                birthTimeAccuracy = BirthTimeAccuracy.APPROXIMATE,
                uncertaintyMinutes = 45,
                birthplace = hyderabad(),
            ),
        )
        assertTrue(approx is CalculationReadiness.ApproximateBirthTime)
        assertEquals(45, (approx as CalculationReadiness.ApproximateBirthTime).uncertaintyMinutes)
        assertFalse(approx.isReadyForExactCalculations)

        // 3. Unknown birth time — never fabricated
        val unknown = validator.evaluate(
            BirthProfile(
                id = "p3",
                displayName = "Unknown",
                birthDate = LocalDate.of(1990, 1, 1),
                birthTime = LocalTime.of(12, 0), // Even if caller passes 12:00, UNKNOWN must ignore it!
                birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
                birthplace = ongole(),
            ),
        )
        assertTrue(unknown is CalculationReadiness.BirthTimeUnknown)
        assertNull(unknown.inputOrNull)

        // 4. Invalid birthplace
        val badPlace = validator.evaluate(
            BirthProfile(
                id = "p4",
                displayName = "BadPlace",
                birthDate = LocalDate.of(1995, 1, 1),
                birthTime = LocalTime.of(9, 0),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = SelectedBirthplace(name = "Bad", latitude = 120.0, longitude = 80.0, timeZoneId = "Asia/Kolkata"),
            ),
        )
        assertTrue(badPlace is CalculationReadiness.InvalidBirthplace)

        // 5a. Ambiguous DST fall-back (America/New_York 2024-11-03 01:30)
        val nyc = SelectedBirthplace(name = "New York", country = "USA", latitude = 40.7128, longitude = -74.0060, timeZoneId = "America/New_York", isManual = true)
        val ambiguous = validator.evaluate(
            BirthProfile(
                id = "p5a",
                displayName = "NycAmb",
                birthDate = LocalDate.of(2024, 11, 3),
                birthTime = LocalTime.of(1, 30),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = nyc,
            ),
        )
        assertTrue(ambiguous is CalculationReadiness.UnresolvedTimeZone && ambiguous.isAmbiguous)

        // Explicitly resolved DST fall-back becomes Ready!
        val disambiguated = validator.evaluate(
            BirthProfile(
                id = "p5b",
                displayName = "NycResolved",
                birthDate = LocalDate.of(2024, 11, 3),
                birthTime = LocalTime.of(1, 30),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = nyc,
                explicitUtcOffsetSeconds = ZoneOffset.ofHours(-5).totalSeconds,
            ),
        )
        assertTrue(disambiguated is CalculationReadiness.Ready)
        assertEquals(Instant.parse("2024-11-03T06:30:00Z"), (disambiguated as CalculationReadiness.Ready).input.utcInstant)

        // 5b. Invalid DST spring-forward gap (America/New_York 2024-03-10 02:30)
        val gap = validator.evaluate(
            BirthProfile(
                id = "p5c",
                displayName = "NycGap",
                birthDate = LocalDate.of(2024, 3, 10),
                birthTime = LocalTime.of(2, 30),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = nyc,
            ),
        )
        assertTrue(gap is CalculationReadiness.UnresolvedTimeZone && gap.isGap)

        // 6. Historical verification required (pre-1906 India)
        val pre1906 = validator.evaluate(
            BirthProfile(
                id = "p6",
                displayName = "Pre1906",
                birthDate = LocalDate.of(1900, 6, 15),
                birthTime = LocalTime.of(10, 0),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = hyderabad(),
            ),
        )
        assertTrue(pre1906 is CalculationReadiness.HistoricalVerificationRequired)

        // Historical 1943 India War Time (+06:30) resolves to exact UTC offset
        val warTime = validator.evaluate(
            BirthProfile(
                id = "p6b",
                displayName = "WarTime",
                birthDate = LocalDate.of(1943, 8, 15),
                birthTime = LocalTime.of(12, 0),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = hyderabad(),
            ),
        )
        assertTrue(warTime is CalculationReadiness.Ready)
        assertEquals(6 * 3600 + 30 * 60, (warTime as CalculationReadiness.Ready).input.appliedOffsetSeconds)

        // 7. Unsupported future date & out-of-range past date
        val future = validator.evaluate(
            BirthProfile(
                id = "p7a",
                displayName = "Future",
                birthDate = LocalDate.of(2027, 1, 1),
                birthTime = LocalTime.of(8, 0),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = ongole(),
            ),
        )
        assertTrue(future is CalculationReadiness.UnsupportedCalculationDate)

        val tooOld = validator.evaluate(
            BirthProfile(
                id = "p7b",
                displayName = "TooOld",
                birthDate = LocalDate.of(1750, 1, 1),
                birthTime = LocalTime.of(8, 0),
                birthTimeAccuracy = BirthTimeAccuracy.EXACT,
                birthplace = ongole(),
            ),
        )
        assertTrue(tooOld is CalculationReadiness.UnsupportedCalculationDate)
    }

    @Test
    fun repository_encryptsCrudPersistsMultiProfilesAndIsolatesUnlinking() {
        val prefs = freshPrefs()
        val cipher = TestAesGcmCipher()
        val repo = BirthProfilesRepository(encryptedPrefs = prefs, cipher = cipher)

        val p1 = BirthProfile(
            id = "bp-1",
            displayName = "Sita Devi",
            relationship = "Self",
            linkedFamilyProfileId = "fam-101",
            birthDate = LocalDate.of(1992, 3, 14),
            birthTime = LocalTime.of(7, 25),
            birthTimeAccuracy = BirthTimeAccuracy.EXACT,
            birthplace = ongole(),
        )
        val p2 = BirthProfile(
            id = "bp-2",
            displayName = "Rama Rao",
            relationship = "Spouse",
            birthDate = LocalDate.of(1989, 11, 22),
            birthTime = null,
            birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
            birthplace = hyderabad(),
        )

        val save1 = repo.upsertProfile(p1)
        assertTrue(save1 is SaveBirthProfileResult.Saved)
        val firstBlob = prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null)
        assertNotNull(firstBlob)
        assertFalse("Plaintext name must not leak into storage", firstBlob!!.contains("Sita Devi"))
        assertFalse("Plaintext date must not leak into storage", firstBlob.contains("1992-03-14"))
        assertFalse("Plaintext birthplace must not leak into storage", firstBlob.contains("Ongole"))

        // Second write uses fresh IV so ciphertexts differ
        repo.upsertProfile(p2)
        val secondBlob = prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null)
        assertNotEquals(firstBlob, secondBlob)
        assertEquals("bp-1", repo.state.value.activeProfileId)

        // Switch active profile & simulate app restart
        assertTrue(repo.selectActiveProfile("bp-2"))
        val reloaded = BirthProfilesRepository(encryptedPrefs = prefs, cipher = cipher)
        assertEquals(2, reloaded.state.value.profiles.size)
        assertEquals("bp-2", reloaded.state.value.activeProfileId)
        assertNull(reloaded.state.value.activeProfile!!.effectiveBirthTime())

        // Edit profile
        reloaded.upsertProfile(p1.copy(displayName = "Sita Lakshmi"))
        assertEquals("Sita Lakshmi", reloaded.state.value.profiles.first { it.id == "bp-1" }.displayName)

        // Non-destructive family unlink leaves birth profile intact
        reloaded.unlinkFamilyProfile("fam-101")
        val afterUnlink = reloaded.state.value.profiles.first { it.id == "bp-1" }
        assertNull(afterUnlink.linkedFamilyProfileId)
        assertEquals("Sita Lakshmi", afterUnlink.displayName)

        // Individual delete & clear all
        assertTrue(reloaded.deleteProfile("bp-2"))
        assertEquals(1, reloaded.state.value.profiles.size)
        assertEquals("bp-1", reloaded.state.value.activeProfileId)

        reloaded.clearAllProfiles()
        assertTrue(reloaded.state.value.profiles.isEmpty())
        assertNull(reloaded.state.value.activeProfileId)
    }

    @Test
    fun repository_migratesLegacyV0EnvelopeAndRecoversFromCorruption() {
        val prefs = freshPrefs()
        val cipher = TestAesGcmCipher()

        // Seed a legacy v0 unversioned envelope
        val legacyJson = JSONObject()
            .put("activeProfileId", "legacy-1")
            .put(
                "profiles",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy-1")
                        .put("displayName", "Legacy User")
                        .put("birthDate", "1985-08-10")
                        .put("birthTime", "") // unknown time must stay unknown after migration!
                        .put(
                            "birthplace",
                            JSONObject()
                                .put("name", "Vijayawada")
                                .put("latitude", 16.5062)
                                .put("longitude", 80.6480)
                                .put("timeZoneId", "Asia/Kolkata"),
                        ),
                ),
            ).toString()
        prefs.edit().putString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, cipher.encrypt(legacyJson)).commit()

        val migrated = BirthProfilesRepository(encryptedPrefs = prefs, cipher = cipher)
        assertEquals(1, migrated.state.value.profiles.size)
        val p = migrated.state.value.profiles.first()
        assertEquals(BirthTimeAccuracy.UNKNOWN, p.birthTimeAccuracy)
        assertNull(p.effectiveBirthTime())
        assertEquals(BirthProfilesRepository.CURRENT_SCHEMA_VERSION, p.schemaVersion)

        // Phase 5B.2-C Part A1 hardening: corrupt/undecryptable ciphertext MUST be preserved on disk,
        // NEVER auto-deleted on load. Clearing requires explicit user authorization.
        val corruptPrefs = freshPrefs()
        corruptPrefs.edit().putString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, "v1:broken:ciphertext").commit()
        val recovered = BirthProfilesRepository(encryptedPrefs = corruptPrefs, cipher = cipher)
        assertTrue(recovered.state.value.profiles.isEmpty())
        assertTrue(recovered.state.value.hasLockedEncryptedData)
        assertFalse(recovered.state.value.recoveredFromCorruption)
        assertEquals(StorageError.DECRYPTION_AUTH_FAILED, recovered.state.value.storageError)
        assertEquals("v1:broken:ciphertext", corruptPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
        assertFalse(recovered.resetLockedStorage(userConfirmed = false))
        assertNotNull(corruptPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
        assertTrue(recovered.resetLockedStorage(userConfirmed = true))
        assertTrue(recovered.state.value.recoveredFromCorruption)
        assertFalse(recovered.state.value.hasLockedEncryptedData)
        assertNull(corruptPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))

        // Broken cipher refuses plaintext fallback write
        val brokenCipher = object : SessionCipher {
            override fun encrypt(plaintext: String): String? = null
            override fun decrypt(ciphertext: String): String? = null
        }
        val lockedPrefs = freshPrefs()
        val lockedRepo = BirthProfilesRepository(encryptedPrefs = lockedPrefs, cipher = brokenCipher)
        val fail = lockedRepo.upsertProfile(
            BirthProfile(
                displayName = "NoPlaintext",
                birthDate = LocalDate.of(1995, 1, 1),
                birthTime = LocalTime.of(9, 0),
                birthplace = ongole(),
            ),
        )
        assertTrue(fail is SaveBirthProfileResult.Failed && fail.reason == StorageError.ENCRYPTION_UNAVAILABLE)
        assertNull(lockedPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
    }

    @Test
    fun backupExclusions_locationIsolation_andAccountDeletionCleanup() {
        // 1. Strict allowlist in backup_rules.xml & data_extraction_rules.xml excludes birth profiles
        val backupFile = listOf(File("src/main/res/xml/backup_rules.xml"), File("app/src/main/res/xml/backup_rules.xml")).first { it.exists() }
        val extractFile = listOf(File("src/main/res/xml/data_extraction_rules.xml"), File("app/src/main/res/xml/data_extraction_rules.xml")).first { it.exists() }
        val backupXml = backupFile.readText()
        val extractXml = extractFile.readText()
        assertFalse(backupXml.contains("<include domain=\"sharedpref\" path=\"shubhodaya_birth_profiles_enc"))
        assertFalse(extractXml.contains("<include domain=\"sharedpref\" path=\"shubhodaya_birth_profiles_enc"))
        assertTrue(backupXml.contains("shubhodaya_user_prefs.xml"))
        assertTrue(extractXml.contains("shubhodaya_user_prefs.xml"))

        // 2. Location isolation: creating/editing birth profile never modifies Panchangam or Temple city
        val ctx = testContext()
        val userPrefsRepo = UserPreferencesRepository(ctx)
        val visakhapatnam = CityData.getById("vzg")!!
        userPrefsRepo.setCity(visakhapatnam)
        val bpPrefs = ctx.getSharedPreferences(BirthProfilesRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val bpRepo = BirthProfilesRepository(encryptedPrefs = bpPrefs, cipher = TestAesGcmCipher())
        bpRepo.upsertProfile(
            BirthProfile(
                displayName = "Isolated",
                birthDate = LocalDate.of(1998, 7, 1),
                birthTime = LocalTime.of(5, 45),
                birthplace = ongole(),
            ),
        )
        assertEquals("vzg", userPrefsRepo.userPreferences.value.selectedCity.id)

        // 3. AccountDeletionRepository.clearAllLocalData wipes encrypted birth profiles & notifies listeners
        var listenerFired = false
        val unregister = AccountDeletionRepository.registerOnLocalDataCleared { listenerFired = true }
        try {
            assertNotNull(bpPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
            val cleanup = AccountDeletionRepository.clearAllLocalData(ctx)
            assertTrue(cleanup.failedPrefs.isEmpty())
            assertNull(bpPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
            assertEquals(cleanup.isComplete, listenerFired)
        } finally {
            unregister()
        }
    }
}
