# Phase 5B.2-C.1 Implementation Summary

- **Application:** Shubhodayam (`com.spk.shubhodaya`, `versionName = "1.0.0-rc1"`, `versionCode = 2`)
- **Baseline Commit:** `53fa7b55da50aeff5fdc94fb07a115f50d2b7034` (Phase 5B.2-C)
- **Date:** 2026-12-24
- **Scope Status:** **Phase 5B.2-C.1 complete — stopped before Phase 5B.2-D.**

## Summary of Changes

1. **Keystore Recovery Hardening (`KEYSTORE_RECOVERY_REPORT.md`)**
   - Added `sealed interface KeyRecoveryResult` (`Ready`, `AliasDeleteFailed`, `KeyRecreationFailed`, `KeyVerificationFailed`) and `resetKeyAndVerify()` to `BirthProfileCipher.kt`.
   - `AndroidKeystoreBirthProfileCipher.resetKeyAndVerify()` deletes alias `shubhodaya_birth_profiles_v1` if present, generates a fresh 256-bit AES/GCM/NoPadding key, and verifies encrypt→decrypt roundtrip via probe `"shubhodaya_ks_probe_v1"`.
   - Updated `BirthProfilesRepository.kt` with `StorageError.KEY_RESET_FAILED`, `StorageError.KEY_RECREATION_FAILED`, `ResetStorageResult`, `resetLockedStorageDetailed(userConfirmed)`, and guarded `retryLoad()` so blank prefs after a partial key failure cannot silently unlock storage without verifying Keystore recovery.
   - Added bilingual recovery strings in `BirthProfilesScreen.kt`.

2. **Bounded Interval Uncertainty Analysis (`UNCERTAINTY_VALIDATION_REPORT.md`)**
   - Replaced 5-point sampling in `JanmaKundaliEngine.kt` with `IntervalBoundaryAnalyzer.kt` (adaptive sub-interval stepping, wraparound-safe unwrapped angular deltas, `16.0°/day` lunar speed upper bound, `0.05°` safety margin / `0.1°` exact guard, recursive bisection to `<= 15 s`).
   - Added `BoundaryStability` (`STABLE`, `CHANGES`, `UNCERTAIN`, `UNAVAILABLE`), `BoundaryTransition`, `candidatePadas`, and `isDefiniteChart` to `KundaliModels.kt`.
   - Updated `JanmaKundaliScreen.kt` with a prominent non-definite banner for `APPROXIMATE` birth times, stability badges on summary metrics, and UTC transition windows inside `UncertaintyWarningsCard`.

3. **Independent Accuracy Validation & Arctic Lagna Fix (`INDEPENDENT_ACCURACY_REPORT.md`)**
   - Fetched live public NASA JPL Horizons DE441 references (`tools/fetch_phase5b2c1_independent_refs.py` → `app/src/test/resources/astrology/phase5b2c1_independent_validation_refs.json`): 15 lunar osculating node (`OM`) epochs (1950–2030) and 6 topocentric airless geometric sunrise instants across equatorial, mid-latitude (N/S), and Arctic sites.
   - **Critical defect discovered & fixed:** In `AscendantCalculator.kt`, the naive `atan2(cos θ, -(sin ε tan φ + cos ε sin θ))` formula returned the *Descendant* (`179.96°` off) inside the Arctic Circle (`Tromsø, 69.65°N`). Added rising-vs-setting branch disambiguation via altitude derivative sign (`sin(RAMC - RA(λ)) < 0`); Tromsø error dropped from `179.95994°` to **`0.04006°`**, while all 5 low/mid-latitude sites matched within **`0.00017° – 0.00179°` (`0.61″ – 6.44″`)**.
   - Compared Mean Lahiri (`IAU 1976`) vs `IAU 2006` precession and proper-motion-propagated Hipparcos Spica (`1950–2050`).

4. **Birthplace Source Audit (`BIRTHPLACE_SOURCE_REGISTER.md`)**
   - Audited all 47 entries via live public Wikipedia/Wikidata APIs (`tools/audit_birthplaces_wikidata.py`).
   - Enriched `BirthplaceModels.kt` & `BirthplaceCatalog.kt` (bumped to `1.2.0-ap-ts-in`) with per-entry `recordId` (Wikidata CC0 Q-ID), `sourceUrl`, `verifiedDate`, `coordinateConvention`, `precisionNote`, and `verificationStatus`.
   - Result: **45 `VERIFIED_CROSSCHECKED`**, **2 `DISCREPANCY_FLAGGED`** (`in_ap_visakhapatnam`: 7.850 km; `in_dl_delhi`: 16.256 km — preserved honestly, not silently overwritten), **0 `UNVERIFIED`**.

5. **GitHub CI Stabilization (`CI_STABILIZATION_REPORT.md`)**
   - Added `.github/scripts/prefetch_robolectric_sdks.sh` (bounded retries + SHA-512 verification for the 4 exact Robolectric SDK sets: API 24, 25, 33, 34).
   - Updated `.github/workflows/android.yml` with `actions/cache@v4`, checksum-verified prefetch before unit tests, and distinct `[NETWORK/MAVEN_FETCH]` vs `[TEST_ASSERTION_OR_RUNTIME]` error tags. Zero tests skipped or weakened.

## Verification Snapshot

- **Android Unit & Robolectric Tests:** **54 suites, 311 tests, 0 failures, 0 errors, 0 skipped** (302 baseline + 9 new C.1 tests).
- **Debug APK (`app-debug.apk`):** **44,881,687 bytes**, SHA-256 `412e23d49e10a8d83008cae36f0a6e9ad57570fbd1c37c44fdad7f5974d70a53`.
- **Android Lint (`lintDebug`):** **0 errors, 135 warnings, 2 hints**.
- **Static Hygiene Scan:** **0 findings**.
- **Backend / AI Proxy / Live-Status / Hygiene Node Tests:** **36 / 36 PASS**.
- **AI Studio Build (`compile_applet`):** **Build succeeded**.

## Out-of-Scope Confirmation

- No Supabase schema, secret, or Edge Function modifications were made.
- No D9 Navamsa, Bhava Chalit, Vimshottari Dasha, marriage compatibility, paid APIs, or subscriptions/billing were added.
