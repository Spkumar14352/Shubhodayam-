# Shubhodayam — Phase 4D Implementation Report

## Overview

Phase 4D delivers **Offline Temple Directory, GIS Distance Discovery & Pilgrimage Planner** on top of the Phase 4C Shubhodayam codebase (`com.spk.shubhodaya`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`). All existing Phase 1–4C features, Temple Teal & Gold Material 3 styling, bilingual Telugu/English UI, signing configs, and AdMob test/prod separation are preserved.

## Implemented Features

1. **Offline Bilingual Temple Catalog (`TempleCatalog.kt`):**
   - **24 major temples** — **12 Andhra Pradesh** and **12 Telangana** — with WGS-84 coordinates, Telugu & English names/districts/towns/significance/festivals/visiting guidance, deity & heritage categories, and official `https://` source references.
   - Built-in `validateCatalog()` verifying unique IDs, WGS-84 bounds, bilingual completeness, and valid `https://` source URLs.
   - Unicode NFC-normalized bilingual search and multi-dimensional filtering (state, deity, favorites, visited, straight-line radius `50 km`/`150 km`/`300 km`/all, sort by nearest or A–Z).
2. **GIS Distance Engine (`GeoDistanceEngine.kt`):**
   - Pure Kotlin great-circle **Haversine** distance (`EARTH_RADIUS_KM = 6371.0088`), coordinate validation, initial compass bearing, bilingual 8-wind cardinal direction labels, unit-aware distance formatting (`m` / `km`), nearest-temple ranking, greedy nearest-neighbor **straight-line** route ordering (`optimizeStopOrder`), total route straight-line km, and zero-permission `geo:` / HTTPS Maps URL builders.
3. **Local-Only Persistence (`TempleUserRepository.kt`, `PilgrimagePlannerRepository.kt`):**
   - `shubhodaya_temple_prefs` (favorites, visited ISO dates, personal notes capped at 500 chars) and `shubhodaya_pilgrimage_prefs` (multi-stop plans, target dates, notes, stop reorder, visited progress, bilingual itinerary share formatter).
   - Both files are excluded automatically from Android cloud backup via the strict `backup_rules.xml` allowlist. Resilient to corrupt JSON, duplicate IDs, and stale temple IDs.
4. **Temple Discovery, Detail & Pilgrimage UI (`TempleDirectoryScreen.kt`, `TempleDetailScreen.kt`, `PilgrimagePlannerScreen.kt`, `TempleIntentsHelper.kt`, `HomeTempleDiscoveryCard.kt`):**
   - Zero-permission reference city selector (defaults to user's selected city; no GPS permissions added).
   - External map pin (`geo:` with HTTPS fallback), directions, official portal links, and Sharesheet export with graceful `ActivityNotFoundException` handling.
   - Nearby Temples carousel calculated via Haversine from each temple.
   - Home dashboard section `HomeSectionId.TEMPLE_DISCOVERY` (auto-migrated into existing layouts by `HomeDashboardConfig.normalized()`), showing the 2 nearest shrines, saved/visited counts, and quick links.
   - Interstitial ads suppressed on `MoreDestination.TEMPLES` and `MoreDestination.PILGRIMAGE_PLANNER`.
5. **Phase 4C Pending Bug Fixes:**
   - Resolved all 3 remaining `UseKtx` Lint warnings in `Phase4CReminderWorker.kt` (migrated to `androidx.core.content.edit`).

## Backend Change Summary

No Supabase database or Edge Function changes required for this phase.
