# Phase 5B.2-F — Ashtakoota Calculation Specification

- **Rule set ID:** `ASHTAKOOTA_NORTH_INDIAN_V1`
- **Maximum score:** `36.0` (sum of 8 Kootas: `1 + 2 + 3 + 4 + 5 + 6 + 7 + 8`)
- **Ayanamsa:** Mean Lahiri polynomial (preliminary pending printed Indian Astronomical Ephemeris validation)
- **Directional neutrality:** Default mode is `SHOW_BOTH_ORDERINGS`. Bride/groom roles are NEVER inferred from names, gender, or profile attributes.

## Koota Definitions
1. **Varna (1 pt, directional):** Sign-element rank (Water 3, Fire 2, Earth 1, Air 0). Groom rank ≥ Bride rank → `1.0`, else `0.0`. Mandatory cultural safeguard states this NEVER refers to caste, social class, profession, or human worth.
2. **Vashya (2 pts):** Longitude-aware groups (`Chatushpada`, `Manava`, `Jalachara`, `Vanachara`, `Keeta`) with classical `15°` dual-sign splits for Sagittarius (`0–15°` Manava, `15–30°` Chatushpada) and Capricorn (`0–15°` Chatushpada, `15–30°` Jalachara). Includes fractional values `0.5`, `1.0`, `1.5`, and `2.0`.
3. **Tara (3 pts):** Inclusive Nakshatra count mod 9 in both directions. Remainders `{3, 5, 7}` are inauspicious. Both auspicious → `3.0`; one → `1.5`; neither → `0.0`.
4. **Yoni (4 pts):** 27 Nakshatras mapped to 14 animal symbols with a symmetric 14×14 integer matrix (`0..4`).
5. **Graha Maitri (5 pts):** Natural friendship (`Naisargika Maitri`) between Moon-sign lords (reusing `GrahaClassificationTable.rashiLord`): F/F or same lord `5.0`, F/N `4.0`, N/N `3.0`, F/E `1.0`, N/E `0.5`, E/E `0.0`.
6. **Gana (6 pts, directional):** Deva/Manushya/Rakshasa using Muhurta Chintamani directional matrix (`D-M = 6`, `M-D = 5`, `R-D = 1`, `D-R / M-R / R-M = 0`).
7. **Bhakoot (7 pts):** Relative Rashi distance: `1/1, 1/7, 3/11, 4/10` → `7.0`; `2/12, 5/9, 6/8` → `0.0`.
8. **Nadi (8 pts):** Serpentine 27-Nakshatra cycle (`Aadi`, `Madhya`, `Antya`). Different → `8.0`, same → `0.0`. Zero medical/genetic/fertility claims.

## Incomplete Data Integrity
- Missing Moon sign/Nakshatra produces `CompatibilityFactorStatus.UNAVAILABLE` (never `0`).
- Incomplete evaluations never inflate or normalize partial sums into `/36`.
