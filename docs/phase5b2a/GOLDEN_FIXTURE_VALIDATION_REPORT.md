# Golden Fixture Validation Report (Phase 5B.2-A)

**Engine Under Test:** `AstronomyEngineProvider` (`io.github.cosinekitty:astronomy:2.1.19`, MIT)  
**Independent Reference:** **NASA JPL Horizons System (DE441)** — Public Domain, fetched via `tools/fetch_jpl_horizons_fixtures.py`  
**Test Class:** `app/src/test/java/com/example/astrology/Phase5B2AAstronomyValidationTest.kt`  
**Execution Result:** **7/7 tests PASSED, 0 failures, 0 errors** (actual Robolectric JVM run on `2026-12-24`).

## 1. Planetary Longitude Accuracy (24 Cases × 7 Bodies = 168 Vectors)

- **Coordinate Frame:** Apparent geocentric ecliptic longitude, true equinox of date (`QUANTITIES=31`, `CENTER=500@399`).
- **Time Scale:** UT input timestamps (`1900-01-01` through `2026-12-24`).
- **Cases Covered:** Pre-1906 India era (`1900`), India War Time (`1943`), Lahiri CRC year (`1956`), historical solstice/1985 (`1975`, `1985`), century boundary (`1999-12-31T23:59Z`), J2000.0 (`2000-01-01T12:00Z`), century/modern leap days (`2000-02-29`, `2024-02-29`), equinox/solstice anchors (`2024`, `2026`), longitude wrap-around (`359.5° → 0.5°`), retrograde arcs (Mercury Apr/Aug 2024, Saturn Sep 2024, Jupiter Dec 2024, Mars Jan 2025, Venus Mar 2025), UTC midnight (`2026-01-01`), and Hyderabad sunrise (`2026-11-06`).

| Body | Max \|Error\| | Mean \|Error\| | Worst Epoch | Phase 5B.1 Tolerance | Margin | Status |
|---|---|---|---|---|---|---|
| **SUN** | **0.027′ (1.6″)** | 0.009′ | `1956_mar_21` | ≤ 1.5′ | 55× better | **PASS** |
| **MOON** | **0.064′ (3.8″)** | 0.032′ | `2026_jan_01_midnight` | ≤ 2.0′ | 31× better | **PASS** |
| **MERCURY** | **0.132′ (7.9″)** | 0.036′ | `2024_aug_15_merc_retro` | ≤ 2.0′ | 15× better | **PASS** |
| **VENUS** | **0.255′ (15.3″)** | 0.036′ | `2026_nov_06_panchang` | ≤ 2.0′ | 7.8× better | **PASS** |
| **MARS** | **0.048′ (2.9″)** | 0.016′ | `2025_jan_15_mars_retro` | ≤ 2.0′ | 41× better | **PASS** |
| **JUPITER** | **0.083′ (5.0″)** | 0.049′ | `1943_aug_15` | ≤ 2.0′ | 24× better | **PASS** |
| **SATURN** | **0.170′ (10.2″)** | 0.096′ | `2026_nov_06_panchang` | ≤ 2.0′ | 11× better | **PASS** |

## 2. Topocentric Sunrise / Sunset / Moonrise / Moonset (4 Cases × 4 Events = 16 Events)

Note: JPL Horizons `R_T_S_ONLY='TVH'` reports UT timestamps rounded to the nearest whole minute (`:00Z`), so up to `±30 s` is pure rounding quantization. Acceptance tolerance: `≤ 180 s`.

| Case (`ZoneId`) | Event | JPL Horizons DE441 (UT) | Astronomy Engine 2.1.19 (UT) | \|Delta\| | Status |
|---|---|---|---|---|---|
| `hyd_2026_11_06` (`Asia/Kolkata`) | Sunrise | `2026-11-06T00:47:00Z` | `2026-11-06T00:46:30.881Z` | 30 s | **PASS** |
| `hyd_2026_11_06` (`Asia/Kolkata`) | Sunset | `2026-11-06T12:13:00Z` | `2026-11-06T12:12:37.532Z` | 23 s | **PASS** |
| `hyd_2026_11_06` (`Asia/Kolkata`) | Moonrise | `2026-11-05T22:02:00Z` | `2026-11-05T22:01:21.567Z` | 39 s | **PASS** |
| `hyd_2026_11_06` (`Asia/Kolkata`) | Moonset | `2026-11-06T10:07:00Z` | `2026-11-06T10:06:57.320Z` | 3 s | **PASS** |
| `hyd_2026_12_24` (`Asia/Kolkata`) | Sunrise | `2026-12-24T01:13:00Z` | `2026-12-24T01:12:42.665Z` | 18 s | **PASS** |
| `hyd_2026_12_24` (`Asia/Kolkata`) | Sunset | `2026-12-24T12:19:00Z` | `2026-12-24T12:18:17.604Z` | 43 s | **PASS** |
| `hyd_2026_12_24` (`Asia/Kolkata`) | Moonrise | `2026-12-24T12:41:00Z` | `2026-12-24T12:40:36.426Z` | 24 s | **PASS** |
| `hyd_2026_12_24` (`Asia/Kolkata`) | Moonset | `2026-12-24T01:22:00Z` | `2026-12-24T01:21:45.843Z` | 15 s | **PASS** |
| `vja_2026_06_21` (`Asia/Kolkata`) | Sunrise | `2026-06-21T00:06:00Z` | `2026-06-21T00:05:47.870Z` | 13 s | **PASS** |
| `vja_2026_06_21` (`Asia/Kolkata`) | Sunset | `2026-06-21T13:13:00Z` | `2026-06-21T13:12:33.122Z` | 27 s | **PASS** |
| `vja_2026_06_21` (`Asia/Kolkata`) | Moonrise | `2026-06-21T06:07:00Z` | `2026-06-21T06:06:11.264Z` | 49 s | **PASS** |
| `vja_2026_06_21` (`Asia/Kolkata`) | Moonset | `2026-06-21T18:27:00Z` | `2026-06-21T18:26:40.504Z` | 20 s | **PASS** |
| `lon_2026_07_04` (`Europe/London`) | Sunrise | `2026-07-04T03:50:00Z` | `2026-07-04T03:49:50.821Z` | 10 s | **PASS** |
| `lon_2026_07_04` (`Europe/London`) | Sunset | `2026-07-04T20:20:00Z` | `2026-07-04T20:19:37.433Z` | 23 s | **PASS** |
| `lon_2026_07_04` (`Europe/London`) | Moonrise | `2026-07-04T22:29:00Z` | `2026-07-04T22:28:00.164Z` | 60 s | **PASS** |
| `lon_2026_07_04` (`Europe/London`) | Moonset | `2026-07-04T08:26:00Z` | `2026-07-04T08:25:20.112Z` | 40 s | **PASS** |

## 3. Retrograde Station Verification
All 6 tested retrograde epochs matched expected negative angular velocity (`isRetrograde == true`):
- Mercury (`2024-04-15`, `2024-08-15`)
- Saturn (`2024-09-01`)
- Jupiter (`2024-12-07`)
- Mars (`2025-01-15`)
- Venus (`2025-03-20`)
- Sun & Moon always report `isRetrograde == false`.

## 4. Not Yet Independently Cross-Checked Against Printed Indian Astronomical Ephemeris
See `PENDING_VERIFICATION.md`:
- Direct printed *Indian Astronomical Ephemeris* table comparison for mean vs true Lahiri Ayanamsa (nutation difference `±17″` max).
- High-precision osculating True Rahu/Ketu (Mean Rahu/Ketu implemented via Meeus Ch. 47).
- Elevation/atmospheric pressure refraction effects for high-altitude stations (currently assumes sea level `0.0 m`).
