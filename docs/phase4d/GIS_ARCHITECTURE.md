# Shubhodayam — Phase 4D GIS Architecture

## Design Principles

- **Zero Mandatory Location Permissions:** No `ACCESS_FINE_LOCATION` or `ACCESS_COARSE_LOCATION` permissions are declared or requested. Distance discovery runs purely from the user's chosen reference city (`CityData.cities`) — fully offline and Play Store privacy-minimal.
- **Deterministic On-Device Math:** All calculations live in `com.example.data.temple.GeoDistanceEngine` with zero external geocoding APIs or paid routing keys.
- **Transparent Distance Labeling:** Every UI badge, detail card, planner summary, and shared itinerary explicitly notes that values are **straight-line (Haversine)** distances and not road-driving distances or travel times.

## Core Algorithms

1. **Haversine Formula (`haversineKm`):**
   - Uses mean Earth radius `R = 6371.0088 km` on validated WGS-84 coordinates (`lat ∈ [-90, 90]`, `lon ∈ [-180, 180]`).
   - Returns `0.0` safely for identical coordinates or invalid/NaN inputs.
2. **Initial Compass Bearing (`bearingDegrees` & `cardinalDirection`):**
   - Computes forward azimuth in `[0, 360)` and maps into 8 bilingual sectors (`N/NE/E/SE/S/SW/W/NW` and Telugu equivalents).
3. **Straight-Line Route Ordering (`optimizeStopOrder`):**
   - Greedy nearest-neighbor heuristic starting at the reference city coordinates and iteratively selecting the closest unvisited temple stop.
   - Reordering never drops stops, preserves visited state, and is explicitly labeled a straight-line suggestion.
4. **Zero-Permission External Maps Integration (`TempleIntentsHelper.kt`):**
   - **Open Map:** `geo:<lat>,<lon>?q=<lat>,<lon>(<label>)` via `Intent.ACTION_VIEW`, automatically falling back to `https://www.google.com/maps/search/?api=1&query=<lat>,<lon>`.
   - **Directions:** `https://www.google.com/maps/dir/?api=1&destination=<lat>,<lon>`.
   - Both handle `ActivityNotFoundException` gracefully with a bilingual snackbar message.
