# Phase 5B.2-E — Transit (Gochara) Calculation Specification

**Convention Version:** `5b2e-transit-v1`
**Source Files:** `TransitModels.kt`, `PlanetaryTransitEngine.kt`

## 1. Sidereal Navagraha Positions
- Reuses `JanmaKundaliEngine.computeNavagrahas` backed by `io.github.cosinekitty:astronomy:2.1.19` and Mean Lahiri polynomial Ayanamsa.
- Computes sidereal/tropical longitude, Rashi, Nakshatra, Pada, daily speed (`°/day`), and `GrahaMotionStatus` (`DIRECT`, `RETROGRADE`, `STATIONARY`, `MEAN_RETROGRADE_NODE`).
- Reference dates other than `Today` are explicitly documented as evaluated at `12:00 UTC` (never applied to unknown birth times).

## 2. Strict Reference-Frame Separation
- `houseFromMoon` (Whole-Sign `1..12` counted from Janma Rashi) and `houseFromLagna` (Whole-Sign `1..12` counted from natal Lagna) are stored and displayed **independently** and never mixed.
- If the natal chart is absent, unknown-time, or uncertain (`moonRashiStability != STABLE` / `lagnaStability != STABLE`), the corresponding house field is `null` and an honest banner explains why.

## 3. Bounded Adaptive Transit Event Search
- Maximum range: **`730` days** per search (`UnsupportedRange` returned otherwise).
- Adaptive scan step sizes: Moon `2 h`, Sun/Mercury/Venus `12 h`, Mars `24 h`, Jupiter/Saturn/Rahu/Ketu `48 h`.
- Bisection refinement (up to 24 iterations): `<= 60 s` tolerance for fast/inner bodies (Moon, Sun, Mercury, Venus); `<= 180 s` for outer bodies and mean nodes.
- Detects: `RASHI_INGRESS`, `NODE_RASHI_INGRESS`, `NAKSHATRA_INGRESS` (Moon skipped by default to avoid clutter), `STATION_RETROGRADE`, and `STATION_DIRECT`.
- Tracks visited signs/Nakshatras to flag `isRepeatedByRetrograde = true` when a planet re-enters a previously visited sign/Nakshatra.
- Checks `isCancelled()` cooperatively between bodies and scan steps.

## 4. Neutral Saturn Transit Classification
Whole-Sign offset from stable natal Moon sign:
- `12th` → `SADE_SATI_PHASE_1` (Rising)
- `1st` → `SADE_SATI_PHASE_2` (Peak)
- `2nd` → `SADE_SATI_PHASE_3` (Setting)
- `4th` → `ARDHA_ASHTAMA_SHANI`
- `8th` → `ASHTAMA_SHANI`
- Otherwise → `NONE`

All descriptions are strictly informational, educational, non-predictive, and free of fear-based claims.
