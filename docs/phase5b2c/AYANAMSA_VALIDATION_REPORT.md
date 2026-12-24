# Phase 5B.2-C — Ayanamsa Validation Report

## Implementation Under Test
`LahiriAyanamsaCalculator` (`AyanamsaSystem.LAHIRI_CHITRAPAKSHA`):
- **Model:** Mean Lahiri IAU 1976 precession polynomial anchored at J2000.0 = `23°51′25.532″` (`23.857092°`).
- **Nutation handling:** Short-period nutation in longitude (`Δψ`, up to ~`±17″`) is **omitted** in this Mean Lahiri implementation.

## Independent J2000.0 Spica (α Virginis / Chitra) Comparison
Reference catalog coordinates (Hipparcos / IAU J2000.0 ICRS, stored in `jpl_kundali_reference_fixtures.json`):
- Spica RA (J2000.0): `13h 25m 11.579s` (`201.298246°`)
- Spica Dec (J2000.0): `-11° 09′ 40.75″` (`-11.161319°`)
- Ecliptic obliquity (J2000.0): `23.43929111°`
- Derived Spica ecliptic longitude (J2000.0): **`203.841356°`**
- Exact `180°`-opposite Spica Ayanamsa (J2000.0): **`23.841356°`**
- Shubhodayam Mean Lahiri (J2000.0): **`23.857092°`**
- Difference (`Mean Lahiri − Exact Spica-180°`): **`+56.649″`** (`+0.015736°`)

## Interpretation & Honesty Note
- The ~`56.6″` offset reflects the difference between the Calendar Reform Committee (CRC) / Indian Astronomical Ephemeris (IAE) conventional Lahiri epoch anchor and a pure `Spica − 180°` geometric anchor, combined with omitted short-period nutation (`±17″`).
- For planetary positions far from Rashi/Nakshatra boundaries, this has negligible effect. Within `0.1°` (`360″`) of any boundary, `VedicClassifier.detectBoundaryUncertainty` and `JanmaKundaliScreen` explicitly warn users.
- **Limitation:** Direct comparison against **printed Indian Astronomical Ephemeris (IAE)** Lahiri tables (1950–2030) and Swiss Ephemeris `SE_SIDM_LAHIRI` (True vs Mean) has **NOT** been performed yet and is tracked in `PENDING_VERIFICATION.md`.
- Every `JanmaKundaliScreen` renders this caveat transparently inside the Calculation Method card.
