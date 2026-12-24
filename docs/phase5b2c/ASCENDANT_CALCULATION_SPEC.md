# Phase 5B.2-C — Ascendant (Lagna) Calculation Specification

## Mathematical Formulation (`AscendantCalculator.kt`)
1. **Input Parameters:**
   - Greenwich Apparent Sidereal Time `gastHours` (from `AstronomyEngineProvider`, hours `0..24`)
   - Terrestrial Time Julian Day `julianDayTt`
   - Geographic latitude `φ` (degrees, `-90..+90`) and east-positive longitude `λ` (degrees, `-180..+180`)
   - Lahiri Ayanamsa `A` (degrees)
2. **Polar & High-Latitude Guards:**
   - If `|φ| >= 89.9°`, returns `AscendantCalculationResult.Undefined` with bilingual reason (ecliptic-horizon intersection degenerates at geographic poles).
   - If `|φ| >= 66.5°`, computes Ascendant with `isHighLatitude = true` and emits bilingual sensitivity warnings.
3. **True Obliquity of the Ecliptic (Meeus Ch. 22):**
   - `T = (JD_TT - 2451545.0) / 36525.0`
   - Mean obliquity polynomial `ε₀` (arcseconds) + dominant nutation in obliquity `Δε` (principal lunar node `Ω` + solar longitude term `2L₀`).
   - `ε = ε₀ + Δε`
4. **Local Sidereal Time / Right Ascension of Midheaven (Meeus Ch. 13):**
   - `RAMC = normalize360(gastHours * 15.0 + λ)`
5. **Quadrant-Safe Ecliptic Horizon Intersection:**
   - `λ_asc,trop = normalize360(atan2(cos(θ), -(sin(ε) * tan(φ) + cos(ε) * sin(θ))))` where `θ = radians(RAMC)`.
   - Sidereal Lagna: `λ_asc,sid = normalize360(λ_asc,trop - A)`.

## Analytical Sanity Checks Verified in `Phase5B2CKundaliValidationTest`
At equator (`φ = 0°`, `λ = 0°`):
- `RAMC = 0°` → `λ_asc,trop ≈ 90°` (Cancer) — **PASS** (`< 0.01°`)
- `RAMC = 90°` → `λ_asc,trop ≈ 180°` (Libra) — **PASS** (`< 0.01°`)
- `RAMC = 180°` → `λ_asc,trop ≈ 270°` (Capricorn) — **PASS** (`< 0.01°`)
- `RAMC = 270°` → `λ_asc,trop ≈ 0°` (Aries) — **PASS** (`< 0.01°`)
- North Pole (`90°N`) → `Undefined` — **PASS**
- Tromsø (`69.65°N`) → `Computed(isHighLatitude = true)` — **PASS**

## Known Limitation / Pending Cross-Check
Independent printed ascendant table comparisons (e.g., Indian Astronomical Ephemeris / Swiss Ephemeris reference tables across mid- and high-latitude epochs) remain **PENDING** outside this container.
