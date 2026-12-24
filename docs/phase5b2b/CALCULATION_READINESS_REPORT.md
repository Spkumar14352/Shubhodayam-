# Calculation Readiness Report — Phase 5B.2-B

## 1. Typed Input & Readiness Contract

- **`BirthChartInput`:** Immutable validated hand-off bundle (`profileId`, `utcInstant`, `localDate`, `localTime`, `timeZoneId`, `appliedOffsetSeconds`, `isDaylightSaving`, `latitudeDeg`, `longitudeDeg`, `isApproximateBirthplace`, `birthTimeAccuracy`, `uncertaintyMinutes`, `julianDayUt`, `requiresHistoricalReview`).
- **`BirthChartReadinessValidator`:** Evaluates a `BirthProfile` using Phase 5B.2-A's `HistoricalTimeZoneConverter` and `EphemerisProvider.computeSnapshot(utcInstant).julianDayUt`.
- **Scope guard:** Performs **no** Lagna, Bhava, D1/D9 chart, Dasha, or compatibility calculations in Phase 5B.2-B.

## 2. All Seven Readiness States

| State | Trigger Condition | `isReadyForExactCalculations` | `inputOrNull` | Downstream Behavior |
|---|---|---|---|---|
| `Ready` | Valid date (`1800..2200`, not future), valid coordinates, `EXACT` birth time, unambiguous IANA TZ, non-pre-1906 India | `true` | Valid `BirthChartInput` | Eligible for future Phase 5B.2-C+ exact charts |
| `ApproximateBirthTime` | Valid inputs, `birthTimeAccuracy == APPROXIMATE` | `false` | Valid `BirthChartInput` (with `uncertaintyMinutes`) | Displays bilingual warning near Lagna/Dasha boundaries |
| `BirthTimeUnknown` | `birthTimeAccuracy == UNKNOWN` or `birthTime == null` | `false` | `null` | Blocks exact-time charts; never fabricates 12:00 PM/midnight |
| `InvalidBirthplace` | Blank name or lat/lon out of range / NaN / infinite | `false` | `null` | Blocks calculation |
| `UnresolvedTimeZone` | DST fall-back ambiguity (without explicit offset), spring-forward gap, or unknown IANA ID | `false` | `null` | Prompts explicit UTC offset choice on ambiguity; explains gap |
| `HistoricalVerificationRequired` | Indian birth date before `1906-01-01` (pre-IST regional local mean time) | `false` | `BirthChartInput` (`requiresHistoricalReview = true`) | Warns user that historical offset requires verification |
| `UnsupportedCalculationDate` | Future date (`> today`) or outside `1800-01-01..2200-12-31` | `false` | `null` | Rejects calculation cleanly |

## 3. Verification

All 7 states (including leap-year `2024-02-29`, 1943 India War Time `+06:30`, pre-1906 India, NYC DST ambiguous/disambiguated/gap, future date, and year `1750`) are verified in `Phase5B2BBirthProfileTest.readinessValidator_coversAllSevenStatesAndTimeEdgeCases()`.
