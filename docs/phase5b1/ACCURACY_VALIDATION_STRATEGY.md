# Accuracy Validation Strategy (Phase 5B.1)

**Core Rule:** No natal chart calculation may be exposed to end users until it passes automated JVM regression tests against **independent, authoritative astronomical and Indian ephemeris references**.

## 1. Independent Reference Oracles (Dev/CI Only — Never Bundled in APK)

| Oracle | Purpose | Cost / Licence |
|---|---|---|
| **NASA JPL Horizons System** (`ssd.jpl.nasa.gov/horizons`) | Authoritative geocentric apparent ecliptic longitudes (true equinox of date) & speeds for Sun, Moon, Mercury–Saturn | Free, Public Domain (offline fixture export during dev) |
| **Skyfield (Python) + JPL `de421.bsp`** | Reproducible offline script to generate golden JSON test fixtures across decades | Free, MIT + Public Domain kernel |
| ***Indian Astronomical Ephemeris* (Positional Astronomy Centre, Kolkata)** | Authoritative reference for official Lahiri (Chitrapaksha) Ayanamsa & Sunrise/Sankranti benchmarks | Published national reference |
| **Published Vedic Astrology Charts (manually verified)** | Spot-check Lagna sign/degree, D9 Navamsa, Mean/True Rahu, Vimshottari Dasha dates, and Ashta-Koota scores | Cross-check across 2+ reputable calculators |

## 2. Proposed Acceptance Tolerance Thresholds

| Calculated Quantity | Target Tolerance vs Reference | Notes |
|---|---|---|
| **Sun geocentric apparent tropical longitude** | `≤ 1.5 arcminutes (0.025°)` | Typical Astronomy Engine accuracy is ~1′ |
| **Moon geocentric apparent tropical longitude** | `≤ 2.0 arcminutes (0.033°)` | Note: Moon moves ~0.55′/min; `2′` ≈ ~3.6 min in Nakshatra boundary time |
| **Mercury, Venus, Mars, Jupiter, Saturn** | `≤ 2.0 arcminutes (0.033°)` | Check both direct and retrograde arcs |
| **Mean Rahu / Ketu longitude** | `≤ 0.5 arcminutes (0.008°)` | Analytical polynomial formula |
| **Lahiri (Chitrapaksha) Ayanamsa** | `≤ 0.5 arcminutes (0.008°)` (aim `≤ 2″`) | Compare 1900, 1950, 1956, 2000, 2025, 2050 |
| **ΔT (`TT - UT`) & GAST** | `≤ 1.0 s` (ΔT), `≤ 0.5 s` (GAST) | Verified at J2000.0 in Phase 5B.1 probe (`~63.83 s`) |
| **Ascendant (Lagna)** | `≤ 3.0 arcminutes (0.05°)` | Away from polar latitudes (`|φ| < 60°`) |
| **D1 Rashi & D9 Navamsa** | **100% exact match** on non-cusp fixtures | Add explicit cusp-proximity warning when within `0.1°` |
| **Vimshottari Dasha / Antardasha dates** | `≤ 2 days` (same year-length convention) | Document `365.2425` vs `365.25` vs `360` clearly |
| **Ashta-Koota (36-point Gun Milan)** | **Exact integer match** for all 8 Kootas | Unit test boundary pairs & symmetric/asymmetric rules (Varna/Vashya/Tara/etc.) |

## 3. Mandatory Golden Test Matrix (To Build in Phase 5B.2)

1. **Epoch & Equinox Anchors:** J2000.0 (`2000-01-01T12:00Z`), Vernal Equinox 2024, Winter Solstice 2025.
2. **Geographic Diversity:** Hyderabad, Vijayawada, Ongole, Visakhapatnam, Tirupati, New Delhi, Mumbai, Kolkata, London, New York, Sydney (tests Eastern/Western hemispheres & Northern/Southern latitudes!).
3. **Historical Time Zones:**
   - India pre-1906 LMT example (e.g., 1900 Madras/Bombay).
   - **India War Time (1943-08-15, `+06:30`)** — catches hardcoded `-5:30` bugs!
   - US DST spring-forward gap & fall-back ambiguous hour (`America/New_York`).
4. **Calendar & Time Edge Cases:**
   - Local midnight (`00:00`, `23:59:59`) crossing UTC day boundary.
   - Leap day (`2000-02-29`, `2024-02-29`).
   - Non-existent/invalid coordinates & `BirthTimeAccuracy.UNKNOWN`.
   - High/polar latitude (`70° N`) graceful unsupported flag for Lagna.
5. **Astronomical Edge Cases:**
   - Planetary retrograde stations (Mercury, Mars, Venus, Jupiter, Saturn).
   - Moon within `0.05°` of Nakshatra & Rashi cusps (`0° Mesha`, `3°20′`, `13°20′`, `29°59′`).
   - Exact Rahu/Ketu `180°` opposition & `0°/360°` wrap-around.
6. **Current Status (Phase 5B.1):**
   - **Executed & Verified:** `Phase5B1AstronomyProbeTest` (`3/3` coarse sanity tests passed on JVM).
   - **NOT yet verified:** Full JPL Horizons / Skyfield golden fixture comparison, Lagna quadrant tests, Lahiri IAE parity, Rahu/Ketu, Dasha, and Ashta-Koota — all scheduled as Phase 5B.2 gate criteria.
