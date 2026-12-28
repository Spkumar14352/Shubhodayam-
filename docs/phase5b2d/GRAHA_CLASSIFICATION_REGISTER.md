# Graha Classification Register

**Module:** `com.example.astrology.kundali.GrahaClassificationTable`  
**Convention Source:** Standard Brihat Parashara Hora Shastra (BPHS) sign tables.  
**Scope:** Structural lookup classifications **only** — no Shadbala/numerical strength scores, yoga claims, doshas, remedies, or predictions.

## Rashi Lords (`0 = Mesha … 11 = Meena`)
| Index | Rashi | Traditional Lord |
|---|---|---|
| 0 | Mesha | Mars (Kuja) |
| 1 | Vrishabha | Venus (Shukra) |
| 2 | Mithuna | Mercury (Budha) |
| 3 | Karka | Moon (Chandra) |
| 4 | Simha | Sun (Surya) |
| 5 | Kanya | Mercury (Budha) |
| 6 | Tula | Venus (Shukra) |
| 7 | Vrischika | Mars (Kuja) |
| 8 | Dhanu | Jupiter (Guru) |
| 9 | Makara | Saturn (Shani) |
| 10 | Kumbha | Saturn (Shani) |
| 11 | Meena | Jupiter (Guru) |

## Classical Physical-Planet Dignities
| Graha | Exaltation (Uchcha) | Debilitation (Neecha) | Own Signs (Swakshetra) |
|---|---|---|---|
| Sun (Surya) | Mesha (0) | Tula (6) | Simha (4) |
| Moon (Chandra) | Vrishabha (1) | Vrischika (7) | Karka (3) |
| Mars (Kuja) | Makara (9) | Karka (3) | Mesha (0), Vrischika (7) |
| Mercury (Budha) | Kanya (5) | Meena (11) | Mithuna (2), Kanya (5) |
| Jupiter (Guru) | Karka (3) | Makara (9) | Dhanu (8), Meena (11) |
| Venus (Shukra) | Meena (11) | Kanya (5) | Vrishabha (1), Tula (6) |
| Saturn (Shani) | Tula (6) | Mesha (0) | Makara (9), Kumbha (10) |

Every debilitation sign is verified by unit test to equal `(exaltation + 6) % 12`.

## Explicit Lunar Node Exclusions (Rahu & Ketu)
- `isPhysicalPlanet = false`
- `exaltationRashiIndex = null`
- `debilitationRashiIndex = null`
- `ownRashiIndices = emptySet()`
- `dignity = GrahaDignity.NOT_APPLICABLE_NODE`
- Rationale: Rahu and Ketu are mathematical lunar-orbit intersection nodes (not physical planets), and node dignities vary across lineages. The UI explicitly labels them as mathematical lunar nodes.

## Additional Displayed Metadata
- Sidereal and tropical longitudes
- Nakshatra name, Pada (`1..4`), and Vimshottari Nakshatra lord (`NakshatraLords.lordForNakshatraNumber`)
- Derived D9 Navamsa sign, subdivision part (`1..9`), and Vargottama flag
- Motion status (`DIRECT`, `RETROGRADE`, `STATIONARY`, `MEAN_RETROGRADE_NODE`) and daily speed (`°/day`)
