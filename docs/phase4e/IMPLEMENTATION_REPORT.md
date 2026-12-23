# Shubhodayam — Phase 4E Implementation Report

**Phase:** 4E — Full Application Integration, Quality Engineering, Performance Optimization & Release Stabilization  
**Application ID:** `com.spk.shubhodaya`  
**Baseline Reference Commit:** `dcf23ac0e554d40f96b0bac28fdd06abcd179f06`  
**Scope Policy:** Stabilization only. No unrelated major features added. **Phase 5 not started.**

## Summary of Implemented Phase 4E Stabilization Changes

### 1. GIS Engine & Spatial Safety Hardening
- **`GeoDistanceEngine.kt`**:
  - `haversineKm()` and `bearingDegrees()` now return `Double?` (`null` on `NaN`, infinite, or out-of-range WGS-84 coordinates) instead of returning `0.0`.
  - `rankTemples()` validates both origin and temple coordinates, excludes invalid entries, and applies deterministic tie-breaking (`thenBy { it.temple.id }`).
  - `optimizeStopOrder()` separates unplaceable/invalid stops to the tail instead of sorting them as `0 km` away and applies deterministic ID tie-breaking.
  - `totalStraightLineKm()` skips invalid coordinates and guards against invalid origin coordinates.
  - `buildGeoUri()`, `buildDirectionsWebUrl()`, and `buildMapPinWebUrl()` return `String?` (`null` for invalid coordinates).
  - Added strict `isValidHttpsUrl()` checking HTTPS scheme and non-empty host.
- **`TempleIntentsHelper.kt`**:
  - Validates coordinates and HTTPS URLs before dispatching external map, directions, or official portal intents, showing localized fallback errors instead of launching malformed URIs.

### 2. Temple Catalog Provenance & Discovery Enhancements
- **`TempleModels.kt`**:
  - Added `CoordinateAccuracy` (`EXACT_PIN`, `APPROXIMATE_TOWN`, `UNVERIFIED`), `LocationVerificationStatus` (`SOURCE_VERIFIED`, `APPROXIMATE`, `UNVERIFIED`), `alternateNamesTe/En`, `verifiedAddressTe/En`, `coordinateSource`, `uncertaintyMeters`, `sourceVerifiedDateIso: String? = null`, `lastReviewedIso: String? = null`, `linkedDevotionalIds`, and `linkedPoojaId`.
  - Added `recentlyViewedIds: List<String>` to `TempleUserState` (`schemaVersion = 2`) with seamless v1→v2 migration.
- **`TempleCatalog.kt`**:
  - Preserved all 24 existing AP/TS temple IDs (12 AP + 12 TS).
  - Enriched all 24 entries via an initialized `enrichmentById` map with Telugu/English alternate names, honest `APPROXIMATE_TOWN` / `APPROXIMATE` provenance (`sourceVerifiedDateIso = null` because live HTTP/field checks are not run inside this offline build container), and real cross-links into `DevotionalCatalog` and `PoojaCatalog`.
  - Added `districts(stateFilter)`, `districtFilter`, and `categoryFilter` to `filterAndSort()`.
  - Updated `validateCatalog()` to enforce `isValidHttpsUrl()`, non-blank `coordinateSource`, and positive `uncertaintyMeters`.
- **`TempleUserRepository.kt`**:
  - Upgraded to `SCHEMA_VERSION = 2` with seamless v1 migration.
  - Added bounded MRU `recordTempleViewed()` (`MAX_RECENT_HISTORY = 20`), `clearTempleHistory()`, and strict ISO validation on visited dates.

### 3. Pilgrimage Planner Validation, Privacy & Calendar Integration
- **`PilgrimagePlannerRepository.kt`**:
  - Added strict `validateOptionalDateIso()` (regex + `LocalDate.parse` round-trip check), rejecting invalid calendar dates (`"2027-02-30"`, `"2027-13-01"`, `"abc"`) on create/update and clearing malformed legacy dates on load without losing saved plans.
  - Excluded private plan notes and stop notes from `formatShareItinerary()` by default (`includeNotes: Boolean = false`).
  - Clarified share and UI disclosures that route ordering is a **greedy straight-line (Haversine) heuristic**, not an optimal road route.
  - Added deterministic `buildReminderEvent()` creating a `PersonalEvent` (`id = "pilgrimage_<planId>"`) with private notes omitted.
- **`PilgrimagePlannerScreen.kt` / `TempleDirectoryScreen.kt` / `TempleDetailScreen.kt` / `MainViewModel.kt` / `MoreScreen.kt` / `MainActivity.kt`**:
  - Added district & category filter chips, recently viewed strip + Clear History button, linked devotional prayer chips, linked Pooja Vidhanam button, honest coordinate accuracy/uncertainty notice, inline target-date validation, privacy-first share confirmation dialog, and Add Visit Reminder button wired to Calendar & Reminder Center.

### 4. Reminder Scheduling Drift & Lock-Screen Privacy Fixes
- **`DailyMorningReminderWorker.kt`, `FestivalReminderWorker.kt`, `Phase4BReminderWorker.kt`, `Phase4CReminderWorker.kt`**:
  - Converted all four from fixed 24-hour `PeriodicWorkRequestBuilder` to DST-safe self-rescheduling `OneTimeWorkRequestBuilder` (matching `RahuKalamReminderWorker`), recalculating the next local occurrence after every run while preserving zero exact-alarm permissions.
  - Replaced legacy `.edit()...apply()` calls with `androidx.core.content.edit`.
  - Fixed `Phase4CReminderWorker` deduplication key to include `advanceOffsetDays` (`evt|<id>|<date>|offset_<n>`) so an advance-day notification never suppresses the same-day reminder, and added safe ISO date extraction for pruning.
  - Added cross-worker festival-day deduplication between `Phase4BReminderWorker` (`KEY_LAST_FEST_DAY_DATE`) and `Phase4CReminderWorker`.
- **`LocalNotificationScheduler.kt`**:
  - Applied `NotificationCompat.VISIBILITY_PRIVATE` + generic localized `setPublicVersion(...)` to both `showPersonalEventReminder()` and `showMorningPanchangNotification()` so family names, personal event titles, and selected Rasi horoscope details are hidden on lock screens.

### 5. Security Hardening & Actionable Lint Cleanup
- **`NewsScreen.kt`**: Hardened in-app WebView with `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW` and `safeBrowsingEnabled = true` on API 26+.
- **`PanchangScreen.kt`**: Replaced boxed `mutableStateOf` primitives with `mutableIntStateOf` / `mutableFloatStateOf` (reducing `AutoboxingStateCreation` hints from 4 to 1).
- Total Lint warnings reduced from **132 → 123** (`UseKtx` **66 → 54**), hints reduced from **4 → 1**, errors remain **0**.

## Verification Snapshot
- `assembleDebug`: **PASS** (0 errors, 0 Kotlin warnings, `34,639,212` bytes / `33.03 MiB`, 17 DEX, SHA-256 `0fec0a9097981b908259846c61dbcbc1ffae3fe2f8c1d4d2220a7e07f7d0a3df`)
- `testDebugUnitTest`: **PASS** (**37 suites, 196 tests, 0 failures, 0 errors, 0 skipped**)
- `lintDebug`: **PASS** (**0 errors, 123 warnings, 1 hint**)
- `node --test supabase/tests/backend_contracts.test.mjs`: **PASS** (**6/6**)
- Live Supabase verification: **Not Executed** (no live admin credentials in container)
- Physical device / streaming emulator QA: **Not Executed** (no ADB/emulator access in container)
- GitHub push & remote CI: **Pending** (no `.git` remote in container; use inline GitHub sync action)
