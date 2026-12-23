# Shubhodayam — Phase 4E GIS Data Quality Report

## Spatial Engine Audit & Corrections
- **Formula:** Great-circle Haversine distance (`EARTH_RADIUS_KM = 6371.0088`) and initial compass bearing on WGS-84 coordinates.
- **Invalid Coordinate Handling (Fixed):**
  - `haversineKm()` and `bearingDegrees()` return `null` (never `0.0`) for `NaN`, infinite, or out-of-range latitude/longitude values.
  - `rankTemples()` returns empty list on invalid origin and excludes invalid-coordinate entries.
  - `optimizeStopOrder()` preserves unplaceable/invalid stops at the tail instead of ranking them at `0 km`.
  - `totalStraightLineKm()` skips invalid stops cleanly.
- **Determinism (Fixed):** `rankTemples()`, `optimizeStopOrder()`, and `TempleCatalog.filterAndSort()` break ties deterministically by `temple.id`.
- **Antimeridian & Boundary Verification:** Verified ~111 km across 180° meridian (`0.0, 179.5` → `0.0, -179.5`), exact `0.0 km` identity, and Hyderabad→Yadadri / Hyderabad→Tirumala straight-line sanity bounds.
- **Honest Route Disclosure:** Both UI and share text state that Pilgrimage Planner stop ordering uses a **greedy straight-line (Haversine) heuristic**, NOT road-driving distance or optimal route optimization.

## Coordinate Provenance & Honesty Policy
- **Total Catalog Entries:** `24` (`12` Andhra Pradesh, `12` Telangana), all within AP/TS bounding box (`12.0..20.0°N`, `76.0..85.0°E`).
- **Existing IDs Preserved:** All `24` Phase 4D temple IDs preserved unchanged.
- **Verification Honesty:**
  - `coordinateAccuracy = CoordinateAccuracy.APPROXIMATE_TOWN`
  - `locationVerificationStatus = LocationVerificationStatus.APPROXIMATE`
  - `uncertaintyMeters = 1500` (offline regional town/shrine reference estimate)
  - `sourceVerifiedDateIso = null` (live HTTP/field entrance-pin verification was **Not Executed** inside this offline build container; previous hardcoded `"2026-12-22"` review label removed).
  - Official URLs pass strict `GeoDistanceEngine.isValidHttpsUrl()` syntax validation (`https://` + non-empty host), which is explicitly distinguished from live reachability checks.
- **UI Warning:** `TempleDetailScreen` displays an approximate pin-accuracy notice reminding devotees to confirm the exact entrance pin in their maps app before traveling.
