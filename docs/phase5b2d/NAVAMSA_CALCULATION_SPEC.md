# Navamsa (D9) Calculation Specification

**Module:** `com.example.astrology.kundali.NavamsaCalculator`  
**Rule ID:** `PARASHARI_D9_MOVABLE_FIXED_DUAL`  
**Status:** Implemented & verified against independent Fire/Earth/Air/Water textbook element-rule fixtures (108/108 subdivisions + 12 boundary/wraparound vectors).

## Fundamental Distinction
D9 Navamsa placements are **traditional divisional classifications** derived mathematically from sidereal D1 longitudes. They are **not** physical planetary coordinates in space.

## Subdivision Geometry
- Each 30° sidereal Rashi (`0 = Mesha … 11 = Meena`) is divided into **9 equal parts** of `3°20′` (`30.0 / 9.0° = 3.3333333333333335° = 200 arcminutes`).
- A floating-point guard of `1e-11°` is applied before `floor()` to prevent IEEE-754 drift right at exact multiples of `10/3°`.
- Global Navamsa index ranges `0..107` (`d1Rashi.index * 9 + (navamsaPart - 1)`).
- Longitude inputs are normalized modulo `360°` via `VedicAngleMath.normalizeDegrees()`.

## Starting Sign Rules (Movable / Fixed / Dual)
| D1 Rashi Modality | Signs (0-based indices) | Starting D9 Sign |
|---|---|---|
| **Movable (Chara)** | Mesha (0), Karka (3), Tula (6), Makara (9) | Same sign `(r + 0) % 12` |
| **Fixed (Sthira)** | Vrishabha (1), Simha (4), Vrischika (7), Kumbha (10) | 9th sign `(r + 8) % 12` |
| **Dual (Dwisvabhava)** | Mithuna (2), Kanya (5), Dhanu (8), Meena (11) | 5th sign `(r + 4) % 12` |

Subsequent parts proceed sequentially mod 12:  
`d9SignIndex = (startingSignIndex(d1RashiIndex) + partZeroBased) % 12`.

## Cross-Verification Equivalence
Our independent Python generator (`tools/generate_phase5b2d_reference_fixtures.py`) computes D9 using the equivalent **element rule** (Fire → Mesha, Earth → Makara, Air → Tula, Water → Karka) in integer arcseconds. All 108 subdivisions and boundary vectors match identically.

## Special Cases
- **D9 Ascendant / Navamsa Lagna:** Computed identically from the sidereal Ascendant longitude; `null` when Ascendant is undefined (e.g., polar latitudes).
- **Rahu & Ketu:** Derived from the existing Mean Lunar Node convention (`Ketu = Rahu + 180°`). Because 180° is always `6 × 30°`, Rahu and Ketu always occupy opposite (7th-apart) signs in D9 as well as D1.
- **Vargottama:** True iff `d1Rashi.index == d9Rashi.index`. Exhaustive count across all 108 subdivisions is **12** (exactly one per Rashi).
- **Multi-planet occupancy:** `NavamsaChart.grahasInD9Rashi(rashiIndex)` retains all co-occupying Grahas without overwriting or truncating.
