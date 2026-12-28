# Phase 5B.2-E — Vimshottari Calculation Specification

**Convention Version:** `5b2e-vimshottari-v1`
**Source Files:** `DashaModels.kt`, `VimshottariDashaCalculator.kt`

## 1. Traditional 120-Year Sequence
Reuses `NakshatraLords.lordForNakshatraNumber(1..27)` for exact consistency with the Janma Kundali engine:

| Order | Lord | Nominal Years | Nakshatras (repeating mod 9) |
|---:|---|---:|---|
| 1 | Ketu | 7 | Ashwini, Magha, Mula |
| 2 | Venus | 20 | Bharani, Purva Phalguni, Purva Ashadha |
| 3 | Sun | 6 | Krittika, Uttara Phalguni, Uttara Ashadha |
| 4 | Moon | 10 | Rohini, Hasta, Shravana |
| 5 | Mars | 7 | Mrigashira, Chitra, Dhanishta |
| 6 | Rahu | 18 | Ardra, Swati, Shatabhisha |
| 7 | Jupiter | 16 | Punarvasu, Vishakha, Purva Bhadrapada |
| 8 | Saturn | 19 | Pushya, Anuradha, Uttara Bhadrapada |
| 9 | Mercury | 17 | Ashlesha, Jyeshtha, Revati |
| **Total** | | **120** | **27 × 13°20′ = 360°** |

## 2. Birth Balance Arithmetic
- Input sidereal Moon longitude is normalized to `[0, 360)`.
- Nakshatra span is `40/3` degrees (`BigDecimal(40).divide(BigDecimal(3), MathContext(24, HALF_UP))`).
- `elapsedFraction = clamp((moonDeg - startDeg) / (40/3), 0, 1)`.
- `elapsedSeconds = roundHalfUp(fullYears * secondsPerYear * elapsedFraction)`.
- `remainingSeconds = fullYears * secondsPerYear - elapsedSeconds`.
- `theoreticalFullStartUtc = birthUtc - elapsedSeconds`.
- `firstMahadashaEndUtc = birthUtc + remainingSeconds`.

## 3. Half-Open Contiguous 120-Year Timeline
- Every period is a half-open UTC interval `[startUtc, endUtc)` with zero gaps and zero overlaps.
- Total duration from `birthUtc` to the end of the final period equals **exact `120 × secondsPerYear`**.
- When `elapsedSeconds > 0`, a **10th closing segment** for the elapsed portion of the starting lord is appended after the 9th Mahadasha so the displayed timeline covers the full 120-year span from birth.
- Display dates are formatted in the birth profile's explicit IANA timezone (`displayTimeZoneId`).
