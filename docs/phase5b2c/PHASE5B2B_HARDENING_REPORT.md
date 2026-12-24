# Phase 5B.2-C — Phase 5B.2-B Hardening Report

## A1. Non-Destructive Cryptographic & Storage Error Handling
Previously, a `null` decryption result could silently clear encrypted birth profile storage. Phase 5B.2-C introduces `BirthProfileCipher` with `CipherOutcome<T>` and hardens `BirthProfilesRepository`:

| Failure Mode | `CipherOutcome` / Condition | `StorageError` | On-Disk Ciphertext | User Action |
|---|---|---|---|---|
| Transient Keystore outage | `KeystoreTemporarilyUnavailable` | `KEYSTORE_TEMPORARILY_UNAVAILABLE` | **Preserved** | Retry Decrypt |
| Permanently invalidated key | `KeyPermanentlyInvalidated` | `KEY_INVALIDATED` | **Preserved** | Explicit Reset (after confirmation) |
| Auth tag / decryption failure | `AuthOrDecryptionFailed` | `DECRYPTION_AUTH_FAILED` | **Preserved** | Retry or Explicit Reset |
| Invalid ciphertext envelope / JSON | `MalformedCiphertext` / parse error | `CORRUPTED_CIPHERTEXT` | **Preserved** | Retry or Explicit Reset |
| Future schema version | `storedVersion > CURRENT_SCHEMA_VERSION` | `UNSUPPORTED_SCHEMA_VERSION` | **Preserved (read-only lock)** | Update app |
| Migration commit failure | `persistEnvelopeLocked != null` | `MIGRATION_FAILED` (`migrationPending = true`) | **Original v0 blob preserved** | Retry on next launch |
| Write while locked | `hasLockedEncryptedData == true` | `STORAGE_LOCKED_PROTECTED` | **Preserved** | Retry or Explicit Reset |
| Duplicate concurrent save | `inFlightSaveIds.add(key) == false` | `DUPLICATE_SAVE_IN_FLIGHT` | Unchanged | Wait for in-flight save |

Plaintext fallback writes are strictly forbidden in all branches.

## A2. Reliable Deletion & Checked `SharedPreferences.commit()`
- Every `commit()` return value is checked across: delete last profile, clear all profiles, family profile unlink, schema migration, and explicit `resetLockedStorage(userConfirmed = true)`.
- In-memory `StateFlow` is updated **only** when durable persistence succeeds.
- `AccountDeletionRepository.clearAllLocalData(context)` returns `LocalDataCleanupResult(failedPrefs, keystoreKeyDeleted)` and checks every preference file `commit()` plus Android Keystore alias deletion. In-memory wipe listeners run only when `result.isComplete == true`.
- `PrivacyAndDataDialogs.kt` keeps the dialog open with a bilingual retry notice if local cleanup is incomplete.

## A3. Threading, Race Conditions & Lifecycle Safety
- `BirthProfilesRepository.create(context)` uses `autoLoad = false`; `MainViewModel` triggers `retryLoadAsync()` on `Dispatchers.IO`.
- All repository mutations (`upsertProfileAsync`, `deleteProfileAsync`, `selectActiveProfileAsync`, `clearAllProfilesAsync`, `unlinkFamilyProfileAsync`, `resetLockedStorageAsync`) run on `Dispatchers.IO` protected by `Mutex` + `inFlightSaveIds`.
- `BirthProfileEditorDialog` disables Save/Cancel while `state.isSaving == true`.
- `JanmaKundaliEngine.generate(profile)` runs on `Dispatchers.Default`; stale results are discarded when `profileId` or `updatedAtMs` changes.

## A4. Birthplace Coordinate Provenance Correction
- Removed the unsubstantiated `"~2–5 km"` precision claim from `CoordinatePrecision` labels and `BirthplaceCatalog.DEFAULT_SOURCE_REF`.
- Differentiated `CITY_CENTROID` ("Verified city centroid (not street-level)"), `TOWN_CENTROID` ("Approximate town centroid (not street-level)"), and `MANUAL_USER_ENTRY` ("Unverified user-entered coordinates").
- All 47 entries carry non-blank `sourceRef` metadata (`CATALOG_VERSION = "1.1.0-ap-ts-in"`).

## Test Evolution Note
One existing assertion in `Phase5B2BBirthProfileTest.repository_migratesLegacyV0EnvelopeAndRecoversFromCorruption` previously expected automatic clearing (`CORRUPTED_STORAGE_CLEARED`). Per mandatory Part A1 hardening, it was updated (strengthened) to verify non-destructive ciphertext preservation and that `resetLockedStorage(userConfirmed = false)` refuses to clear while `userConfirmed = true` clears cleanly.
