# Phase 5B.2-C — Privacy & Security Report

## Storage & Cryptographic Controls
- **Encryption:** Dedicated Android Keystore AES-256-GCM key (`shubhodaya_birth_profiles_v1`) encrypting the entire birth profile envelope into `shubhodaya_birth_profiles_enc`.
- **Zero Plaintext Fallback:** Every failure branch refuses plaintext writes.
- **Non-Destructive Failure Handling:** Transient Keystore outages, invalidated keys, auth tag failures, malformed ciphertext, and future schema versions preserve the existing encrypted blob on disk until retried or explicitly reset by user confirmation (`resetLockedStorage(userConfirmed = true)`).
- **Backup Exclusions:** Preserved from Phase 5B.2-B (`shubhodaya_birth_profiles_enc` excluded from Auto Backup & device transfer).
- **Log Hygiene:** No profile names, birth dates/times, coordinates, ciphertexts, keys, or tokens are logged.

## Account Deletion & Local Wipe Safeguards
- `AccountDeletionRepository.clearAllLocalData(context)` checks every `SharedPreferences.commit()` return value across all 11 preference stores and verifies Keystore key alias deletion.
- Incomplete local cleanup is surfaced honestly in `PrivacyAndDataDialogs.kt` with bilingual retry guidance.
- Server-side `delete-account` safeguards were NOT modified.

## Network, Cloud & Monetization Isolation
- `JanmaKundaliEngine` executes 100% offline on `Dispatchers.Default`.
- Zero birth profile or chart data is uploaded to AI Pandit, Supabase, analytics, or third-party servers.
- Zero ads or billing hooks on `MoreDestination.BIRTH_PROFILES` or `MoreDestination.JANMA_KUNDALI` (both included in `MainActivity` ad-protected destination set).

## Static Hygiene Verification
- `node .github/scripts/check_static_hygiene.mjs`: **PASS (0 findings)**.
- `node --test` security/backend suites: **36 / 36 PASS**.
