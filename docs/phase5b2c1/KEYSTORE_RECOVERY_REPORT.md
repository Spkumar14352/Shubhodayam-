# Phase 5B.2-C.1 Keystore Recovery Report

## Objective

Audit and harden the permanently invalidated Android Keystore key reset flow so that user birth profile storage is never silently wiped, never falls back to plaintext, and recovers cleanly with full failure reporting after explicit user confirmation.

## Changes Implemented

1. **`BirthProfileCipher.kt`**
   - Added `sealed interface KeyRecoveryResult`:
     - `Ready`
     - `AliasDeleteFailed(val detail: String)`
     - `KeyRecreationFailed(val detail: String)`
     - `KeyVerificationFailed(val detail: String)`
   - Added `resetKeyAndVerify(): KeyRecoveryResult` to `BirthProfileCipher`.
   - `AndroidKeystoreBirthProfileCipher.resetKeyAndVerify()` executes:
     1. Checks and deletes existing alias `shubhodaya_birth_profiles_v1` in `AndroidKeyStore`.
     2. Generates a fresh 256-bit AES/GCM/NoPadding key.
     3. Encrypts and decrypts an in-memory verification probe (`"shubhodaya_ks_probe_v1"`) to confirm the new key is usable before unlocking storage.

2. **`BirthProfilesRepository.kt`**
   - Added `StorageError.KEY_RESET_FAILED` and `StorageError.KEY_RECREATION_FAILED`.
   - Added `sealed interface ResetStorageResult` (`Recovered`, `NotConfirmed`, `PrefsClearFailed`, `PartialKeyFailure`).
   - Added `resetLockedStorageDetailed(userConfirmed: Boolean)` and `resetLockedStorageDetailedAsync(userConfirmed: Boolean)`:
     - Immediately returns `NotConfirmed` when `userConfirmed == false` (no prefs or key touched).
     - Clears encrypted `SharedPreferences` via checked `.commit()`. If `commit()` fails, returns `PrefsClearFailed` and leaves both old ciphertext and Keystore alias untouched.
     - Calls `profileCipher.resetKeyAndVerify()` when state is `KEY_INVALIDATED`, `KEY_RESET_FAILED`, `KEY_RECREATION_FAILED`, or `hasLockedEncryptedData`.
     - On `AliasDeleteFailed`, sets `StorageError.KEY_RESET_FAILED` and keeps `hasLockedEncryptedData = true`.
     - On `KeyRecreationFailed` / `KeyVerificationFailed`, sets `StorageError.KEY_RECREATION_FAILED` and keeps `hasLockedEncryptedData = true`.
     - Only unlocks storage and sets `recoveredFromCorruption = true` on `KeyRecoveryResult.Ready`.
   - Guarded `retryLoad()` so that if `storageError` is `KEY_RESET_FAILED` or `KEY_RECREATION_FAILED` and `encryptedPrefs` is already blank, retry runs `profileCipher.resetKeyAndVerify()` instead of falsely unlocking blank storage.
   - Zero plaintext fallback paths exist anywhere in the repository.

3. **`BirthProfilesScreen.kt`**
   - Added clear bilingual (English & Telugu) recovery messages for `KEY_INVALIDATED`, `KEY_RESET_FAILED`, and `KEY_RECREATION_FAILED`.

## Automated Regression Tests (`Phase5B2C1ClosureTest.kt`)

| Test | Verified Behavior | Result |
|---|---|---|
| `invalidatedKeyResetRefusesUnconfirmedAndRecoversOnConfirmation` | Preserves ciphertext on `KEY_INVALIDATED`; rejects `userConfirmed=false`; wipes prefs, deletes alias, recreates key (`enc_g2:`), unlocks, saves new profile, reloads cleanly after restart. | PASS (Robolectric SDK 34) |
| `partialKeyDeleteFailureKeepsStorageLockedAndRetryVerifiesRecovery` | `AliasDeleteFailed` maps to `KEY_RESET_FAILED` with `hasLockedEncryptedData=true`; `retryLoad()` stays locked while alias delete fails and unlocks once `resetKeyAndVerify()` returns `Ready`. | PASS (Robolectric SDK 34) |
| `keyRecreationFailureNeverFallsBackToPlaintext` | `KeyRecreationFailed` maps to `KEY_RECREATION_FAILED`, blocks `upsertProfile`, and writes no plaintext to `SharedPreferences`. | PASS (Robolectric SDK 34) |
| `prefsClearFailureLeavesOldStateAndCiphertextIntact` | Checked `commit()` returning `false` returns `PrefsClearFailed`, skips key deletion (`resetCallCount == 0`), and preserves original ciphertext. | PASS (Robolectric SDK 34) |

## Remaining Device Verification

Physical Android Keystore hardware invalidation (e.g., enrolling/removing lock-screen biometric credentials on API 24–36 devices) cannot be executed in this headless Robolectric JVM container and is tracked in `PENDING_VERIFICATION.md`.
