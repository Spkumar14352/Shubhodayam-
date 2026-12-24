# Phase 5B.2-C — South Indian D1 Rashi Chart Rendering Specification

## Fixed-Sign 4×4 Perimeter Grid (`SouthIndianChartLayout`)
Rashi indices match `LunarCalendar` / `VedicClassifier` (`0 = Mesha` .. `11 = Meena`):

| Col 0 | Col 1 | Col 2 | Col 3 |
|---|---|---|---|
| Meena (11) | Mesha (0) | Vrishabha (1) | Mithuna (2) |
| Kumbha (10) | *Center 2×2 Summary* | *Center 2×2 Summary* | Karka (3) |
| Makara (9) | *Center 2×2 Summary* | *Center 2×2 Summary* | Simha (4) |
| Dhanu (8) | Vrischika (7) | Tula (6) | Kanya (5) |

## Visual Conventions
- **Lagna (Ascendant):** Traditional double diagonal corner slashes in `BrandAntiqueGold` + `La` (English) / `ల` (Telugu) corner marker + subtle tinted background.
- **Moon Sign (Janma Rashi):** `M` / `రాశి` indicator in bottom-right corner.
- **Navagraha Labels:** `Su`/`సూ`, `Mo`/`చం`, `Ma`/`కు`, `Me`/`బు`, `Ju`/`గు`, `Ve`/`శు`, `Sa`/`శ`, `Ra`/`రా`, `Ke`/`కే`.
- **Retrograde Physical Planets:** Marked `(R)` / `(వ)` in error tint. Only physical planets (Mercury–Saturn) can carry `(R)`.
- **Lunar Nodes (Rahu/Ketu):** Marked `*` (never `(R)`), with legend explicitly explaining they are mathematical mean lunar nodes, not physical planets.
- **Multi-Planet Stacking:** `FlowRow` automatically wraps and reduces label size (`9.sp`) when 4+ grahas occupy one sign.
- **Responsive Layout:** `BoxWithConstraints` caps square grid width at `420.dp`, centered on tablets/foldables.
- **Theme Tokens:** Uses `BrandDeepTeal`, `BrandSecondaryTeal`, `BrandAntiqueGold`, `BrandCream`, and `MaterialTheme.colorScheme` (supports light & dark themes).

## Accessibility
- Every Rashi cell sets `Modifier.semantics { contentDescription = ... }` announcing Rashi name, Lagna/Moon status, and occupying Navagrahas in the active language.
- Every cell carries `testTag("rashi_cell_<index>")` and tap-to-highlight selection feedback.
- All companion tables (Planetary Positions & Whole-Sign Houses) provide structured text equivalents independent of the visual grid.
