# Phase 5B.2-C — Janma Kundali Engine Architecture

## Design Principles
1. **100% Offline-First:** Zero network, cloud, AI Pandit, or Supabase calls during chart calculation.
2. **Reuse Verified Phase 5B.2-A/B Layers:**
   - `EphemerisProvider` / `AstronomyEngineProvider` (`io.github.cosinekitty:astronomy:2.1.19`, MIT)
   - `LahiriAyanamsaCalculator` (Mean Lahiri IAU 1976 polynomial)
   - `MeanLunarNodeCalculator` (Meeus Ch. 47, exact 180° opposition)
   - `VedicClassifier` (12 Rashis, 27 Nakshatras, 108 Padas)
   - `BirthChartReadinessValidator` & `HistoricalTimeZoneConverter`
3. **Explicit Epistemic Honesty:** Preliminary Mean Lahiri precision, non-physical lunar node flags, Whole-Sign vs Bhava Chalit distinction, and no predictive text.

## Module Layout
- `com.example.astrology.kundali.KundaliModels` — immutable value models and bilingual disclaimers.
- `com.example.astrology.kundali.AscendantCalculator` — deterministic ecliptic-horizon Ascendant solver.
- `com.example.astrology.kundali.JanmaKundaliEngine` — orchestrates readiness validation, ephemeris snapshot, Navagraha computation, Ascendant, Whole-Sign houses, and uncertainty evaluation.
- `com.example.screens.kundali.SouthIndianRashiChart` — pure grid layout spec (`SouthIndianChartLayout`) + Compose renderer.
- `com.example.screens.kundali.JanmaKundaliScreen` — presentation screen wired to `MainViewModel.kundaliUiState`.

## Data Flow
```
BirthProfile (encrypted on disk)
   └─▶ BirthChartReadinessValidator.evaluate(profile)
          ├─ Ready / ApproximateBirthTime ─▶ JanmaKundaliEngine.buildChart(input) ─▶ FullChart
          ├─ BirthTimeUnknown             ─▶ 5-sample full civil-date evaluation  ─▶ UnknownTimeSummary
          └─ Pre-1906 / Unresolved TZ / Invalid / Unsupported Date                ─▶ Blocked
```

## Non-Goals (Out of Scope for Phase 5B.2-C)
No D9 Navamsa, no Bhava Chalit unequal cusps, no North Indian diamond chart, no Vimshottari Dasha, no Ashtakavarga/Guna Milan, no horoscope predictions, and no LLM interpretation pipeline.
