# Birthplace Discrepancy Report

**Catalog:** `BirthplaceCatalog.kt` v1.2.0 (47 total entries, live Wikidata CC0 Q-IDs)  
**Summary:** **45 `VERIFIED_CROSSCHECKED`**, **2 `DISCREPANCY_FLAGGED`**, **0 `UNVERIFIED`**.  
**Policy:** Coordinates are **not** silently overwritten. Both entries retain transparent city/metropolitan centroid flags and trigger conservative D9 sensitivity warnings when marked approximate.

## Flagged Discrepancies (Carried Forward & Documented)
| Catalog ID | City | Wikidata Q-ID | Offset vs Wikidata | Explanation & Impact |
|---|---|---|---|---|
| `in_ap_visakhapatnam` | Visakhapatnam | `Q200016` | **7.850 km** | Urban/coastal sprawl centroid convention difference between catalog municipal reference and Wikidata point. On a `3°20′` D9 Navamsa boundary, `~0.07°` longitude shifts Local Apparent Sidereal Time by `~17 s`, which can flip D9 Lagna. |
| `in_dl_delhi` | Delhi | `Q1353` | **16.256 km** | NCT metropolitan centroid vs historic New Delhi / Old Delhi reference point. Shifts longitude by `~0.15°` (`~36 s` LST), making D9 Lagna sensitive when near a `3°20′` subdivision edge. |

## Mitigation in Phase 5B.2-D
- `IntervalBoundaryAnalyzer.isD9LagnaCoordinateSensitive()` evaluates `±0.05°` cardinal offsets around approximate city/town centroids (`~5.5 km` check) and sets `coordinateSensitiveD9Lagna = true` whenever D9 Lagna flips.
- `UncertaintyAssessment.isDefiniteD9Chart` becomes `false` and the UI surfaces a bilingual centroid-sensitivity warning.
- Users needing higher D9 Lagna precision should supply exact hospital/maternity coordinates rather than relying on a city centroid.
