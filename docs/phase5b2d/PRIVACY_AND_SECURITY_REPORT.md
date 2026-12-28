# Privacy and Security Report

## Encrypted Storage & Keystore Reboot Durability
- **Alias / Cipher:** Dedicated Android Keystore AES-256-GCM key (`BirthProfilesRepository`). Never falls back to plaintext storage.
- **No Silent Data Loss:** Temporary Keystore errors, invalidated keys, auth failures, malformed ciphertext, and unsupported schemas preserve existing ciphertext on disk.
- **Phase 5B.2-D Reboot Recovery Fix:** Partial reset failures (`AliasDeleteFailed`, `KeyRecreationFailed`, `KeyVerificationFailed`) now persist **two non-PII marker keys** in `SharedPreferences` via checked `commit()`:
  - `pending_keystore_reset_v1` (Boolean)
  - `pending_keystore_reset_reason_v1` (enum name only)
  - Verified by `Phase5B2DNavamsaBhavaTest.partialKeystoreResetFailurePersistsAcrossSimulatedProcessRestartAndReboot`: constructing a brand-new `BirthProfilesRepository` over the same `SharedPreferences` keeps storage locked with `KEY_RESET_FAILED` until `retryLoad()` completes key recovery and clears the marker.

## Data Minimization & Offline Guarantee
- **Zero Network Calls for Astrology:** D1 Rashi, D9 Navamsa, Bhava, Graha Details, and uncertainty analysis run **100% offline on device**.
- **No Leaks:** Birth profiles, dates, times, coordinates, D1/D9 charts, and Bhava houses are **never** sent to Supabase, Gemini/AI Pandit, analytics, ads, or logs.
- **Responsible Astrology Notice:** Bilingual disclaimer displayed persistently on `JanmaKundaliScreen`, explicitly stating astrology is a belief system and omitting predictions, doshas, remedies, medical, financial, or fear-based claims.

## Automated Security Hygiene & Backend Contract Checks
- `node .github/scripts/check_static_hygiene.mjs`: **0 findings (PASS)**.
- `node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs .github/scripts/check_static_hygiene.test.mjs`: **36/36 PASS**.
- No `AndroidManifest.xml` permissions added. No secrets modified. No Supabase changes made.
