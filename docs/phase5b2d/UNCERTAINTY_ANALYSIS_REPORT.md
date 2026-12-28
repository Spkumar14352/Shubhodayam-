# Uncertainty Analysis Report

**Module:** `com.example.astrology.kundali.IntervalBoundaryAnalyzer`  
**Evaluation Method:** Bounded adaptive interval stepping + binary bisection (`<= 15 s` window resolution) + independent D9 Navamsa stability & centroid sensitivity checks.

## Why D9 Stability Is Never Inferred from D1
- D1 Rashis span `30°`; D9 Navamsas span `3°20′` (`1/9` of a sign).
- An Ascendant or Moon comfortably inside the middle of a D1 Rashi can cross one or more D9 Navamsa boundaries inside the exact same birth-time uncertainty window.
- `UncertaintyAssessment` therefore tracks `d9LagnaStability`, `d9MoonStability`, `d9PlanetInstabilities`, `coordinateSensitiveD9Lagna`, `candidateD9LagnaRashis`, and `candidateD9MoonRashis` independently.
- `isDefiniteD9Chart` is `true` **only** when `isDefiniteChart == true` **and** `d9LagnaStability == STABLE` **and** `d9MoonStability == STABLE` **and** `d9PlanetInstabilities.isEmpty()` **and** `!coordinateSensitiveD9Lagna`.

## Conservative Step & Margin Bounds
| Check | Bound | Rationale |
|---|---|---|
| D9 exact boundary guard | `D9_EXACT_MARGIN_DEG = 0.05°` (`3′`) | Covers Mean vs True Lahiri nutation (`±17″`), anchor convention, and float discretization |
| D9 interval boundary guard | `D9_INTERVAL_MARGIN_DEG = 0.05°` (`3′`) | Prevents false `STABLE` near a `3°20′` edge |
| Centroid coordinate offset | `CENTROID_COORD_UNCERTAINTY_DEG = 0.05°` (`~5.5 km`) | Tests 4 cardinal shifts around approximate city/town centroids |
| D9 Lagna stepping | `60 s` mid/low lat, `30 s` for `|lat| >= 60°` | Tighter stepping than D1 (`180 s`/`60 s`) |
| Rapid Lagna jump guard | `|ΔAsc| >= 0.85 × 3°20′` (`2.83°`) | Forces `UNCERTAIN` if a step moves fast enough to skip a Navamsa sign |
| Moon max speed bound | `16.0°/day` | Strictly exceeds lunar perigee maximum (`~15.4°/day`) |

## Unknown Birth-Time Safeguards (Closed in 5B.2-D)
1. **Invalid timezone IDs:** `BirthChartReadinessValidator.evaluate()` now checks `BirthplaceInputValidator.isValidTimeZoneId()` *before* returning `BirthTimeUnknown`.
2. **Pre-1906 India dates:** `JanmaKundaliEngine.buildUnknownTimeSummary()` now blocks unverified pre-1906 India dates rather than returning a partial summary.
3. **No fabrication:** Unknown birth times never compute a nominal noon/midnight D1, D9, or Bhava chart.

## Verified Edge Cases
- `Phase5B2DNavamsaBhavaTest.d9CanBeUnstableEvenWhenD1LagnaAndMoonAreStable` confirms D9 crossing detection and `isDefiniteD9Chart == false` inside an approximate interval.
- `Phase5B2DNavamsaBhavaTest.centroidSensitivityDetectsD9LagnaShiftAtApproximateBirthplace` confirms `±0.05°` sensitivity detection.
- Existing C.1 tests preserve wraparound (`359.9° → 0.1°`), high-latitude undefined Ascendant, DST gap/overlap, and multi-transition detection.
