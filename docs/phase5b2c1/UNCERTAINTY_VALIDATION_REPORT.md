# Phase 5B.2-C.1 Birth-Time Uncertainty Validation Report

## Defect Replaced

Phase 5B.2-C evaluated `APPROXIMATE` and `UNKNOWN` birth-time intervals using 5 evenly spaced point samples, which could miss transient Rashi/Nakshatra/Pada/Lagna boundary crossings between samples or present a nominal approximate chart without strong non-definite labeling.

## Bounded Adaptive Algorithm (`IntervalBoundaryAnalyzer.kt`)

1. **Unwrapped angular math:** Uses `VedicAngleMath.signedDeltaDegrees` to handle `359° ↔ 0°` (Meena/Mesha) zodiac wraparound without false jumps or missed crossings.
2. **Moon interval analysis (`analyzeMoonInterval`):**
   - Target step: **`<= 300 s` (5 min)**; hard cap before forcing `UNCERTAIN`: `900 s` (15 min).
   - Conservative kinematic speed upper bound: **`16.0°/day`** (strictly above physical lunar perigee maximum `~15.4°/day`).
   - Safety margin: **`0.05°` (180″)** covering Mean vs True Lahiri differences and step discretization; **`0.1°` (360″)** boundary guard for `EXACT` birth times.
   - Any boundary proximity inside `maxPossibleMove = MAX_MOON_DEG_PER_SECOND * dt + SAFETY_MARGIN_DEG` forces `UNCERTAIN` even when both endpoints fall inside the same sign/Nakshatra/Pada.
   - Every detected crossing is bisected (up to 10 iterations) down to a **`<= 15 s`** UTC window.
3. **Ascendant (Lagna) interval analysis (`analyzeLagnaInterval`):**
   - Target step: **`<= 180 s` (3 min)** for mid/low latitudes; **`<= 60 s` (1 min)** for `|lat| >= 60°`.
   - Polar latitudes (`|lat| >= 89.9°`) or any `AscendantCalculationResult.Undefined` sub-sample return **`BoundaryStability.UNAVAILABLE`**.
   - Arctic/Antarctic latitudes (`|lat| >= 66.5°`) detect rapid jumps (`>= 12°/step`) and retrograde reversals (`< -0.5°/step`), triggering recursive intermediate-Rashi scanning and forcing conservative `UNCERTAIN` status.
   - Standard crossings are bisected to **`<= 15 s`** UTC windows.
4. **DST & Unusual Civil Dates (`UNKNOWN` birth time):**
   - Evaluates the full civil-date UTC interval `[startOfDayUtc(date), startOfDayUtc(date.plusDays(1)) - 1s]` via `HistoricalTimeZoneConverter`.
   - Correctly spans 23-hour spring-forward days and 25-hour fall-back days (`<= 300 s` step size stays well within `MAX_MOON_STEPS = 400`).
   - Never fabricates noon or midnight; Lagna, houses, and D1 chart remain blocked.
5. **Non-Definite Chart UI (`JanmaKundaliScreen.kt`):**
   - Added `UncertaintyAssessment.isDefiniteChart` (`true` only when `accuracyMode == EXACT` and all four stabilities are `STABLE`).
   - Displays a prominent bilingual **Approximate Birth Time — Not a Definite Chart** banner (`kundali_approximate_non_definite_banner`).
   - Renders `BoundaryStability` chips (`Stable`, `Changes in window`, `Uncertain`, `Unavailable`) on Moon Sign, Ascendant, Birth Nakshatra, and Pada summary metrics.
   - Lists detected UTC transition windows (`HH:mm:ss–HH:mm:ss UTC`) inside `UncertaintyWarningsCard`.

## Automated Verification (`Phase5B2C1ClosureTest.kt`)

- `boundedAnalyzerDetectsLagnaAndMoonWraparoundTransitions`: Verified Pisces→Aries (`359° → 0°`) Moon wraparound crossing and mid-latitude Lagna crossing with all bisected windows `<= 15 s`. **PASS.**
- `approximateChartIsNeverDefiniteAndPolarLagnaIsUnavailable`: Verified `APPROXIMATE` charts have `isDefiniteChart == false` and explicit non-definite warnings; verified `89.95°N` polar latitude returns `BoundaryStability.UNAVAILABLE`. **PASS.**
- `unknownBirthTimeRespectsDstSpringForwardAndFallBackSpans`: Verified `America/New_York` `2026-03-08` (**23 h**) and `2026-11-01` (**25 h**) civil-date bounds with `lagnaStability == UNAVAILABLE`. **PASS.**
