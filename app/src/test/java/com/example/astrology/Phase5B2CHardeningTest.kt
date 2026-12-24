package com.example.astrology

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.astrology.birthplace.BirthplaceCatalog
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthProfileCipher
import com.example.astrology.birthprofile.BirthProfilesRepository
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.birthprofile.CipherOutcome
import com.example.astrology.birthprofile.SaveBirthProfileResult
import com.example.astrology.birthprofile.StorageError
import com.example.data.repository.AccountDeletionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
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
import java.time.LocalDate
import java.time.LocalTime

/**
 * PHASE 5B.2-C PART A HARDENING TESTS:
 * - Non-destructive handling of every cryptographic/storage failure mode
 * - Explicit user-authorized reset requirement
 * - Unsupported future schema read-only protection & failed migration retention
 * - Checked SharedPreferences.commit() results on delete-last, clear-all, unlink, reset
 * - Duplicate save prevention
 * - AccountDeletionRepository.LocalDataCleanupResult honesty
 * - Birthplace catalog provenance & removal of unsubstantiated "2–5 km" claim
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B2CHardeningTest {

    private class ControllableCipher(
        var encryptOutcome: (String) -> CipherOutcome<String> = { CipherOutcome.Success("enc:$it") },
        var decryptOutcome: (String) -> CipherOutcome<String> = { raw ->
            if (raw.startsWith("enc:")) CipherOutcome.Success(raw.removePrefix("enc:"))
            else CipherOutcome.MalformedCiphertext
        },
    ) : BirthProfileCipher {
        override fun encrypt(plaintext: String): CipherOutcome<String> = encryptOutcome(plaintext)
        override fun decrypt(ciphertext: String): CipherOutcome<String> = decryptOutcome(ciphertext)
    }

    /** In-memory SharedPreferences whose commit() return value can be forced to false. */
    private class FailingCommitPrefs(
        private val initial: Map<String, Any?> = emptyMap(),
        var allowCommit: Boolean = true,
    ) : SharedPreferences {
        private val data = initial.toMutableMap()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            data[key] as? MutableSet<String> ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removed = mutableSetOf<String>()
            private var clearRequested = false

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) removed.add(key) }
            override fun clear() = apply { clearRequested = true }

            override fun commit(): Boolean {
                if (!allowCommit) return false
                if (clearRequested) data.clear()
                removed.forEach { data.remove(it) }
                pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
                return true
            }

            override fun apply() {
                commit()
            }
        }
    }

    private fun sampleProfile(id: String = "p-1", linkedFamilyId: String? = null) = BirthProfile(
        id = id,
        displayName = "Test Person",
        linkedFamilyProfileId = linkedFamilyId,
        birthDate = LocalDate.of(1995, 5, 14),
        birthTime = LocalTime.of(8, 30),
        birthTimeAccuracy = BirthTimeAccuracy.EXACT,
        birthplace = SelectedBirthplace(
            catalogId = "ap_ongole",
            name = "Ongole",
            district = "Prakasam",
            state = "Andhra Pradesh",
            country = "India",
            latitude = 15.5057,
            longitude = 80.0499,
            timeZoneId = "Asia/Kolkata",
            precision = CoordinatePrecision.CITY_CENTROID,
            sourceRef = "test",
        ),
    )

    @Test
    fun transientKeystoreUnavailable_preservesBlobAndRecoversOnRetry() {
        val prefs = FailingCommitPrefs()
        val cipher = ControllableCipher()
        val writer = BirthProfilesRepository(prefs, cipher)
        assertTrue(writer.upsertProfile(sampleProfile()) is SaveBirthProfileResult.Saved)
        val savedBlob = prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null)
        assertNotNull(savedBlob)

        // Simulate transient Keystore outage on next app launch
        cipher.decryptOutcome = { CipherOutcome.KeystoreTemporarilyUnavailable }
        val locked = BirthProfilesRepository(prefs, cipher)
        assertEquals(StorageError.KEYSTORE_TEMPORARILY_UNAVAILABLE, locked.state.value.storageError)
        assertTrue(locked.state.value.hasLockedEncryptedData)
        assertEquals(savedBlob, prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))

        // Writes must be refused while locked
        val blockedSave = locked.upsertProfile(sampleProfile("p-2"))
        assertTrue(blockedSave is SaveBirthProfileResult.Failed)
        assertEquals(StorageError.STORAGE_LOCKED_PROTECTED, (blockedSave as SaveBirthProfileResult.Failed).reason)

        // Keystore recovers -> retryLoad restores original profile cleanly
        cipher.decryptOutcome = { raw -> CipherOutcome.Success(raw.removePrefix("enc:")) }
        val recovered = locked.retryLoad()
        assertFalse(recovered.hasLockedEncryptedData)
        assertNull(recovered.storageError)
        assertEquals(1, recovered.profiles.size)
        assertEquals("p-1", recovered.profiles.first().id)
    }

    @Test
    fun invalidatedKeyAuthFailureAndMalformedCiphertext_allPreserveEncryptedBlob() {
        val cases = listOf(
            CipherOutcome.KeyPermanentlyInvalidated to StorageError.KEY_INVALIDATED,
            CipherOutcome.AuthOrDecryptionFailed to StorageError.DECRYPTION_AUTH_FAILED,
            CipherOutcome.MalformedCiphertext to StorageError.CORRUPTED_CIPHERTEXT,
        )
        for ((outcome, expectedError) in cases) {
            val prefs = FailingCommitPrefs(mapOf(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE to "raw-secret-blob"))
            val cipher = ControllableCipher(decryptOutcome = { outcome })
            val repo = BirthProfilesRepository(prefs, cipher)

            assertEquals(expectedError, repo.state.value.storageError)
            assertTrue(repo.state.value.hasLockedEncryptedData)
            assertEquals("raw-secret-blob", prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
            assertFalse(repo.deleteProfile("p-1"))
            assertFalse(repo.selectActiveProfile("p-1"))
            assertFalse(repo.unlinkFamilyProfile("fam-1"))
            assertFalse(repo.resetLockedStorage(userConfirmed = false))
            assertEquals("raw-secret-blob", prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))

            assertTrue(repo.resetLockedStorage(userConfirmed = true))
            assertNull(prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
            assertFalse(repo.state.value.hasLockedEncryptedData)
            assertTrue(repo.state.value.recoveredFromCorruption)
        }
    }

    @Test
    fun unsupportedFutureSchemaVersion_locksReadOnlyAndPreservesBlob() {
        val futureJson = JSONObject()
            .put("schemaVersion", BirthProfilesRepository.CURRENT_SCHEMA_VERSION + 5)
            .put("activeProfileId", "future-1")
            .put("profiles", JSONArray())
            .toString()
        val blob = "enc:$futureJson"
        val prefs = FailingCommitPrefs(mapOf(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE to blob))
        val repo = BirthProfilesRepository(prefs, ControllableCipher())

        assertEquals(StorageError.UNSUPPORTED_SCHEMA_VERSION, repo.state.value.storageError)
        assertTrue(repo.state.value.hasLockedEncryptedData)
        assertEquals(blob, prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
        val saveAttempt = repo.upsertProfile(sampleProfile())
        assertEquals(StorageError.STORAGE_LOCKED_PROTECTED, (saveAttempt as SaveBirthProfileResult.Failed).reason)
    }

    @Test
    fun failedCommit_keepsDurableAndInMemoryStateConsistent_forDeleteClearUnlinkAndMigration() {
        val prefs = FailingCommitPrefs()
        val cipher = ControllableCipher()
        val repo = BirthProfilesRepository(prefs, cipher)
        assertTrue(repo.upsertProfile(sampleProfile("p-1", linkedFamilyId = "fam-42")) is SaveBirthProfileResult.Saved)

        // Force commit() failure
        prefs.allowCommit = false
        assertFalse(repo.deleteProfile("p-1"))
        assertEquals(1, repo.state.value.profiles.size)
        assertEquals(StorageError.PERSISTENCE_FAILED, repo.state.value.storageError)

        assertFalse(repo.clearAllProfiles())
        assertEquals(1, repo.state.value.profiles.size)
        assertEquals(StorageError.PERSISTENCE_FAILED, repo.state.value.storageError)

        assertFalse(repo.unlinkFamilyProfile("fam-42"))
        assertEquals("fam-42", repo.state.value.profiles.first().linkedFamilyProfileId)
        assertEquals(StorageError.PERSISTENCE_FAILED, repo.state.value.storageError)

        // Migration commit failure keeps original v0 blob intact
        val legacyJson = JSONObject()
            .put("activeProfileId", "legacy-1")
            .put(
                "profiles",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy-1")
                        .put("displayName", "Legacy")
                        .put("birthDate", "1990-01-01")
                        .put("birthTime", "")
                        .put(
                            "birthplace",
                            JSONObject()
                                .put("name", "Ongole")
                                .put("latitude", 15.5057)
                                .put("longitude", 80.0499)
                                .put("timeZoneId", "Asia/Kolkata"),
                        ),
                ),
            ).toString()
        val legacyBlob = "enc:$legacyJson"
        val migPrefs = FailingCommitPrefs(mapOf(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE to legacyBlob), allowCommit = false)
        val migRepo = BirthProfilesRepository(migPrefs, cipher)
        assertEquals(StorageError.MIGRATION_FAILED, migRepo.state.value.storageError)
        assertTrue(migRepo.state.value.migrationPending)
        assertEquals(legacyBlob, migPrefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))

        // Once commit works again, delete-last and unlink succeed cleanly
        prefs.allowCommit = true
        assertTrue(repo.unlinkFamilyProfile("fam-42"))
        assertNull(repo.state.value.profiles.first().linkedFamilyProfileId)
        assertTrue(repo.deleteProfile("p-1"))
        assertTrue(repo.state.value.profiles.isEmpty())
        assertNull(prefs.getString(BirthProfilesRepository.KEY_ENCRYPTED_ENVELOPE, null))
    }

    @Test
    fun duplicateSaveForSameProfileId_isRejectedWhileInFlight() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slowCipher = object : BirthProfileCipher {
            override fun encrypt(plaintext: String): CipherOutcome<String> {
                entered.complete(Unit)
                while (!release.isCompleted) {
                    Thread.sleep(5)
                }
                return CipherOutcome.Success("enc:$plaintext")
            }
            override fun decrypt(ciphertext: String): CipherOutcome<String> = CipherOutcome.MalformedCiphertext
        }
        val repo = BirthProfilesRepository(FailingCommitPrefs(), slowCipher, ioDispatcher = Dispatchers.IO, autoLoad = false)
        val p = sampleProfile("same-id")

        val first = async(Dispatchers.IO) { repo.upsertProfileAsync(p) }
        entered.await()
        val second = repo.upsertProfileAsync(p)
        release.complete(Unit)

        assertTrue(first.await() is SaveBirthProfileResult.Saved)
        assertTrue(second is SaveBirthProfileResult.Failed)
        assertEquals(StorageError.DUPLICATE_SAVE_IN_FLIGHT, (second as SaveBirthProfileResult.Failed).reason)
    }

    @Test
    fun accountDeletionCleanup_returnsStructuredLocalCleanupResult() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val result = AccountDeletionRepository.clearAllLocalData(ctx)
        assertTrue(result.failedPrefs.isEmpty())
        // In Robolectric JVM environment, AndroidKeyStore may not be present; assert result honestly reflects that.
        assertEquals(result.failedPrefs.isEmpty() && result.keystoreKeyDeleted, result.isComplete)
    }

    @Test
    fun birthplaceCatalog_removesUnsubstantiated2To5KmClaim_andKeepsProvenance() {
        assertFalse(BirthplaceCatalog.DEFAULT_SOURCE_REF.contains("2–5 km"))
        assertFalse(BirthplaceCatalog.DEFAULT_SOURCE_REF.contains("2-5 km"))
        assertTrue(
            "Unexpected catalog version: ${BirthplaceCatalog.CATALOG_VERSION}",
            BirthplaceCatalog.CATALOG_VERSION.startsWith("1.1.") || BirthplaceCatalog.CATALOG_VERSION.startsWith("1.2."),
        )
        assertEquals(47, BirthplaceCatalog.entries.size)
        for (precision in CoordinatePrecision.entries) {
            assertFalse(precision.labelEn.contains("2–5 km"))
            assertFalse(precision.labelEn.contains("2-5 km"))
            assertFalse(precision.labelTe.contains("2–5"))
        }
        for (entry in BirthplaceCatalog.entries) {
            assertTrue("Missing sourceRef for ${entry.id}", entry.sourceRef.isNotBlank())
        }
    }
}
