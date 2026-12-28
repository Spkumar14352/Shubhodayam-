# Phase 5B.2-E — Implementation Summary

**Project:** Shubhodayam (`com.spk.shubhodaya`, `versionName = "1.0.0-rc1"`, `versionCode = 2`)
**Baseline Commit:** `1b3419b1fe57dabc0c86b6b887c0c27f6d4ed6f` (Phase 5B.2-D: 55 suites, 323 tests)
**Scope:** Vimshottari Dasha (Mahadasha, Antardasha, Pratyantardasha), Dasha uncertainty, Gochara planetary transit intelligence, neutral Saturn transit classification, baseline Keystore/D9/birthplace hardening, Compose UI tabs, independent Python fixtures, and regression tests.

## Delivered Modules

1. **Part A — Baseline Hardening:**
   - `BirthProfilesRepository.kt`: Checked durable pending-reset marker persistence (`KEY_PENDING_KEYSTORE_RESET`, `KEY_PENDING_KEYSTORE_REASON`) *before* mutating the Android Keystore alias, plus checked marker cleanup and `ResetStorageResult.MarkerPersistFailed`.
   - `BirthplaceModels.kt`, `BirthplaceCatalog.kt`, `BirthplacePickerDialog.kt`, `BirthProfileEditorDialog.kt`: Added explicit `uncertaintyRadiusKm` centroid metadata (Visakhapatnam `8.0 km`, Delhi `17.0 km`), WGS-84 spherical km→degree scaling, and **no-GPS manual coordinate refinement** (`birth_profile_refine_coords_btn`).
   - `KundaliModels.kt`, `IntervalBoundaryAnalyzer.kt`, `JanmaKundaliEngine.kt`: Full 9-Graha D9 interval uncertainty tracking (`d9PlanetStabilities`, `d9PlanetMotionStatuses`), bumped `KundaliMethodInfo.CONVENTION_VERSION` to `"5b2e-v1"`.

2. **Parts B–D — Vimshottari Dasha Engine (`com.example.astrology.dasha`):**
   - `DashaModels.kt`: Explicit `DashaYearConvention` (`MEAN_JULIAN_365_25`, `SAVANA_360`, `MEAN_TROPICAL_365_2422`), `VimshottariSequence`, `DashaPeriod`, `BirthDashaBalance`, `DashaUncertaintyReport`, `DashaTimeline` (`5b2e-vimshottari-v1`), `VimshottariDashaResult`.
   - `VimshottariDashaCalculator.kt`: `BigDecimal` + exact integer-second half-open `[startUtc, endUtc)` arithmetic, 120-year exact cycle coverage (10th closing segment when birth Mahadasha is partial), and nested Antardasha/Pratyantardasha partitioned from the **unclamped** theoretical parent period.
   - `DashaUncertaintyEvaluator.kt`: Exact, Approximate (full interval scan, candidate starting lords, Mahadasha date-range envelopes), Unknown birth time (no noon/midnight invention, no personalized dates), and pre-1906 India block.

3. **Part E — Gochara Planetary Transits (`com.example.astrology.transit`):**
   - `TransitModels.kt`: Strictly separated `MOON_RELATIVE` vs `LAGNA_RELATIVE` frames, `TransitGrahaPosition`, `TransitEvent`, neutral `SaturnTransitClassification`, `TransitSnapshot` (`5b2e-transit-v1`), `TransitEventSearchResult`.
   - `PlanetaryTransitEngine.kt`: Offline Navagraha snapshot, bounded adaptive event search (`<= 730 days`) with bisection refinement (`<= 60 s` inner/fast, `<= 180 s` outer), retrograde repeat flagging, and cooperative cancellation.

4. **Part F — Compose UI & ViewModel Integration:**
   - `DashaTimelineScreen.kt`, `PlanetaryTransitsScreen.kt`, updated `JanmaKundaliTabs.kt`, `JanmaKundaliScreen.kt`, `MainViewModel.kt`, `MoreScreen.kt`, `MainActivity.kt`.
   - Added `DASHA` (`మహాదశ`) and `TRANSITS` (`గ్రహ గోచారం`) tabs, bilingual English/Telugu copy, year convention chips, expandable Antardasha/Pratyantardasha hierarchy, unknown-time & empty-profile general transit access, and cancellable transit event search.

## Out-of-Scope Confirmation
Stopped strictly after Phase 5B.2-E. No marriage compatibility, AI interpretations, PDF reports, ads, payments, subscriptions, paid astrology APIs, Google Maps/Routes APIs, or Supabase modifications were introduced.
