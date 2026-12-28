# Phase 5B.2-E — Dasha Year Convention Policy

Shubhodayam **never** silently mixes Vimshottari year lengths. Every calculation, UI view, cache key (`DashaUiState.Loaded.yearConvention`), and exported fixture declares an explicit `DashaYearConvention`:

| Enum ID | Seconds / Year | Days / Year | 120-Year Span | Notes |
|---|---:|---:|---:|---|
| `MEAN_JULIAN_365_25` *(default)* | `31,557,600` | `365.25` | `3,786,912,000 s` (43,830 d) | Deterministic default astronomical year. Matches fixed-year modern Jyotish software. |
| `SAVANA_360` | `31,104,000` | `360.0` | `3,732,480,000 s` (43,200 d) | Traditional 12 × 30-day Savana year (~118.28 Gregorian years over 120 Savana years). |
| `MEAN_TROPICAL_365_2422` | `31,556,926` | `365.2422` | `3,786,831,120 s` (~43,829.06 d) | Mean tropical solar year; tracks calendar dates closely over a century. |

Changing the selected year convention chip in the Dasha tab immediately invalidates `DashaUiState` and recomputes the timeline off the main thread.
