# Phase 5B.2-E — QA Test Report

## Executed Verification Suite (All Sequential)

| Check | Command | Result |
|---|---|---|
| Android Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** — `56 suites, 342 tests, 0 failures, 0 errors, 0 skipped` |
| New Phase 5B.2-E Suite | `com.example.astrology.Phase5B2EDashaTransitTest` | **PASS** — `19 tests, 0 failures, 0 errors, 0 skipped` (`6.576s`) |
| Debug APK Build | `./gradlew :app:assembleDebug --no-daemon` | **PASS** — `34,729,558` bytes, SHA-256 `3261846525073e846080f1feb7e6c80251a2e573a0ee1215895252bfccd48ef0` |
| Android Lint | `./gradlew :app:lintDebug --no-daemon` | **PASS** — `0 errors, 141 warnings, 2 hints` |
| Static Manifest & Secret Hygiene | `node .github/scripts/check_static_hygiene.mjs` | **PASS** — `0 findings` |
| Node Backend / Live-Status / AI / Hygiene Tests | `node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs .github/scripts/check_static_hygiene.test.mjs` | **PASS** — `36/36 passed, 0 failed` |
| Offline Robolectric SDK Integrity | `ROBOLECTRIC_OFFLINE_VERIFY_ONLY=1 bash .github/scripts/prefetch_robolectric_sdks.sh` | **PASS** — all 4 SDK artifact sets SHA-512 verified |

## Coverage Highlights in `Phase5B2EDashaTransitTest`
1. Keystore fault injection (marker persist fail, prefs clear fail, alias delete fail, key recreate fail, post-ready marker cleanup fail, non-key marker cleanup fail, full post-failure recovery + restart persistence).
2. Birthplace centroid km radii (`Visakhapatnam 8.0 km`, `Delhi 17.0 km`), WGS-84 km→deg scaling, and full 9-Graha D9 stability + motion status population.
3. Vimshottari 120-year sum, 27 Nakshatra midpoints, 28 synthetic Python reference profiles across 3 year conventions, nested Antardasha/Pratyantardasha unclamped birth balance, and exact full-period sums.
4. Dasha uncertainty: approximate crossing Nakshatra boundary, approximate within single Nakshatra, unknown birth time (no noon/midnight, no dates), pre-1906 India blocked.
5. Gochara transits: Whole-Sign separation, null houses when natal absent, Saturn classification + anti-fear wording check, `> 730d` rejection, cooperative cancellation, and real March–April 2025 Mercury retrograde/direct station detection.
6. Cache invalidation version checks (`5b2e-v1`, `5b2e-vimshottari-v1`, `5b2e-transit-v1`).
