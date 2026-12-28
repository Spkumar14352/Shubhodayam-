# Regression Test Report — Phase 5B.2-D

## Baseline Preservation
- **Phase 5B.2-C.1 Baseline:** 54 suites, **311 tests**, 0 failures, 0 errors, 0 skipped.
- **Phase 5B.2-D Result:** **55 suites, 323 tests, 0 failures, 0 errors, 0 skipped**.
- **Net Change:** +1 suite (`Phase5B2DNavamsaBhavaTest`), **+12 new tests**, **0 regressions**.

## Preserved Existing Capabilities
- **AI Pandit / Gemini proxy:** Untouched; all `ai_proxy_pandit.test.mjs` contract tests pass (`36/36` combined Node suite).
- **Live TV / YouTube discovery:** Untouched; `live_status_discovery.test.mjs` passes.
- **GPS Temple Discovery & Haversine straight-line labeling:** Untouched.
- **Panchangam engine & Astronomy Engine (`io.github.cosinekitty:astronomy:2.1.19`):** Untouched; all existing ephemeris, sunrise/moonrise, and Ascendant branch tests pass (including Arctic `Tromsø` fix).
- **Birth Profile Management & Encryption:** Preserved and hardened with reboot-safe pending-reset markers and unknown-time timezone/pre-1906 checks.
- **South Indian D1 Chart contract:** `SouthIndianRashiChart` preserves `testTag("south_indian_rashi_chart")` and `rashi_cell_0..11` while delegating to the generalized `SouthIndianChartGrid(...)` reused by D9 Navamsa.
- **Pilgrimage Planner & Privacy/Security Controls:** Untouched; static hygiene scan reports `0 findings`.
