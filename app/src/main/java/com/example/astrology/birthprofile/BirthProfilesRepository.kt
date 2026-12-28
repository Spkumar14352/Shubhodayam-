package com.example.astrology.birthprofile

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.data.repository.SessionCipher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    val isSaving: Boolean = false,
    val storageError: StorageError? = null,
    /** True when unreadable/locked encrypted ciphertext is being preserved on disk for safety. */
    val hasLockedEncryptedData: Boolean = false,
    /** True ONLY after an explicit user-authorized reset cleared unreadable data. */
    val recoveredFromCorruption: Boolean = false,
    /** True when a schema migration could not be persisted and the original blob was preserved. */
    val migrationPending: Boolean = false,
) {
    val activeProfile: BirthProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId }
}

enum class StorageError {
    KEYSTORE_TEMPORARILY_UNAVAILABLE,
    KEY_INVALIDATED,
    KEY_RESET_FAILED,
    KEY_RECREATION_FAILED,
    DECRYPTION_AUTH_FAILED,
    CORRUPTED_CIPHERTEXT,
    UNSUPPORTED_SCHEMA_VERSION,
    MIGRATION_FAILED,
    ENCRYPTION_UNAVAILABLE,
    PERSISTENCE_FAILED,
    STORAGE_LOCKED_PROTECTED,
    DUPLICATE_SAVE_IN_FLIGHT,
    /** Retained for backward compatibility with Phase 5B.2-B callers. */
    CORRUPTED_STORAGE_CLEARED,
}

sealed interface ResetStorageResult {
    data object Recovered : ResetStorageResult
    data object NotConfirmed : ResetStorageResult
    data class PrefsClearFailed(val error: StorageError = StorageError.PERSISTENCE_FAILED) : ResetStorageResult
    data class MarkerPersistFailed(
        val prefsCleared: Boolean,
        val error: StorageError = StorageError.PERSISTENCE_FAILED,
    ) : ResetStorageResult
    data class PartialKeyFailure(
        val prefsCleared: Boolean,
        val recoveryResult: KeyRecoveryResult,
        val error: StorageError,
    ) : ResetStorageResult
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
 * Phase 5B.2-C hardening guarantees:
 * - Never auto-deletes encrypted storage on transient Keystore errors, invalidated keys,
 *   decryption authentication failures, malformed ciphertext, or unsupported future schemas.
 * - Preserves encrypted ciphertext on disk until decryption recovers via [retryLoad] or the
 *   user explicitly invokes [resetLockedStorage] with `userConfirmed = true`.
 * - Checks EVERY `SharedPreferences.commit()` return value; never reports success when
 *   persistence fails, and keeps durable storage and in-memory state consistent.
 * - Never falls back to plaintext storage.
 * - Offloads crypto and I/O via [ioDispatcher] (`Dispatchers.IO`) with duplicate-save protection.
 */
class BirthProfilesRepository(
    private val encryptedPrefs: SharedPreferences?,
    private val profileCipher: BirthProfileCipher = AndroidKeystoreBirthProfileCipher(KEYSTORE_ALIAS),
    private val validator: BirthChartReadinessValidator = BirthChartReadinessValidator(),
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    autoLoad: Boolean = true,
) {
    /** Backward-compatible adapter constructor for Phase 5B.2-B tests passing [SessionCipher]. */
    constructor(
        encryptedPrefs: SharedPreferences?,
        cipher: SessionCipher,
        validator: BirthChartReadinessValidator = BirthChartReadinessValidator(),
        nowMsProvider: () -> Long = { System.currentTimeMillis() },
    ) : this(
        encryptedPrefs = encryptedPrefs,
        profileCipher = object : BirthProfileCipher {
            override fun encrypt(plaintext: String): CipherOutcome<String> =
                cipher.encrypt(plaintext)?.let { CipherOutcome.Success(it) }
                    ?: CipherOutcome.KeystoreTemporarilyUnavailable

            override fun decrypt(ciphertext: String): CipherOutcome<String> =
                cipher.decrypt(ciphertext)?.let { CipherOutcome.Success(it) }
                    ?: CipherOutcome.AuthOrDecryptionFailed
        },
        validator = validator,
        nowMsProvider = nowMsProvider,
        autoLoad = true,
    )

    private val asyncMutex = Mutex()
    private val inFlightSaveIds = mutableSetOf<String>()

    private val _state = MutableStateFlow(
        if (autoLoad) loadState() else BirthProfilesState(isLoading = true),
    )
    val state: StateFlow<BirthProfilesState> = _state.asStateFlow()

    @Synchronized
    fun retryLoad(): BirthProfilesState {
        val current = _state.value
        val persistedPendingReason = readPendingKeystoreResetReason()
        val effectivePendingError = persistedPendingReason ?: when (current.storageError) {
            StorageError.KEY_RESET_FAILED, StorageError.KEY_RECREATION_FAILED -> current.storageError
            else -> null
        }
        if (effectivePendingError != null) {
            val prefsEmpty = runCatching {
                encryptedPrefs?.getString(KEY_ENCRYPTED_ENVELOPE, null).isNullOrBlank()
            }.getOrDefault(false)
            if (prefsEmpty) {
                return when (profileCipher.resetKeyAndVerify()) {
                    KeyRecoveryResult.Ready -> {
                        if (!clearPendingKeystoreResetMarker()) {
                            val failed = BirthProfilesState(
                                storageError = StorageError.PERSISTENCE_FAILED,
                                hasLockedEncryptedData = true,
                            )
                            _state.value = failed
                            return failed
                        }
                        val recovered = BirthProfilesState(
                            storageError = null,
                            hasLockedEncryptedData = false,
                            recoveredFromCorruption = true,
                            migrationPending = false,
                        )
                        _state.value = recovered
                        recovered
                    }
                    is KeyRecoveryResult.AliasDeleteFailed -> {
                        val markerOk = persistPendingKeystoreResetMarker(StorageError.KEY_RESET_FAILED)
                        val err = if (markerOk) StorageError.KEY_RESET_FAILED else StorageError.PERSISTENCE_FAILED
                        val failed = BirthProfilesState(
                            storageError = err,
                            hasLockedEncryptedData = true,
                        )
                        _state.value = failed
                        failed
                    }
                    is KeyRecoveryResult.KeyRecreationFailed,
                    is KeyRecoveryResult.KeyVerificationFailed,
                    -> {
                        val markerOk = persistPendingKeystoreResetMarker(StorageError.KEY_RECREATION_FAILED)
                        val err = if (markerOk) StorageError.KEY_RECREATION_FAILED else StorageError.PERSISTENCE_FAILED
                        val failed = BirthProfilesState(
                            storageError = err,
                            hasLockedEncryptedData = true,
                        )
                        _state.value = failed
                        failed
                    }
                }
            }
        }
        val loaded = loadState()
        _state.value = loaded
        return loaded
    }

    suspend fun retryLoadAsync(): BirthProfilesState = withContext(ioDispatcher) {
        asyncMutex.withLock { retryLoad() }
    }

    private fun readPendingKeystoreResetReason(): StorageError? {
        val prefs = encryptedPrefs ?: return null
        return runCatching {
            if (!prefs.getBoolean(KEY_PENDING_KEYSTORE_RESET, false)) return@runCatching null
            when (prefs.getString(KEY_PENDING_KEYSTORE_REASON, null)) {
                StorageError.KEY_RESET_FAILED.name -> StorageError.KEY_RESET_FAILED
                StorageError.KEY_RECREATION_FAILED.name -> StorageError.KEY_RECREATION_FAILED
                else -> StorageError.KEY_RESET_FAILED
            }
        }.getOrNull()
    }

    private fun persistPendingKeystoreResetMarker(reason: StorageError): Boolean {
        val prefs = encryptedPrefs ?: return true
        return try {
            prefs.edit()
                .putBoolean(KEY_PENDING_KEYSTORE_RESET, true)
                .putString(KEY_PENDING_KEYSTORE_REASON, reason.name)
                .commit()
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Failed to persist pending Keystore reset marker (${e.javaClass.simpleName})") }
            false
        }
    }

    private fun clearPendingKeystoreResetMarker(): Boolean {
        val prefs = encryptedPrefs ?: return true
        return try {
            prefs.edit()
                .remove(KEY_PENDING_KEYSTORE_RESET)
                .remove(KEY_PENDING_KEYSTORE_REASON)
                .commit()
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Failed to clear pending Keystore reset marker (${e.javaClass.simpleName})") }
            false
        }
    }

    @Synchronized
    private fun loadState(): BirthProfilesState {
        val prefs = encryptedPrefs ?: return BirthProfilesState()
        val encryptedBlob = try {
            prefs.getString(KEY_ENCRYPTED_ENVELOPE, null)
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Unable to read birth profile preferences (${e.javaClass.simpleName})") }
            return BirthProfilesState(
                storageError = StorageError.PERSISTENCE_FAILED,
                hasLockedEncryptedData = true,
            )
        }

        if (encryptedBlob.isNullOrBlank()) {
            // Across process restart / device reboot, a persisted partial-reset marker keeps
            // storage locked until Keystore alias deletion + key recreation verifies cleanly.
            val pendingErr = readPendingKeystoreResetReason()
            if (pendingErr != null) {
                return BirthProfilesState(
                    storageError = pendingErr,
                    hasLockedEncryptedData = true,
                )
            }
            return BirthProfilesState()
        }

        val decryptedJson = when (val outcome = profileCipher.decrypt(encryptedBlob)) {
            is CipherOutcome.Success -> outcome.value
            CipherOutcome.KeystoreTemporarilyUnavailable -> {
                runCatching { Log.w(TAG, "Keystore temporarily unavailable; preserving encrypted birth profiles.") }
                return BirthProfilesState(
                    storageError = StorageError.KEYSTORE_TEMPORARILY_UNAVAILABLE,
                    hasLockedEncryptedData = true,
                )
            }
            CipherOutcome.KeyPermanentlyInvalidated -> {
                runCatching { Log.w(TAG, "Keystore key invalidated; preserving encrypted birth profiles pending user action.") }
                return BirthProfilesState(
                    storageError = StorageError.KEY_INVALIDATED,
                    hasLockedEncryptedData = true,
                )
            }
            CipherOutcome.AuthOrDecryptionFailed -> {
                runCatching { Log.w(TAG, "Birth profile decryption failed; preserving encrypted blob pending user action.") }
                return BirthProfilesState(
                    storageError = StorageError.DECRYPTION_AUTH_FAILED,
                    hasLockedEncryptedData = true,
                )
            }
            CipherOutcome.MalformedCiphertext -> {
                runCatching { Log.w(TAG, "Encrypted birth profile format invalid; preserving raw blob pending user action.") }
                return BirthProfilesState(
                    storageError = StorageError.CORRUPTED_CIPHERTEXT,
                    hasLockedEncryptedData = true,
                )
            }
        }

        return try {
            val root = JSONObject(decryptedJson)
            val storedVersion = root.optInt("schemaVersion", 0)
            if (storedVersion > CURRENT_SCHEMA_VERSION) {
                runCatching { Log.w(TAG, "Unsupported future birth profile schema version=$storedVersion; locking read-only.") }
                return BirthProfilesState(
                    schemaVersion = storedVersion,
                    storageError = StorageError.UNSUPPORTED_SCHEMA_VERSION,
                    hasLockedEncryptedData = true,
                )
            }

            val migrated = migrateEnvelopeIfNeeded(root, storedVersion)
            val parsedProfiles = parseProfiles(migrated.optJSONArray("profiles"))
            val rawActiveId = migrated.optString("activeProfileId").takeIf { it.isNotBlank() }
            val activeId = rawActiveId?.takeIf { id -> parsedProfiles.any { it.id == id } }
                ?: parsedProfiles.firstOrNull()?.id

            var migrationErr: StorageError? = null
            var migrationPending = false
            if (storedVersion < CURRENT_SCHEMA_VERSION) {
                val persistErr = persistEnvelopeLocked(parsedProfiles, activeId)
                if (persistErr != null) {
                    // Keep original v0 encrypted blob intact on disk and surface error honestly.
                    migrationErr = StorageError.MIGRATION_FAILED
                    migrationPending = true
                }
            }

            BirthProfilesState(
                schemaVersion = if (migrationPending) storedVersion else CURRENT_SCHEMA_VERSION,
                profiles = parsedProfiles,
                activeProfileId = activeId,
                storageError = migrationErr,
                migrationPending = migrationPending,
            )
        } catch (_: Exception) {
            runCatching { Log.w(TAG, "Birth profile JSON envelope unreadable; preserving blob pending user action.") }
            BirthProfilesState(
                storageError = StorageError.CORRUPTED_CIPHERTEXT,
                hasLockedEncryptedData = true,
            )
        }
    }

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

                val radiusKm = if (bpObj.has("uncertaintyRadiusKm") && !bpObj.isNull("uncertaintyRadiusKm")) {
                    bpObj.optDouble("uncertaintyRadiusKm", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                } else null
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
                    uncertaintyRadiusKm = radiusKm,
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
            p.birthplace.uncertaintyRadiusKm?.takeIf { it.isFinite() && it > 0.0 }?.let {
                bpObj.put("uncertaintyRadiusKm", it)
            }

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
        val encrypted = when (val outcome = profileCipher.encrypt(plaintext)) {
            is CipherOutcome.Success -> outcome.value
            CipherOutcome.KeyPermanentlyInvalidated -> {
                runCatching { Log.w(TAG, "Keystore key invalidated during save; refusing plaintext write.") }
                return StorageError.KEY_INVALIDATED
            }
            else -> {
                runCatching { Log.w(TAG, "Birth profile encryption unavailable; refusing plaintext write.") }
                return StorageError.ENCRYPTION_UNAVAILABLE
            }
        }
        return try {
            val committed = prefs.edit()
                .putString(KEY_ENCRYPTED_ENVELOPE, encrypted)
                .putInt(KEY_STORAGE_FORMAT_VERSION, CURRENT_SCHEMA_VERSION)
                .commit()
            if (committed) null else StorageError.PERSISTENCE_FAILED
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "SharedPreferences commit failed (${e.javaClass.simpleName})") }
            StorageError.PERSISTENCE_FAILED
        }
    }

    private fun clearPrefsLocked(): Boolean {
        val prefs = encryptedPrefs ?: return true
        return try {
            prefs.edit().clear().commit()
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "SharedPreferences clear commit failed (${e.javaClass.simpleName})") }
            false
        }
    }

    suspend fun upsertProfileAsync(profile: BirthProfile): SaveBirthProfileResult = withContext(ioDispatcher) {
        val key = profile.id.trim().ifEmpty { "new:${profile.displayName.trim()}:${profile.birthDate}" }
        val accepted = synchronized(inFlightSaveIds) { inFlightSaveIds.add(key) }
        if (!accepted) {
            return@withContext SaveBirthProfileResult.Failed(StorageError.DUPLICATE_SAVE_IN_FLIGHT)
        }
        try {
            asyncMutex.withLock {
                _state.value = _state.value.copy(isSaving = true)
                val result = upsertProfile(profile)
                _state.value = _state.value.copy(isSaving = false)
                result
            }
        } finally {
            synchronized(inFlightSaveIds) { inFlightSaveIds.remove(key) }
        }
    }

    @Synchronized
    fun upsertProfile(profile: BirthProfile): SaveBirthProfileResult {
        if (_state.value.hasLockedEncryptedData) {
            return SaveBirthProfileResult.Failed(StorageError.STORAGE_LOCKED_PROTECTED)
        }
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
            hasLockedEncryptedData = false,
            recoveredFromCorruption = false,
            migrationPending = false,
        )
        return SaveBirthProfileResult.Saved(profile = resolved, readiness = readiness)
    }

    suspend fun deleteProfileAsync(profileId: String): Boolean = withContext(ioDispatcher) {
        asyncMutex.withLock { deleteProfile(profileId) }
    }

    @Synchronized
    fun deleteProfile(profileId: String): Boolean {
        if (_state.value.hasLockedEncryptedData) return false
        val updated = _state.value.profiles.filterNot { it.id == profileId }
        if (updated.size == _state.value.profiles.size) return false
        val newActiveId = _state.value.activeProfileId
            ?.takeIf { id -> updated.any { it.id == id } }
            ?: updated.firstOrNull()?.id

        val ok = if (updated.isEmpty()) {
            clearPrefsLocked()
        } else {
            persistEnvelopeLocked(updated, newActiveId) == null
        }
        if (!ok) {
            _state.value = _state.value.copy(storageError = StorageError.PERSISTENCE_FAILED)
            return false
        }
        _state.value = _state.value.copy(
            profiles = updated,
            activeProfileId = newActiveId,
            storageError = null,
        )
        return true
    }

    suspend fun selectActiveProfileAsync(profileId: String): Boolean = withContext(ioDispatcher) {
        asyncMutex.withLock { selectActiveProfile(profileId) }
    }

    @Synchronized
    fun selectActiveProfile(profileId: String): Boolean {
        if (_state.value.hasLockedEncryptedData) return false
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
        // Keep locked-storage warnings visible until retried or explicitly reset by the user.
        if (_state.value.hasLockedEncryptedData) return
        _state.value = _state.value.copy(storageError = null, recoveredFromCorruption = false)
    }

    suspend fun clearAllProfilesAsync(): Boolean = withContext(ioDispatcher) {
        asyncMutex.withLock { clearAllProfiles() }
    }

    /** Returns `true` strictly if durable deletion succeeded. */
    @Synchronized
    fun clearAllProfiles(): Boolean {
        if (!clearPrefsLocked()) {
            _state.value = _state.value.copy(storageError = StorageError.PERSISTENCE_FAILED)
            return false
        }
        _state.value = BirthProfilesState()
        return true
    }

    /**
     * Explicit user-authorized reset for permanently locked/corrupted encrypted storage.
     * Refuses to execute unless `userConfirmed == true`.
     *
     * Phase 5B.2-C.1 recovery sequence:
     * 1. Clear encrypted preferences with checked `commit()`.
     * 2. Remove the dedicated Keystore alias, recreate a fresh AES-256-GCM key, and verify
     *    it via an in-memory encrypt→decrypt roundtrip probe.
     * 3. Never swallow partial cleanup or key recreation failures; never fall back to plaintext.
     */
    @Synchronized
    fun resetLockedStorageDetailed(userConfirmed: Boolean): ResetStorageResult {
        if (!userConfirmed) return ResetStorageResult.NotConfirmed

        val shouldResetKey = _state.value.storageError == StorageError.KEY_INVALIDATED ||
            _state.value.storageError == StorageError.KEY_RESET_FAILED ||
            _state.value.storageError == StorageError.KEY_RECREATION_FAILED ||
            readPendingKeystoreResetReason() != null ||
            _state.value.hasLockedEncryptedData

        if (!clearPrefsLocked()) {
            _state.value = _state.value.copy(storageError = StorageError.PERSISTENCE_FAILED)
            return ResetStorageResult.PrefsClearFailed(StorageError.PERSISTENCE_FAILED)
        }

        if (shouldResetKey) {
            // Persist marker BEFORE mutating Keystore so process death / reboot stays locked until Ready.
            // If marker persistence fails, abort immediately without touching the Keystore alias.
            if (!persistPendingKeystoreResetMarker(StorageError.KEY_RESET_FAILED)) {
                _state.value = _state.value.copy(
                    profiles = emptyList(),
                    activeProfileId = null,
                    storageError = StorageError.PERSISTENCE_FAILED,
                    hasLockedEncryptedData = true,
                    recoveredFromCorruption = false,
                )
                return ResetStorageResult.MarkerPersistFailed(
                    prefsCleared = true,
                    error = StorageError.PERSISTENCE_FAILED,
                )
            }
            when (val recovery = profileCipher.resetKeyAndVerify()) {
                KeyRecoveryResult.Ready -> {
                    if (!clearPendingKeystoreResetMarker()) {
                        _state.value = _state.value.copy(
                            profiles = emptyList(),
                            activeProfileId = null,
                            storageError = StorageError.PERSISTENCE_FAILED,
                            hasLockedEncryptedData = true,
                            recoveredFromCorruption = false,
                        )
                        return ResetStorageResult.MarkerPersistFailed(
                            prefsCleared = true,
                            error = StorageError.PERSISTENCE_FAILED,
                        )
                    }
                }
                is KeyRecoveryResult.AliasDeleteFailed -> {
                    val markerOk = persistPendingKeystoreResetMarker(StorageError.KEY_RESET_FAILED)
                    val err = if (markerOk) StorageError.KEY_RESET_FAILED else StorageError.PERSISTENCE_FAILED
                    _state.value = _state.value.copy(
                        profiles = emptyList(),
                        activeProfileId = null,
                        storageError = err,
                        hasLockedEncryptedData = true,
                        recoveredFromCorruption = false,
                    )
                    return ResetStorageResult.PartialKeyFailure(
                        prefsCleared = true,
                        recoveryResult = recovery,
                        error = err,
                    )
                }
                is KeyRecoveryResult.KeyRecreationFailed,
                is KeyRecoveryResult.KeyVerificationFailed,
                -> {
                    val markerOk = persistPendingKeystoreResetMarker(StorageError.KEY_RECREATION_FAILED)
                    val err = if (markerOk) StorageError.KEY_RECREATION_FAILED else StorageError.PERSISTENCE_FAILED
                    _state.value = _state.value.copy(
                        profiles = emptyList(),
                        activeProfileId = null,
                        storageError = err,
                        hasLockedEncryptedData = true,
                        recoveredFromCorruption = false,
                    )
                    return ResetStorageResult.PartialKeyFailure(
                        prefsCleared = true,
                        recoveryResult = recovery,
                        error = err,
                    )
                }
            }
        } else {
            if (!clearPendingKeystoreResetMarker()) {
                _state.value = _state.value.copy(
                    profiles = emptyList(),
                    activeProfileId = null,
                    storageError = StorageError.PERSISTENCE_FAILED,
                    hasLockedEncryptedData = true,
                    recoveredFromCorruption = false,
                )
                return ResetStorageResult.MarkerPersistFailed(
                    prefsCleared = true,
                    error = StorageError.PERSISTENCE_FAILED,
                )
            }
        }

        _state.value = BirthProfilesState(
            storageError = null,
            hasLockedEncryptedData = false,
            recoveredFromCorruption = true,
            migrationPending = false,
        )
        return ResetStorageResult.Recovered
    }

    @Synchronized
    fun resetLockedStorage(userConfirmed: Boolean): Boolean =
        resetLockedStorageDetailed(userConfirmed) is ResetStorageResult.Recovered

    suspend fun resetLockedStorageDetailedAsync(userConfirmed: Boolean): ResetStorageResult =
        withContext(ioDispatcher) {
            asyncMutex.withLock { resetLockedStorageDetailed(userConfirmed) }
        }

    suspend fun resetLockedStorageAsync(userConfirmed: Boolean): Boolean =
        resetLockedStorageDetailedAsync(userConfirmed) is ResetStorageResult.Recovered

    /** Unlinks deleted family profile references without deleting birth profile records. */
    @Synchronized
    fun unlinkFamilyProfile(familyProfileId: String): Boolean {
        if (_state.value.hasLockedEncryptedData) {
            _state.value = _state.value.copy(storageError = StorageError.STORAGE_LOCKED_PROTECTED)
            return false
        }
        val affected = _state.value.profiles.any { it.linkedFamilyProfileId == familyProfileId }
        if (!affected) return true
        val updated = _state.value.profiles.map { p ->
            if (p.linkedFamilyProfileId == familyProfileId) {
                p.copy(linkedFamilyProfileId = null, updatedAtMs = nowMsProvider())
            } else p
        }
        val error = persistEnvelopeLocked(updated, _state.value.activeProfileId)
        if (error != null) {
            _state.value = _state.value.copy(storageError = error)
            return false
        }
        _state.value = _state.value.copy(profiles = updated, storageError = null)
        return true
    }

    suspend fun unlinkFamilyProfileAsync(familyProfileId: String): Boolean = withContext(ioDispatcher) {
        asyncMutex.withLock { unlinkFamilyProfile(familyProfileId) }
    }

    /** Synchronizes in-memory state after an external verified wipe (e.g., account deletion). */
    @Synchronized
    fun notifyExternalWipeCompleted() {
        _state.value = BirthProfilesState()
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_birth_profiles_enc"
        const val KEYSTORE_ALIAS = "shubhodaya_birth_profiles_v1"
        const val CURRENT_SCHEMA_VERSION = BirthProfile.CURRENT_SCHEMA_VERSION
        internal const val KEY_ENCRYPTED_ENVELOPE = "enc_birth_profiles_envelope"
        internal const val KEY_PENDING_KEYSTORE_RESET = "pending_keystore_reset_v1"
        internal const val KEY_PENDING_KEYSTORE_REASON = "pending_keystore_reset_reason_v1"
        private const val KEY_STORAGE_FORMAT_VERSION = "storage_format_version"
        private const val TAG = "BirthProfilesRepo"

        fun create(context: Context): BirthProfilesRepository =
            BirthProfilesRepository(
                encryptedPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                profileCipher = AndroidKeystoreBirthProfileCipher(KEYSTORE_ALIAS),
                autoLoad = false,
            )
    }
}
