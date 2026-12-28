# Phase 5B.2-F — QA Test Report

| Verification Check | Result | Details |
|---|---|---|
| `:app:testDebugUnitTest` | **PASS** | `57` suites, `355` tests, `0` failures, `0` errors, `0` skipped (`Phase5B2EDashaTransitTest`: 19, `Phase5B2FCompatibilityTest`: 13) |
| `:app:assembleDebug` | **PASS** | `34,969,385` bytes, SHA-256 `5bb1623034e17c2ce293ba813232d535d1d7ba403d8f5c60e6e71bf890988e56` |
| `:app:lintDebug` | **PASS** | `0` errors, `141` warnings, `2` hints (**0 issues touching new `compatibility` files**) |
| `check_static_hygiene.mjs` | **PASS** | `0` findings |
| Backend & hygiene Node tests | **PASS** | `36/36` tests passed |
| Robolectric offline SDK SHA-512 check | **PASS** | All 4 SDK artifact sets verified |

## Coverage Highlights
- Transit normal Sun (410 d) and Moon cycles produce zero false retrograde repeat flags.
- Mean lunar nodes (Rahu/Ketu) classify as `MEAN_NODE_REGRESSION`.
- Exact `730d + 1s` search duration rejected.
- Dasha ±0.05° Ayanamsa propagation and interior monotonicity verification.
- Exhaustive 729 Nakshatra & 144 Rashi checksums + 28 diverse reference cases verified against independent Python fixtures.
- Self-comparison, under-18, pre-1906 India unknown-time, incomplete `/36` inflation, and unknown-time noon/midnight invention guards all verified.
- Kuja Dosha 3-frame separation + cancellation notes + anti-fear wording checks verified.
