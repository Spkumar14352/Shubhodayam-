# Phase 5B.2-D Implementation Summary

**Project:** Shubhodayam (`com.spk.shubhodaya`, `versionName = "1.0.0-rc1"`, `versionCode = 2`)  
**Phase:** 5B.2-D — Navamsa, Bhava & Advanced Astrology Charts  
**Baseline:** Phase 5B.2-C.1 (`fa71d3ef2f5d61f5680b1ddb030188b648946d06`, 54 suites / 311 Android tests)  
**Outcome:** All Phase 5B.2-D modules, 6-tab accessible UI, independent reference fixtures, tests, and baseline hardening completed and verified locally. **Stopped cleanly after 5B.2-D** (no Dasha, compatibility, AI interpretations, or monetization started).

## Delivered Scope
1. **Baseline Hardening (C.1 Follow-Up):**
   - `BirthProfilesRepository.kt`: Persists `pending_keystore_reset_v1` and `pending_keystore_reset_reason_v1` (zero PII) so partial Keystore alias deletion or key recreation failures remain locked and recoverable across process restarts and device reboots.
   - `BirthChartReadinessValidator.kt`: Validates IANA timezone IDs *before* returning `BirthTimeUnknown`.
   - `JanmaKundaliEngine.kt`: Blocks unverified pre-1906 India dates inside `buildUnknownTimeSummary()`.
2. **D9 Navamsa Engine (`NavamsaCalculator.kt`):**
   - Traditional Parashari `3°20′` (`30.0 / 9.0°`) subdivisions (`RULE_ID = "PARASHARI_D9_MOVABLE_FIXED_DUAL"`).
   - Movable (same sign), Fixed (9th sign), Dual (5th sign) start rules; D9 Lagna + all 9 Grahas (Mean Rahu/Ketu); zodiac wraparound; multi-planet occupancy; Vargottama identification.
   - Explicitly labeled as derived traditional classification — **not** physical astronomical coordinates.
3. **Extended Uncertainty Engine (`IntervalBoundaryAnalyzer.kt`):**
   - Independent `analyzeNavamsaInterval()`, `bisectD9LagnaTransition()`, `isD9LagnaCoordinateSensitive()`, fast-step angular jump guard (`>= 0.85 × 3°20′`), and `3′` (`0.05°`) D9 boundary margins.
   - D9 stability is evaluated separately from D1 stability; `isDefiniteD9Chart` blocks definite labeling whenever D1 or D9 is unstable or centroid-sensitive.
4. **Bhava Architecture (`BhavaCalculator.kt`):**
   - Strictly separates (1) Whole-Sign Houses, (2) Equal Houses (`Asc = 1st house starting cusp`), (3) Equal-Span Bhava Chalit (`Asc = 1st Bhava Madhya`, `±15°` Sandhis — explicitly **not** Sripati), and (4) `SRIPATI_UNEQUAL` marked **`UNAVAILABLE`**.
   - Includes astronomical Midheaven (MC) reference calculation (Meeus Ch. 13).
5. **Traditional Graha Details (`GrahaClassificationTable.kt`):**
   - Rashi lord, Nakshatra lord, Pada, D9 Navamsa Rashi/part, Vargottama, motion status/speed, and classical sign dignities for the 7 physical planets.
   - Rahu & Ketu explicitly receive `null` exaltation/debilitation, empty own-sign set, and `NOT_APPLICABLE_NODE`. No numerical strength scores or predictions.
6. **6-Tab Accessible UI (`SouthIndianRashiChart.kt`, `JanmaKundaliTabs.kt`, `JanmaKundaliScreen.kt`):**
   - Generalized `SouthIndianChartGrid(...)` powering both D1 Rashi and D9 Navamsa fixed-sign 4×4 ring charts.
   - Scrollable 6 tabs (`heightIn(min = 48.dp)`, bilingual Telugu/English, unique `testTag`s): `Overview`, `D1 Rashi`, `D9 Navamsa`, `Bhava`, `Graha Details`, `Methods`.
7. **Convention-Versioned Cache Invalidation (`KundaliModels.kt`, `MainViewModel.kt`):**
   - `KundaliMethodInfo.CONVENTION_VERSION = "5b2d-v1"` tracked on `KundaliUiState.Loaded` to invalidate stale cached charts on convention or profile changes.
8. **Independent Synthetic Reference Fixtures & Automated QA:**
   - `tools/generate_phase5b2d_reference_fixtures.py` → `app/src/test/resources/astrology/phase5b2d_reference_fixtures.json`.
   - `Phase5B2DNavamsaBhavaTest.kt` (+12 tests; total **55 suites, 323 tests, 0 failures, 0 errors, 0 skipped**).

## Release Readiness Verdict
- **Internal Beta / Preliminary QA:** **GO**
- **Unlabelled Final Production Astrology Accuracy:** **NO-GO** until printed Indian Astronomical Ephemeris (IAE) Lahiri table sign-off, Sripati unequal-cusp verification (if desired later), and physical-device Keystore hardware recovery tests are completed.
