# Independent Accuracy Report

## Phase 5B.2-D Independent Reference Fixtures
- **Generator:** `tools/generate_phase5b2d_reference_fixtures.py`
- **Fixture Artifact:** `app/src/test/resources/astrology/phase5b2d_reference_fixtures.json`
- **Schema Version:** `phase5b2d-ref-1.0`
- **Generated From Kotlin Engine?:** **No (`false`)** — computed independently from pure textbook Python definitions:
  - D9 Navamsa computed via the **Fire/Earth/Air/Water element rule** in integer arcseconds (independently cross-verifying Kotlin's Movable/Fixed/Dual rule).
  - Equal Houses & Equal-Span Bhava Chalit computed directly modulo `360°`.
  - Midheaven (MC) computed via Meeus *Astronomical Algorithms* Ch. 13 (`atan2(sin(RAMC), cos(RAMC) cos(ε))`).
- **Licence:** CC0 / Internal Synthetic QA Fixtures.

## Verification Results
| Check | Count | Result |
|---|---|---|
| All 108 D9 Navamsa subdivisions | 108 | **108/108 PASS** (exact match on `d1Sign`, `part`, `globalIndex`, `d9Sign`, `isVargottama`) |
| Vargottama count across 108 subdivisions | 12 expected | **12/12 PASS** |
| Boundary & wraparound vectors (`0°`, `3°20′`, `13°20′`, `29.9999°`, `30°`, `45°`, `88°`, `120°`, `239.9999°`, `359.9999°`, `360°`) | 12 | **12/12 PASS** |
| Bhava Equal & Equal-Span Chalit sets (including `355°` & `5°` wraparound) | 3 sets × 12 houses × 2 systems = 72 houses | **72/72 PASS** (`< 1e-5°`) |
| Meeus Ch. 13 Midheaven (MC) across all 4 quadrants | 7 | **7/7 PASS** (`< 1e-6°`) |

## Notable Fixture Bug Caught During 5B.2-D
On the initial test run, `boundaryVectors` failed at `3.333333°` because Python had classified `10.0 / 3.0 = 3.3333333333333335` (part 2) and then rounded the serialized JSON float down to `6` decimals (`3.333333`, which sits `0.000000333°` below `10/3°`). Kotlin correctly classified `3.333333` as part 1. Removing the JSON truncation in the generator fixed the fixture cleanly; no Kotlin workaround was needed.

## Carried-Forward C.1 Physical Astronomy Benchmarks
- Live NASA JPL Horizons DE441 airless sunrises (6 cities): `Singapore 0.00021°`, `Ongole 0.00017°`, `Hyderabad 0.00041°`, `London 0.00056°`, `Sydney 0.00179°`, `Tromsø 0.04006°`.
- Lunar osculating node epochs (1950–2030, 15 epochs): `0.0089°–1.6747°` (expected Mean vs Osculating spread).

## Pending Authoritative Validation
- **Printed Indian Astronomical Ephemeris (IAE) Lahiri tables** remain pending. Mean Lahiri carries `±17″` nutation + anchor-convention uncertainty (`PRELIMINARY` badge preserved across UI and calculation metadata).
- **Sripati / Porphyry unequal cusps** remain marked `UNAVAILABLE` until independent MC/IC quadrant-trisection reference tables are verified.
