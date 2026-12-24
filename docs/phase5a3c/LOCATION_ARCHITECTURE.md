# Phase 5A.3-C — Location Architecture

## Component Overview

```
UI Layer (Jetpack Compose M3, ad-free)
  ├── TempleDirectoryScreen (Nearby | All Temples | Favorites)
  ├── TempleDetailScreen
  ├── PilgrimagePlannerScreen
  ├── HomeTempleDiscoveryCard
  ├── SmartLocationSelectorDialog
  └── ForegroundLocationFlow (rationale dialog + runtime launcher + recovery banner)
              │
              ▼
State & Coordination Layer
  ├── MainViewModel (owns AndroidLocationProvider + TempleLocationCoordinator)
  ├── TempleLocationCoordinator (pure Kotlin, deterministic, JVM-testable)
  └── UserPreferencesRepository (persists ONLY city IDs: city_id, temple_origin_city_id, recent_location_ids)
              │
              ▼
Location Provider Abstraction
  ├── LocationProvider (interface: permissions, isLocationEnabled, suspend getCurrentLocation)
  └── AndroidLocationProvider (LocationManager + LocationManagerCompat + CancellationSignal)
              │
              ▼
Offline GIS & Locality Layer
  ├── CityData (28 verified AP/TS + metro WGS-84 cities, search, findNearestCity)
  ├── TempleCatalog (24 verified-source AP/TS temples)
  └── GeoDistanceEngine (Haversine distance, bearing, rounding, accuracy & freshness formatting)
```

## Key Design Decisions

1. **Zero Play Services Dependency:** `AndroidLocationProvider` uses the standard Android SDK `LocationManager` + `LocationManagerCompat.getCurrentLocation` + `CancellationSignal`. This avoids adding `play-services-location`, minimizes APK size, and works reliably on devices without Google Play Services.
2. **In-Memory GPS Fixes:** `TempleDiscoveryOrigin.DeviceLocation(fix, nearestCity)` lives strictly in memory inside `TempleLocationCoordinator`'s `StateFlow`. App restart reverts safely to `temple_origin_city_id` (if set) or the Panchangam `city_id` without triggering any startup permission prompt.
3. **One-Time Foreground Requests Only:** No `LocationListener` background service, no foreground service, no geofencing, no `ACCESS_BACKGROUND_LOCATION`.
4. **Separation of Concerns:**
   - **Panchangam City (`userPreferences.selectedCity`, key `city_id`):** Controls sunrise/sunset, tithi/nakshatra, and solar/lunar timings.
   - **Temple Discovery Origin (`templeOrigin`):** Controls distances, nearby sorting, radius filtering, and Pilgrimage Planner totals/legs.
   - Mirroring from Panchangam → Temple Discovery happens only when neither an explicit manual override nor an active GPS fix exists.
   - Mirroring from Temple Discovery → Panchangam requires an explicit user tap (`"Use <City> for Panchangam too"`).
5. **External Navigation Without Origin Leakage:** `TempleIntentsHelper.openDirections` launches `https://www.google.com/maps/dir/?api=1&destination=<lat>,<lon>` (preferring `com.google.android.apps.maps` with browser fallback). The device GPS origin is never passed in the URL.
