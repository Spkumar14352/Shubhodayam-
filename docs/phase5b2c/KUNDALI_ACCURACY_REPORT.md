# Phase 5B.2-C — Kundali Accuracy Report

## Pre-Declared Tolerances (Set Prior to Comparison)
- Sun & Planets (Mercury–Saturn) tropical longitude vs JPL DE441: **`<= 0.020°` (`72″`)**
- Moon tropical longitude vs JPL DE441: **`<= 0.025°` (`90″`)**
- Retrograde classification agreement (where `|speed| >= 0.015°/day`): **100%**
- Rahu/Ketu exact opposition (`(Rahu + 180°) mod 360° − Ketu`): **`< 1e-6°`**
- Equatorial analytical Ascendant 4-quadrant check: **`< 0.01°`**

## Measured Accuracy Results (`Phase5B2CKundaliValidationTest`)
Executed against live-fetched NASA JPL Horizons DE441 fixtures (`28 fixtures / 196 planetary vectors`):

| Metric | Tolerance | Measured Max Error | Status |
|---|---|---|---|
| Sun apparent geocentric longitude | `0.02000°` | **`0.00030°` (`1.08″`)** | **PASS** |
| Moon apparent geocentric longitude | `0.02500°` | **`0.00088°` (`3.17″`)** | **PASS** |
| Planets (Mercury–Saturn) longitude | `0.02000°` | **`0.00256°` (`9.22″`)** | **PASS** |
| Retrograde checks (`\|speed\| >= 0.015°/d`) | 100% | **137 / 137 (100%)** | **PASS** |
| Rahu/Ketu 180° opposition | `< 1e-6°` | **`< 1e-6°`** | **PASS** |
| Rashi (12), Nakshatra (27), Pada (108) boundaries | exact at ±0.001° | **All passed** | **PASS** |
| Mean Lahiri vs pure Spica-180° (J2000.0) | informational | **`+56.649″` offset** (documented) | **DOCUMENTED** |
| 1943 India War Time offset (`Asia/Kolkata`) | `+06:30` (`23400s`) | **`23400s`** | **PASS** |
| Pre-1906 India (`1900-06-15`) | blocked | **`Blocked(HistoricalVerificationRequired)`** | **PASS** |

## Honest Boundaries
No tolerance was loosened after observing results. Sidereal accuracy remains bounded by the Mean Lahiri polynomial (omitting `±17″` short-period nutation) and awaits external printed IAE table sign-off.
