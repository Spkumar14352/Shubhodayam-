# Phase 5B.2-E — Dasha Uncertainty Report

`DashaUncertaintyEvaluator.kt` enforces three distinct birth-time accuracy modes plus readiness blocking:

1. **Exact Birth Time (`CalculationReadiness.Ready`):**
   - Computes deterministic timeline using Preliminary Mean Lahiri polynomial Ayanamsa.
   - Scans the birth instant via `IntervalBoundaryAnalyzer.analyzeMoonInterval`; if the Moon lies near a Nakshatra boundary, flags `startingLordStability != STABLE`, marks periods `isUncertain = true`, and displays bilingual warnings.
   - Discloses pending printed IAE Lahiri verification (±17″ nutation caveat).

2. **Approximate Birth Time (`CalculationReadiness.ApproximateBirthTime`):**
   - Evaluates the full `[nominal - uncertaintyMinutes, nominal + uncertaintyMinutes]` interval (never single-point sampling).
   - Lists all distinct `candidateStartingLords` across the window.
   - Marks all Mahadashas and nested periods `isUncertain = true` and hides exact progress bars in the UI.
   - When `candidateStartingLords.size == 1`, computes `MahadashaUncertaintyRange` (`earliestStartUtc..latestStartUtc`, `earliestEndUtc..latestEndUtc`) for every Mahadasha.
   - When `candidateStartingLords.size > 1`, withholds single-lord date ranges and warns that the starting Mahadasha lord changes inside the window.

3. **Unknown Birth Time (`CalculationReadiness.BirthTimeUnknown`):**
   - Never invents noon or midnight.
   - Blocks unverified pre-1906 India offsets and unresolved timezones.
   - Scans the entire civil birth date in the profile's IANA timezone; returns `UnknownTimeSummary` with **no personalized Dasha dates**, reporting only a day-stable Nakshatra and starting lord if invariant across the entire civil day (otherwise unavailable).

4. **Blocked Inputs:**
   - Pre-1906 India, invalid birthplace coordinates, unresolved timezone, or unsupported calculation dates return `VimshottariDashaResult.Blocked`.
