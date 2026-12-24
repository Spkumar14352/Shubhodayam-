# Vedic Calculation Technical Specification (Phase 5B.1)

**Status:** PROPOSED SPECIFICATION — formulas and boundary conventions marked **[TO BE VERIFIED IN 5B.2]** must pass cross-validation against reference ephemerides before any user-facing release.

## 1. Time Scales & Julian Dates
- **Civil Local Time → UTC Instant:** Via `java.time.ZonedDateTime` using IANA TZDB (`historicalZoneId`) + explicit `resolvedUtcOffsetSeconds` snapshot.
- **Julian Day (UT):** `JD_UT = 2440587.5 + epochMillis / 86_400_000.0` (verified in `AstronomyEngineProbe.kt` at J2000.0 = `2451545.0`).
- **ΔT (`TT - UT`) & Julian Day (TT):** Read from Astronomy Engine `Time.tt` and `Time.ut`: `deltaT = (time.tt - time.ut) * 86_400.0`, `JD_TT = 2451545.0 + time.tt`.
  - **Verified in probe:** J2000.0 ΔT ≈ `63.83 s` (Astronomical Almanac benchmark).
- **Greenwich Apparent Sidereal Time (GAST):** `siderealTime(time)` (hours in `[0, 24)`).
- **Local Apparent Sidereal Time (LAST):** `LAST_deg = normalize360(GAST_hours * 15.0 + observerLonEastDeg)`.

## 2. Tropical → Sidereal Conversion & Configurable Ayanamsa
- `siderealLon = normalize360(tropicalApparentLonOfDate - ayanamsaDeg)`
- **Proposed Default — Lahiri (Chitrapaksha) Ayanamsa:**
  - Official reference: Government of India Calendar Reform Committee (*Indian Astronomical Ephemeris*, Positional Astronomy Centre, Kolkata), anchored to **Chitra (Spica)** at sidereal `180°` (conventionally `23°15′00″` / refined `23°15′00.658″` at the vernal equinox of 21 March 1956, historical coincidence ~285 CE).
  - **[TO BE VERIFIED IN 5B.2]:** Implement exact IAU precession-referenced Chitrapaksha / Lahiri ayanamsa (including nutation-free vs true variant documented explicitly!) and verify within `≤ 2 arcseconds` against published *Indian Astronomical Ephemeris* / Swiss Ephemeris `SE_SIDM_LAHIRI` across 1900–2050.
- **Optional Future Systems (configurable enum):** Raman, KP (Krishnamurti Paddhati). Always persist the exact `ayanamsa` enum and computed numeric degree value in chart metadata so any chart is reproducible.

## 3. Celestial Bodies (9 Grahas)
| Graha | Source in Astronomy Engine | Retrograde Detection |
|---|---|---|
| **Sun (Surya)** | `sunPosition(time).elon` | Always direct (`speed > 0`) |
| **Moon (Chandra)** | `eclipticGeoMoon(time).lon` | Always direct (`speed > 0`) |
| **Mars (Kuja), Mercury (Budha), Jupiter (Guru), Venus (Shukra), Saturn (Shani)** | `geoVector(body, time, Aberration.Corrected)` rotated by `rotationEqjEct(time)` | Central finite difference of sidereal longitude over `±0.5 hour` (unwrapped across `0°/360°`); retrograde if `speed < 0` (`[TO BE VERIFIED IN 5B.2]` near stationary points) |
| **Rahu (North Node)** | **Mean Node (proposed default):** standard IAU lunar ascending node mean longitude polynomial in `T` (Julian centuries from J2000.0 TT) **[TO BE VERIFIED IN 5B.2]**. **True Node (optional):** osculating node from lunar position/velocity or `searchMoonNode` bracket cross-check. | Always retrograde for Mean Node; True Node can be briefly direct |
| **Ketu (South Node)** | `normalize360(rahuLon + 180.0)` | Matches Rahu |

## 4. Ascendant (Lagna) & 12 Bhavas
- **Ascendant (Tropical):** Computed from Local Apparent Sidereal Time (`θ = LAST_rad`), geographic latitude (`φ`), and true obliquity of the ecliptic (`ε`):
  - `tan(λ_asc) = -cos(θ) / (sin(ε)·tan(φ) + cos(ε)·sin(θ))` — quadrant-resolved via `atan2(cos(θ), -(sin(ε)·tan(φ) + cos(ε)·sin(θ)))` **[CRITICAL: verify sign/quadrant convention against 12+ reference charts spanning all 4 quadrants and both hemispheres in Phase 5B.2]**.
  - Edge case: High/polar latitudes (`|φ| ≥ 66.5°`) where the ecliptic becomes nearly parallel to the horizon — flag as unsupported/ambiguous rather than returning nonsense.
- **Sidereal Lagna:** `normalize360(tropicalAsc - ayanamsaDeg)`.
- **12 Bhavas (Houses):**
  - **Proposed Default — Whole Sign (Rashi = Bhava):** Each house spans exactly one 30° sidereal sign starting from the Lagna's sign. Unambiguous, matches classic South Indian / Parashari usage.
  - **Optional — Equal House / Sripathi (Bhava Chalit):** Specify clearly when enabled; requires MC (`tan(λ_mc) = tan(θ) / cos(ε)`) quadrant-verified in Phase 5B.2.

## 5. Rashis, Nakshatras, Padas & Divisional Charts
- **12 Rashis:** `rashiIndex = floor(siderealLon / 30.0)` (`0 = Mesha … 11 = Meena`), `degreeInRashi = siderealLon % 30.0`.
- **27 Nakshatras:** `nakshatraSpan = 360.0 / 27.0` (`13°20′`), `nakshatraIndex = floor(siderealLon / nakshatraSpan)` (`0 = Ashwini … 26 = Revati`).
- **4 Padas per Nakshatra:** `padaSpan = 360.0 / 108.0` (`3°20′`), `padaInNakshatra = (floor(siderealLon / padaSpan) % 4) + 1` (`1..4`).
- **D1 (Rashi Chart):** Direct mapping of Lagna and 9 Grahas to their `rashiIndex` (South Indian 4×4 fixed-sign grid recommended default for Telugu users; North Indian diamond optional later).
- **D9 (Navamsa Chart):** `navamsaIndex = floor(siderealLon / (360.0 / 108.0)) % 12` (`0 = Mesha … 11 = Meena`) — mathematically equivalent to the classical fire/earth/air/water starting-sign rule! **[Unit-test equivalence across all 108 padas in Phase 5B.2.]**

## 6. Vimshottari Dasha & Antardasha
- **Cycle length:** 120 years (Ketu 7, Venus 20, Sun 6, Moon 10, Mars 7, Rahu 18, Jupiter 16, Saturn 19, Mercury 17).
- **Starting lord:** Determined by Moon's Nakshatra index `n % 9` (0: Ketu, 1: Venus, 2: Sun, 3: Moon, 4: Mars, 5: Rahu, 6: Jupiter, 7: Saturn, 8: Mercury).
- **Balance at birth:** `remainingFraction = 1.0 - ((siderealMoon % nakshatraSpan) / nakshatraSpan)`; `remainingYears = totalLordYears * remainingFraction`.
- **Antardasha duration:** `(mahaDashaYears * antarDashaYears) / 120.0`, starting from the Mahadasha lord itself and cycling in Vimshottari order.
- **Year-length convention (must be user-visible & configurable):** Standard **365.2425 days/year (Gregorian mean)** or **365.25 days/year** vs traditional **360-day Savana year** — state explicitly in UI/PDF (`365.25` or `365.2425` proposed default, matching major Indian astrology software).

## 7. Marriage Compatibility (Ashta-Koota / Gun Milan — 36 Points)
- Computed deterministically from bride & groom sidereal Moon **Rashi** and **Nakshatra** indices only (8 Kootas: Varna 1, Vashya 2, Tara 3, Yoni 4, Graha Maitri 5, Gana 6, Bhakoot 7, Nadi 8 = **36 points**).
- Also transparently flag regional Telugu considerations (e.g., Kuja Dosha check based on Mars placement from Lagna/Moon/Venus) as **traditional interpretive conventions**, never as absolute verdicts.
- **Cusp Uncertainty Warning:** When Moon is within `0.1°` of a Nakshatra/Rashi boundary or `timeAccuracy != EXACT`, explicitly warn that compatibility scores could change.
