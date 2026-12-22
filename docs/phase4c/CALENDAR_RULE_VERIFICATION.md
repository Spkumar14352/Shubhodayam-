# Shubhodayam — Phase 4C Calendar Rule Verification

## Rules Added to `data/festivalRules.ts`

All 19 entries in `FestivalCompanionCatalog.kt` are now backed by executable lunar-calendar rules in `data/festivalRules.ts` (`isRuleBacked = true`):

| Rule ID | Type | Lunar Specification | Kala | Major | Offsets |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `guru_purnima` | `tithi` | Ashadha, Shukla, Tithi 15 (Purnima) | `sunrise` | Yes | — |
| `navaratri` | `tithi` | Ashwayuja, Shukla, Tithi 1 (Pratipada) | `sunrise` | Yes | `durgashtami` (`+7` days), `mahanavami` (`+8` days) |
| `ratha_saptami` | `tithi` | Magha, Shukla, Tithi 7 (Saptami) | `sunrise` | Yes | — |

## Automated Rule Invariants Verified

`Phase4CCalendarTest.newlyAddedFestivalRulesComputeOncePerYearAcross2025To2028` executes the compiled `FestivalCalendar` engine (generated from `data/festivalRules.ts` via Gradle task `:app:copyFestivalData`) for Hyderabad coordinates across **2025, 2026, 2027, and 2028** (leap year) and asserts:

- `guru_purnima` appears **exactly once** per calendar year (`2025`–`2028`).
- `ratha_saptami` appears **exactly once** per calendar year (`2025`–`2028`).
- `navaratri` begins **exactly once** per calendar year (`2025`–`2028`).
- `durgashtami` occurs **exactly 7 days** after `navaratri` start each year.
- `mahanavami` occurs **exactly 8 days** after `navaratri` start each year.
- All three rules also compute cleanly for international coordinates (San Francisco, `37.7749, -122.4194`).

Additional calendar edge cases verified in `Phase4CCalendarTest`:
- Year boundary transition (`2026-12-31 → 2027-01-01`) and leap day (`2028-02-29 → 2028-03-01`) return non-blank `tithiEn`, `nakshatramEn`, `sunrise`, `sunset`, and `maasamEn`.
- `CalendarPanchangCache` isolates keys by `cityId|date|zoneId|calcVersion`, respects its bounded LRU capacity, and supports `invalidateCity()` and `invalidateAll()`.

## Transparent Limitation — Varjyam

- **Varjyam** is not currently calculated by `AstronomyEngine`.
- The Date Detail Panel displays an honest note: *"Varjyam is not calculated by the current astronomy engine."* No estimated or hardcoded Varjyam timings are fabricated.

## Regional Note

Festival dates are derived from the Telugu (amanta) lunar calendar rule set at the selected city's latitude/longitude. Local temple or regional panchangam conventions may occasionally differ by one day when a tithi straddles sunrise or sunset boundaries.
