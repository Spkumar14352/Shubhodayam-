package com.example.astrology.birthprofile

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.data.repository.AndroidKeystoreSessionCipher
import com.example.data.repository.SessionCipher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

data class BirthProfilesState(
    val schemaVersion: Int = BirthProfilesRepository.CURRENT_SCHEMA_VERSION,
    val profiles: List<BirthProfile> = emptyList(),
    val activeProfileId: String? = null,
    val isLoading: Boolean = false,
    val storageError: StorageError? = null,
    val recoveredFromCorruption: Boolean = false,
) {
    val activeProfile: BirthProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId }
}

enum class StorageError {
    ENCRYPTION_UNAVAILABLE,
    PERSISTENCE_FAILED,
    CORRUPTED_STORAGE_CLEARED,
}

sealed interface SaveBirthProfileResult {
    data class Saved(
        val profile: BirthProfile,
        val readiness: CalculationReadiness,
    ) : SaveBirthProfileResult

    data class Failed(
        val reason: StorageError,
    ) : SaveBirthProfileResult
}

/**
 * Privacy-first, Android Keystore AES-256-GCM encrypted local repository for birth profiles.
 *
 * Security & privacy guarantees:
 * - Dedicated preferences file `shubhodaya_birth_profiles_enc`, excluded from Android
 *   Auto Backup and device-to-device transfer via strict allowlists in
 *   `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`.
 * - Non-exportable AES-256-GCM key with fresh random IV per write via [SessionCipher].
 * - Single encrypted JSON envelope persisted atomically (`commit()`).
 * - Schema-versioned envelope with explicit forward migration hook.
 * - Graceful recovery from corrupted ciphertext or invalidated Keystore keys.
 * - Zero personal data (names, dates, times, coordinates) written to logs, analytics,
 *   crash reports, AI providers, or cloud backends.
 */
class BirthProfilesRepository(
    private val encryptedPrefs: SharedPreferences?,
    private val cipher: SessionCipher = AndroidKeystoreSessionCipher(KEYSTORE_ALIAS),
    private val validator: BirthChartReadinessValidator = BirthChartReadinessValidator(),
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<BirthProfilesState> = _state.asStateFlow()

    @Synchronized
    private fun loadState(): BirthProfilesState {
        val prefs = encryptedPrefs ?: return BirthProfilesState()
        val encryptedBlob = prefs.getString(KEY_ENCRYPTED_ENVELOPE, null)
        if (encryptedBlob.isNullOrBlank()) {
            return BirthProfilesState()
        }

        val decryptedJson = cipher.decrypt(encryptedBlob)
        if (decryptedJson.isNullOrBlank()) {
            runCatching { Log.w(TAG, "Encrypted birth profile storage unreadable; clearing safely.") }
            prefs.edit().clear().commit()
            return BirthProfilesState(
                storageError = StorageError.CORRUPTED_STORAGE_CLEARED,
                recoveredFromCorruption = true,
            )
        }

        return try {
            val root = JSONObject(decryptedJson)
            val storedVersion = root.optInt("schemaVersion", 0)
            val migrated = migrateEnvelopeIfNeeded(root, storedVersion)
            val parsedProfiles = parseProfiles(migrated.optJSONArray("profiles"))
            val rawActiveId = migrated.optString("activeProfileId").takeIf { it.isNotBlank() }
            val activeId = rawActiveId?.takeIf { id -> parsedProfiles.any { it.id == id } }
                ?: parsedProfiles.firstOrNull()?.id

            // Re-persist atomically if a schema migration ran.
            if (storedVersion < CURRENT_SCHEMA_VERSION) {
                persistEnvelopeLocked(parsedProfiles, activeId)
            }

            BirthProfilesState(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                profiles = parsedProfiles,
                activeProfileId = activeId,
            )
        } catch (_: Exception) {
            runCatching { Log.w(TAG, "Birth profile JSON envelope corrupted; clearing safely.") }
            prefs.edit().clear().commit()
            BirthProfilesState(
                storageError = StorageError.CORRUPTED_STORAGE_CLEARED,
                recoveredFromCorruption = true,
            )
        }
    }

    /**
     * Schema migration hook for future versions.
     * Version 0 (legacy/unversioned envelope) upgrades cleanly to Version 1 by preserving valid
     * entries and normalizing missing optional metadata without fabricating birth times.
     */
    private fun migrateEnvelopeIfNeeded(root: JSONObject, fromVersion: Int): JSONObject {
        if (fromVersion >= CURRENT_SCHEMA_VERSION) return root
        val upgraded = JSONObject(root.toString())
        val profiles = upgraded.optJSONArray("profiles") ?: JSONArray()
        for (i in 0 until profiles.length()) {
            val obj = profiles.optJSONObject(i) ?: continue
            if (!obj.has("schemaVersion")) {
                obj.put("schemaVersion", CURRENT_SCHEMA_VERSION)
            }
            if (!obj.has("birthTimeAccuracy")) {
                val hasTime = obj.optString("birthTime").isNotBlank()
                obj.put("birthTimeAccuracy", if (hasTime) BirthTimeAccuracy.EXACT.name else BirthTimeAccuracy.UNKNOWN.name)
            }
            if (obj.optString("birthTimeAccuracy") == BirthTimeAccuracy.UNKNOWN.name) {
                obj.put("birthTime", "")
                obj.remove("resolvedUtcInstant")
                obj.remove("resolvedOffsetSeconds")
            }
        }
        upgraded.put("profiles", profiles)
        upgraded.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        return upgraded
    }

    private fun parseProfiles(array: JSONArray?): List<BirthProfile> {
        if (array == null) return emptyList()
        val seenIds = mutableSetOf<String>()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().takeIf { it.isNotEmpty() && seenIds.add(it) } ?: continue
                val name = obj.optString("displayName").trim().takeIf { it.isNotEmpty() } ?: continue
                val birthDate = obj.optString("birthDate").takeIf { it.isNotBlank() }?.let {
                    runCatching { LocalDate.parse(it) }.getOrNull()
                } ?: continue
                val accuracy = runCatching {
                    BirthTimeAccuracy.valueOf(obj.optString("birthTimeAccuracy", BirthTimeAccuracy.UNKNOWN.name))
                }.getOrDefault(BirthTimeAccuracy.UNKNOWN)
                val birthTime = if (accuracy == BirthTimeAccuracy.UNKNOWN) {
                    null
                } else {
                    obj.optString("birthTime").takeIf { it.isNotBlank() }?.let {
                        runCatching { LocalTime.parse(it) }.getOrNull()
                    }
                }
                val bpObj = obj.optJSONObject("birthplace") ?: continue
                val bpName = bpObj.optString("name").trim().takeIf { it.isNotEmpty() } ?: continue
                val lat = bpObj.optDouble("latitude", Double.NaN)
                val lon = bpObj.optDouble("longitude", Double.NaN)
                val tz = bpObj.optString("timeZoneId").trim()
                val precision = runCatching {
                    CoordinatePrecision.valueOf(bpObj.optString("precision", CoordinatePrecision.CITY_CENTROID.name))
                }.getOrDefault(CoordinatePrecision.CITY_CENTROID)

                val birthplace = SelectedBirthplace(
                    catalogId = bpObj.optString("catalogId").takeIf { it.isNotBlank() },
                    name = bpName,
                    nameTe = bpObj.optString("nameTe").takeIf { it.isNotBlank() },
                    district = bpObj.optString("district", ""),
                    state = bpObj.optString("state", ""),
                    country = bpObj.optString("country", ""),
                    latitude = lat,
                    longitude = lon,
                    timeZoneId = tz,
                    precision = precision,
                    sourceRef = bpObj.optString("sourceRef", ""),
                    isManual = bpObj.optBoolean("isManual", false),
                )

                val explicitOffset = if (obj.has("explicitUtcOffsetSeconds") && !obj.isNull("explicitUtcOffsetSeconds")) {
                    obj.optInt("explicitUtcOffsetSeconds")
                } else null
                val resolvedInstant = obj.optString("resolvedUtcInstant").takeIf { it.isNotBlank() }?.let {
                    runCatching { Instant.parse(it) }.getOrNull()
                }
                val resolvedOffset = if (obj.has("resolvedOffsetSeconds") && !obj.isNull("resolvedOffsetSeconds")) {
                    obj.optInt("resolvedOffsetSeconds")
                } else null
                val uncertainty = if (accuracy == BirthTimeAccuracy.APPROXIMATE && obj.has("uncertaintyMinutes") && !obj.isNull("uncertaintyMinutes")) {
                    obj.optInt("uncertaintyMinutes").coerceIn(1, 720)
                } else null

                val createdAt = obj.optLong("createdAtMs", nowMsProvider())
                val updatedAt = obj.optLong("updatedAtMs", createdAt)

                add(
                    validator.resolveProfileTimestamps(
                        BirthProfile(
                            id = id,
                            displayName = name,
                            relationship = obj.optString("relationship").takeIf { it.isNotBlank() },
                            linkedFamilyProfileId = obj.optString("linkedFamilyProfileId").takeIf { it.isNotBlank() },
                            birthDate = birthDate,
                            birthTime = birthTime,
                            birthTimeAccuracy = accuracy,
                            uncertaintyMinutes = uncertainty,
                            birthplace = birthplace,
                            explicitUtcOffsetSeconds = explicitOffset,
                            resolvedUtcInstant = resolvedInstant,
                            resolvedOffsetSeconds = resolvedOffset,
                            createdAtMs = createdAt,
                            updatedAtMs = updatedAt,
                            schemaVersion = obj.optInt("schemaVersion", CURRENT_SCHEMA_VERSION),
                        ),
                    ),
                )
            }
        }
    }

    private fun serializeEnvelope(profiles: List<BirthProfile>, activeId: String?): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            val bpObj = JSONObject()
                .put("catalogId", p.birthplace.catalogId.orEmpty())
                .put("name", p.birthplace.name.trim())
                .put("nameTe", p.birthplace.nameTe.orEmpty())
                .put("district", p.birthplace.district.trim())
                .put("state", p.birthplace.state.trim())
                .put("country", p.birthplace.country.trim())
                .put("latitude", p.birthplace.latitude)
                .put("longitude", p.birthplace.longitude)
                .put("timeZoneId", p.birthplace.timeZoneId.trim())
                .put("precision", p.birthplace.precision.name)
                .put("sourceRef", p.birthplace.sourceRef)
                .put("isManual", p.birthplace.isManual)

            val obj = JSONObject()
                .put("id", p.id)
                .put("displayName", p.displayName.trim())
                .put("relationship", p.relationship?.trim().orEmpty())
                .put("linkedFamilyProfileId", p.linkedFamilyProfileId?.trim().orEmpty())
                .put("birthDate", p.birthDate.toString())
                .put("birthTime", p.effectiveBirthTime()?.toString().orEmpty())
                .put("birthTimeAccuracy", p.birthTimeAccuracy.name)
                .put("birthplace", bpObj)
                .put("resolvedUtcInstant", p.resolvedUtcInstant?.toString().orEmpty())
                .put("createdAtMs", p.createdAtMs)
                .put("updatedAtMs", p.updatedAtMs)
                .put("schemaVersion", CURRENT_SCHEMA_VERSION)

            if (p.uncertaintyMinutes != null && p.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                obj.put("uncertaintyMinutes", p.uncertaintyMinutes.coerceIn(1, 720))
            } else {
                obj.put("uncertaintyMinutes", JSONObject.NULL)
            }
            if (p.explicitUtcOffsetSeconds != null) {
                obj.put("explicitUtcOffsetSeconds", p.explicitUtcOffsetSeconds)
            } else {
                obj.put("explicitUtcOffsetSeconds", JSONObject.NULL)
            }
            if (p.resolvedOffsetSeconds != null) {
                obj.put("resolvedOffsetSeconds", p.resolvedOffsetSeconds)
            } else {
                obj.put("resolvedOffsetSeconds", JSONObject.NULL)
            }
            arr.put(obj)
        }
        return JSONObject()
            .put("schemaVersion", CURRENT_SCHEMA_VERSION)
            .put("activeProfileId", activeId.orEmpty())
            .put("profiles", arr)
            .toString()
    }

    /**
     * Atomically encrypts and commits the entire profile envelope in a single write.
     * Never writes plaintext profile fields to SharedPreferences.
     */
    private fun persistEnvelopeLocked(profiles: List<BirthProfile>, activeId: String?): StorageError? {
        val prefs = encryptedPrefs ?: return null
        val plaintext = serializeEnvelope(profiles, activeId)
        val encrypted = cipher.encrypt(plaintext)
        if (encrypted.isNullOrBlank()) {
            runCatching { Log.w(TAG, "Birth profile encryption unavailable; refusing plaintext write.") }
            return StorageError.ENCRYPTION_UNAVAILABLE
        }
        val committed = prefs.edit()
            .putString(KEY_ENCRYPTED_ENVELOPE, encrypted)
            .putInt(KEY_STORAGE_FORMAT_VERSION, CURRENT_SCHEMA_VERSION)
            .commit()
        return if (committed) null else StorageError.PERSISTENCE_FAILED
    }

    @Synchronized
    fun upsertProfile(profile: BirthProfile): SaveBirthProfileResult {
        val now = nowMsProvider()
        val existingIdx = _state.value.profiles.indexOfFirst { it.id == profile.id }
        val sanitized = profile.copy(
            id = profile.id.trim().ifEmpty { UUID.randomUUID().toString() },
            displayName = profile.displayName.trim(),
            relationship = profile.relationship?.trim()?.takeIf { it.isNotEmpty() },
            linkedFamilyProfileId = profile.linkedFamilyProfileId?.trim()?.takeIf { it.isNotEmpty() },
            birthTime = if (profile.birthTimeAccuracy == BirthTimeAccuracy.UNKNOWN) null else profile.birthTime,
            uncertaintyMinutes = if (profile.birthTimeAccuracy == BirthTimeAccuracy.APPROXIMATE) {
                (profile.uncertaintyMinutes ?: BirthChartReadinessValidator.DEFAULT_APPROX_UNCERTAINTY_MIN).coerceIn(1, 720)
            } else null,
            explicitUtcOffsetSeconds = if (profile.birthTimeAccuracy == BirthTimeAccuracy.UNKNOWN) null else profile.explicitUtcOffsetSeconds,
            createdAtMs = if (existingIdx >= 0) _state.value.profiles[existingIdx].createdAtMs else profile.createdAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
            schemaVersion = CURRENT_SCHEMA_VERSION,
        )

        val resolved = validator.resolveProfileTimestamps(sanitized)
        val readiness = validator.evaluate(resolved)

        val updatedList = if (existingIdx >= 0) {
            _state.value.profiles.toMutableList().apply { set(existingIdx, resolved) }
        } else {
            _state.value.profiles + resolved
        }
        val newActiveId = _state.value.activeProfileId
            ?.takeIf { id -> updatedList.any { it.id == id } }
            ?: resolved.id

        val error = persistEnvelopeLocked(updatedList, newActiveId)
        if (error != null) {
            _state.value = _state.value.copy(storageError = error)
            return SaveBirthProfileResult.Failed(error)
        }

        _state.value = BirthProfilesState(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            profiles = updatedList,
            activeProfileId = newActiveId,
            storageError = null,
            recoveredFromCorruption = false,
        )
        return SaveBirthProfileResult.Saved(profile = resolved, readiness = readiness)
    }

    @Synchronized
    fun deleteProfile(profileId: String): Boolean {
        val updated = _state.value.profiles.filterNot { it.id == profileId }
        if (updated.size == _state.value.profiles.size) return false
        val newActiveId = _state.value.activeProfileId
            ?.takeIf { id -> updated.any { it.id == id } }
            ?: updated.firstOrNull()?.id

        val error = if (updated.isEmpty()) {
            encryptedPrefs?.edit()?.clear()?.commit()
            null
        } else {
            persistEnvelopeLocked(updated, newActiveId)
        }
        if (error != null) {
            _state.value = _state.value.copy(storageError = error)
            return false
        }
        _state.value = _state.value.copy(
            profiles = updated,
            activeProfileId = newActiveId,
            storageError = null,
        )
        return true
    }

    @Synchronized
    fun selectActiveProfile(profileId: String): Boolean {
        if (_state.value.profiles.none { it.id == profileId }) return false
        val error = persistEnvelopeLocked(_state.value.profiles, profileId)
        if (error != null) {
            _state.value = _state.value.copy(storageError = error)
            return false
        }
        _state.value = _state.value.copy(activeProfileId = profileId, storageError = null)
        return true
    }

    @Synchronized
    fun evaluateReadiness(profile: BirthProfile): CalculationReadiness =
        validator.evaluate(profile)

    @Synchronized
    fun clearErrorBanner() {
        _state.value = _state.value.copy(storageError = null, recoveredFromCorruption = false)
    }

    @Synchronized
    fun clearAllProfiles() {
        encryptedPrefs?.edit()?.clear()?.commit()
        _state.value = BirthProfilesState()
    }

    /** Unlinks deleted family profile references without deleting birth profile records. */
    @Synchronized
    fun unlinkFamilyProfile(familyProfileId: String) {
        val affected = _state.value.profiles.any { it.linkedFamilyProfileId == familyProfileId }
        if (!affected) return
        val updated = _state.value.profiles.map { p ->
            if (p.linkedFamilyProfileId == familyProfileId) {
                p.copy(linkedFamilyProfileId = null, updatedAtMs = nowMsProvider())
            } else p
        }
        persistEnvelopeLocked(updated, _state.value.activeProfileId)
        _state.value = _state.value.copy(profiles = updated)
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_birth_profiles_enc"
        const val KEYSTORE_ALIAS = "shubhodaya_birth_profiles_v1"
        const val CURRENT_SCHEMA_VERSION = BirthProfile.CURRENT_SCHEMA_VERSION
        internal const val KEY_ENCRYPTED_ENVELOPE = "enc_birth_profiles_envelope"
        private const val KEY_STORAGE_FORMAT_VERSION = "storage_format_version"
        private const val TAG = "BirthProfilesRepo"

        fun create(context: Context): BirthProfilesRepository =
            BirthProfilesRepository(
                encryptedPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                cipher = AndroidKeystoreSessionCipher(KEYSTORE_ALIAS),
            )
    }
}
