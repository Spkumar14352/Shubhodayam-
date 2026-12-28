# Phase 5B.2-F — Compatibility Uncertainty Report

- **Evaluator:** `CompatibilityUncertaintyEvaluator.kt`
- **Reused infrastructure:** `BirthChartReadinessValidator`, `IntervalBoundaryAnalyzer`, `JanmaKundaliEngine`, `HistoricalTimeZoneConverter`, `LahiriAyanamsaCalculator`, `VedicClassifier`.
- **Modes supported:**
  - **Exact birth time:** Evaluates Moon with `±0.05°` Ayanamsa/boundary expansion covering Rashi, Nakshatra, and dual-sign `15°` Vashya boundaries (Sagittarius/Capricorn).
  - **Approximate birth time:** Scans full `[birthUtc - uncertainty, birthUtc + uncertainty]` interval plus `±0.05°` Ayanamsa shifts; enumerates distinct `(Rashi, Nakshatra, VashyaGroup)` candidates; computes exact min–max score ranges for affected Kootas and total.
  - **Unknown birth time:** NEVER invents noon or midnight. Scans full civil birth date `[startOfDayUtc, endOfDayUtc]`. If Moon sign or Nakshatra changes/approaches boundary during the day, marks Moon-based factors `UNAVAILABLE` (never `0`). Lagna-based Kuja frame is always `UNAVAILABLE`.
- **Carried-forward guards:** Pre-1906 Indian birth dates blocked for historical offset verification even when birth time is unknown; unresolved DST/IANA zones and future dates blocked.
