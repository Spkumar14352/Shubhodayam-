# Phase 5B.2-C — Implementation Summary

**Project:** Shubhodayam (`com.spk.shubhodaya`, `versionName = "1.0.0-rc1"`, `versionCode = 2`)  
**Baseline commit:** `8b086029d6796d66a09b8062dd5e6f0bcf2c5978` (local workspace is not a `.git` checkout; GitHub sync/CI unverified)  
**Scope:** Hardening of Phase 5B.2-B birth profile storage/deletion/provenance + offline-first Janma Kundali engine (D1 Rashi + Whole-Sign Houses) + South Indian Rashi chart UI + 28 independent NASA JPL Horizons DE441 reference fixtures + full QA verification.

## Delivered Modules

### Part A — Phase 5B.2-B Hardening
- `app/src/main/java/com/example/astrology/birthprofile/BirthProfileCipher.kt` — structured `CipherOutcome<T>` differentiating transient Keystore unavailability, permanently invalidated keys, auth/decryption failures, and malformed ciphertext; no secret/PII logging.
- `app/src/main/java/com/example/astrology/birthprofile/BirthProfilesRepository.kt` — preserves ciphertext on all error types (`hasLockedEncryptedData = true`), blocks mutating operations while locked, adds `retryLoadAsync()` and explicit `resetLockedStorageAsync(userConfirmed = true)`, locks future schema versions read-only, retains original blob on failed migrations, checks every `SharedPreferences.commit()` return value, guards duplicate saves via `Mutex` + `inFlightSaveIds`, and runs crypto/I/O on `Dispatchers.IO`.
- `app/src/main/java/com/example/data/repository/AccountDeletionRepository.kt` — returns `LocalDataCleanupResult(failedPrefs, keystoreKeyDeleted)`, verifies every `commit()` and Keystore deletion, and notifies listeners only when cleanup is complete.
- `app/src/main/java/com/example/screens/PrivacyAndDataDialogs.kt` — surfaces incomplete local cleanup honestly with bilingual retry messaging.
- `app/src/main/java/com/example/astrology/birthplace/BirthplaceModels.kt` & `BirthplaceCatalog.kt` — removed unsubstantiated `"2–5 km"` precision claim across all 47 entries; bumped `CATALOG_VERSION = "1.1.0-ap-ts-in"`.

### Part B & D — Janma Kundali Engine & Safety
- `app/src/main/java/com/example/astrology/kundali/KundaliModels.kt` — `GrahaId` (marking Rahu/Ketu `isPhysicalPlanet = false`), `GrahaMotionStatus`, `NakshatraLords` (Vimshottari 9-lord cycle), `AscendantCalculationResult`, `WholeSignHouse`, `UncertaintyAssessment`, `KundaliMethodInfo`, `JanmaKundaliChart`, `UnknownTimeBirthSummary`, `JanmaKundaliResult`, `ResponsibleAstrologyNotice`.
- `app/src/main/java/com/example/astrology/kundali/AscendantCalculator.kt` — Meeus Ch. 13 & Ch. 22 true obliquity + dominant nutation, `RAMC = normalize(gastHours * 15 + lon)`, quadrant-safe `atan2`, polar undefined guard (`|lat| >= 89.9°`), high-latitude warning (`|lat| >= 66.5°`).
- `app/src/main/java/com/example/astrology/kundali/JanmaKundaliEngine.kt` — offline Navagraha positions, Lagna, Whole-Sign houses, 5-point `APPROXIMATE` interval instability detection, 5-point `UNKNOWN` civil-date-span summary (never fabricates noon/midnight), blocking on historical pre-1906 review and unresolved time zones.

### Part C — UI & Navigation
- `app/src/main/java/com/example/screens/kundali/SouthIndianRashiChart.kt` — fixed-sign 4×4 ring D1 Rashi chart, Lagna double diagonal slashes + badge, multi-planet stacking, node `*` marker (never `(R)`), bilingual accessibility semantics.
- `app/src/main/java/com/example/screens/kundali/JanmaKundaliScreen.kt` — profile switcher, summary card, South Indian D1 chart, planetary positions table, Whole-Sign house table, calculation method/Mean Lahiri caveat card, uncertainty warnings, unknown-time summary, blocked state, and responsible astrology notice.
- `MainViewModel.kt`, `Enums.kt`, `MoreScreen.kt`, `BirthProfilesScreen.kt`, `BirthProfileEditorDialog.kt`, `MainActivity.kt` — async birth profile load/save/delete/reset, `Dispatchers.Default` Kundali computation with stale-chart invalidation, `MoreDestination.JANMA_KUNDALI` ad-protected navigation, and **View Chart** button on profile cards.

## Explicitly Excluded (Deferred)
D9 Navamsa, Bhava Chalit unequal houses, North Indian chart, Vimshottari Dasha/Antardasha, marriage compatibility, predictions, AI interpretations, cloud sync of birth data, ads on Kundali, and paid billing/remedies.

## Verification Snapshot
- Android unit/Robolectric tests: **53 suites, 302 tests, 0 failures, 0 errors, 0 skipped**
- `assembleDebug`: **PASS** (`44,881,687` bytes, SHA-256 `ec29d8f6e53a05e307a82d8567ee0885ffbfe16c2acd6bb95bf2b257b464e4d2`)
- `lintDebug`: **0 errors, 135 warnings, 2 hints**
- Node static hygiene: **0 findings**; Node backend/hygiene tests: **36 / 36 pass**
- `compile_applet`: **Build succeeded**

## Release Recommendation
**CONDITIONAL GO (Preliminary / Labeled Offline Beta Only)** — **NO-GO for unguarded production verification claim** until printed Indian Astronomical Ephemeris (IAE) Lahiri table cross-check, independent Ascendant table cross-check, and physical Android device runtime/screenshot checks are completed.
