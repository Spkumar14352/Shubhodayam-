# Phase 5A.3-C — Implementation Summary

**Feature:** GPS Location Intelligence & Nearby Temple Discovery  
**App:** Shubhodayam (`com.spk.shubhodaya`, `1.0.0-rc1`, `versionCode = 2`)  
**Scope:** Location intelligence and GIS improvements only. Live TV (Phase 5A.3-A), AI Vedic Pandit (Phase 5A.3-B), Panchangam/festivals, Splash screen, Greeting Cards & sharing, devotional content, news/cricket, auth, account deletion, and AdMob remain preserved.

## What Was Implemented

1. **Foreground-Only Android Location Provider (Zero Play Services Dependency)**
   - Added `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` to `app/src/main/AndroidManifest.xml` (no `ACCESS_BACKGROUND_LOCATION`, no background tracking).
   - Added `LocationModels.kt`, `AndroidLocationProvider.kt` (pure `LocationManager` + `LocationManagerCompat.getCurrentLocation` + `CancellationSignal`, works offline and without Google Play Services), and pure-Kotlin testable `TempleLocationCoordinator.kt`.
   - Supports approximate (default) and precise one-time foreground retrieval, explicit refresh, bounded timeout (`10s`), cancellation, coordinate validity checks, freshness validation (`15 min`), and graceful fallback when location services are disabled or unavailable.

2. **Verified City Catalogue Expansion (14 → 28 Entries)**
   - Preserved all 14 existing cities verbatim and added 14 verified Andhra Pradesh & Telangana district headquarters/major towns (`Ongole`, `Kadapa`, `Srikakulam`, `Vizianagaram`, `Eluru`, `Machilipatnam`, `Narasaraopet`, `Anantapur`, `Chittoor`, `Nandyal`, `Khammam`, `Nizamabad`, `Karimnagar`, `Adilabad`).
   - Added bilingual Telugu/English district metadata, aliases, source attribution, offline `CityData.search(query)`, and offline `CityData.findNearestCity(lat, lon, maxDistanceKm = 35.0)`.
   - Upgraded `CityPickerDialog` with offline search across all 28 cities.

3. **GIS Engine & Privacy-Safe Navigation Helpers**
   - Extended `TempleRadiusFilter` with `KM_5`, `KM_10`, `KM_25`, `KM_50`, `KM_100`, `KM_150`, `KM_300`, `ALL` (preserving existing enum entries).
   - Added `roundDistanceKm`, `formatDistanceAccuracy`, `isOriginFresh`, and `formatFreshnessLabel` in `GeoDistanceEngine.kt`.
   - Updated `TempleIntentsHelper.openDirections` to prefer `com.google.android.apps.maps` with browser fallback on `ActivityNotFoundException` using destination-only HTTPS URLs (never passing user origin coordinates).

4. **Strict Separation of Panchangam City & Temple Discovery Origin**
   - Device GPS fixes remain strictly **in memory** inside `TempleLocationCoordinator` / `MainViewModel`.
   - `UserPreferencesRepository` persists only non-coordinate city IDs (`temple_origin_city_id`, `recent_location_ids`, max 5).
   - Changing Temple Discovery origin never silently changes the Panchangam city; users have an explicit `"Use <City> for Panchangam too"` button when a manual city differs.

5. **UI & UX Upgrades (Ad-Free, Bilingual Telugu & English)**
   - Created `SmartLocationSelectorDialog.kt` (Approximate/Precise toggle, Use Current Location, Refresh, Cancel, offline search across 28 cities, Recent Locations chips, Reset, and explicit Panchangam sync option).
   - Created `ForegroundLocationFlow.kt` (explicit user-triggered rationale dialog before permission launcher, plus recovery banners for denied, permanently denied, services disabled, timeout, provider unavailable, and stale fix).
   - Upgraded `TempleDirectoryScreen.kt` with **Nearby**, **All Temples** (default), and **Favorites** tabs, active origin banner with accuracy/freshness labels, all radius chips (`5–300 km + All`), offline 24-temple catalogue disclosure, and `"Increase Radius"` empty-state CTA.
   - Updated `TempleDetailScreen.kt`, `PilgrimagePlannerScreen.kt`, `HomeTempleDiscoveryCard.kt`, `HomeScreen.kt`, `MoreScreen.kt`, and `MainActivity.kt` to consume the active `TempleDiscoveryOrigin`.
   - Updated `formatPlanShareText` so device GPS shares `"Current Location"` without printing raw coordinates.

6. **CI Static Hygiene & Automated Tests**
   - Added `ALLOWED_FOREGROUND_LOCATION_PERMISSIONS` (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`) and explicitly disallowed `ACCESS_BACKGROUND_LOCATION` and `ACCESS_MEDIA_LOCATION` in `.github/scripts/check_static_hygiene.mjs` with regression tests in `.github/scripts/check_static_hygiene.test.mjs`.
   - Added `Phase5A3CLocationIntelligenceTest.kt` (9 deterministic JVM tests).

## Verification Status Summary
- Node hygiene & backend contracts: **All passing** (`7/7` hygiene tests, `0` repo findings, `9/9` contracts, `12/12` live-status, `8/8` ai-proxy).
- Android unit tests: **49 suites / 272 tests / 0 failures / 0 errors**.
- Debug APK build: **`44,881,569` bytes (`42.80 MiB`)**, `SHA-256: 87f4cde9b16910a4c8b295725ff6bc740a0e6c1a315dec4c82bdb608296ebe3b`, `8/8` `.so` uncompressed.
- Android lint (`lintDebug`): **0 errors, 130 warnings, 1 hint**.
- Physical-device GPS hardware verification: **PENDING** (no emulator/ADB/GPS available in container).
