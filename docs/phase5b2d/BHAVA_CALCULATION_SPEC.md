# Bhava Calculation Specification

**Module:** `com.example.astrology.kundali.BhavaCalculator`  
**Status:** Three equal-geometry systems implemented & verified; unequal Sripati/Porphyry explicitly marked **`UNAVAILABLE`**.

## Strictly Distinguished Conventions
Equal Houses and Equal-Span Bhava Chalit are **never** labeled or represented as Sripati or any unequal quadrant system.

| System Enum | Supported | Definition | Boundary / Cusp Meaning |
|---|---|---|---|
| `WHOLE_SIGN` | Yes | House 1 = entire Lagna Rashi | Sign boundaries (`k × 30°`) |
| `EQUAL_ASC_CUSP` | Yes | House `k` = `[Asc + (k-1)×30°, Asc + k×30°)` | Ascendant is the **1st house starting cusp** |
| `EQUAL_LAGNA_MIDPOINT` | Yes | `Bhava Madhya k` = `Asc + (k-1)×30°`; Sandhis at `±15°` | Ascendant is the **1st Bhava Madhya** (Equal-Span — **NOT Sripati**) |
| `SRIPATI_UNEQUAL` | **No (`UNAVAILABLE`)** | Quadrant trisection between Asc/IC/Dsc/MC | Blocked pending independent MC/IC reference table verification and high-latitude handling |

## Circular Wraparound Rule
House occupancy checks use half-open forward circular arcs `[startDeg, endDeg)` modulo `360°` via `BhavaCalculator.isInCircularInterval()`:
- Example: `[350°, 20°)` contains `358°` and `5°`, and excludes `20°`.

## Astronomical Midheaven (MC) Reference
Computed as reference telemetry only when RAMC and true obliquity `ε` are finite, using Meeus *Astronomical Algorithms* Ch. 13:
- `MC_tropical = normalize(atan2(sin(RAMC), cos(RAMC) × cos(ε)))`
- `MC_sidereal = LahiriAyanamsaCalculator.tropicalToSidereal(MC_tropical, ayanamsaDeg)`

## Undefined Ascendant Handling
When `AscendantCalculationResult.Undefined` occurs (e.g., polar latitudes where the horizon and ecliptic coincide or fail to yield a finite East-horizon intersection), `BhavaAnalysis.isAvailable` is `false`, all three house lists return empty, and the explicit Sripati unavailable note is preserved.
