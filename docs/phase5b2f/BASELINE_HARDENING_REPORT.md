# Phase 5B.2-F — Baseline Hardening Report

## A1. Planetary Transit Retrograde Repeat Correction
- **File:** `app/src/main/java/com/example/astrology/transit/PlanetaryTransitEngine.kt`, `TransitModels.kt`, `PlanetaryTransitsScreen.kt`
- **Issue:** Previously, re-entering a previously visited Rashi or Nakshatra during a long search window could be misclassified as a retrograde repeat — including normal annual Sun cycles, monthly Moon cycles, and mean lunar node regression (Rahu/Ketu).
- **Resolution:**
  - Added `TransitTraversalKind` enum (`NORMAL_FORWARD`, `NORMAL_CYCLE_COMPLETION`, `RETROGRADE_REENTRY`, `DIRECT_REENTRY_AFTER_RETROGRADE`, `MEAN_NODE_REGRESSION`).
  - Tracked unwrapped sidereal longitude and per-bucket retrograde exit state.
  - Subdivided steps near planetary stations (`|speed| < 0.25°/day` or sign reversal) into `6` sub-segments (`STATION_SUBSTEP_MIN_SECONDS = 3_600L`).
  - Enforced exact fractional-day max search window via `Duration.between(...).compareTo(Duration.ofDays(730)) > 0`.
  - Bumped `TransitSnapshot.CONVENTION_VERSION` from `5b2e-transit-v1` to `5b2f-transit-v1`.
- **Verification:** `sunAndMoonNormalCyclesAreNeverFlaggedAsRetrogradeRepeat`, `meanLunarNodesClassifyAsMeanNodeRegressionWithoutRetrogradeRepeatFlag`, `transitSearchEnforcesExactFractionalDayMaxDuration`.

## A2. Vimshottari Dasha Uncertainty Envelope Hardening
- **File:** `app/src/main/java/com/example/astrology/dasha/DashaUncertaintyEvaluator.kt`, `DashaModels.kt`, `DashaTimelineScreen.kt`
- **Issue:** Endpoint-only ranges could appear as guaranteed envelopes without proving interior Moon monotonicity or propagating Mean Lahiri Ayanamsa uncertainty.
- **Resolution:**
  - Added `DashaUncertaintyReport.AYANAMSA_UNCERTAINTY_MARGIN_DEG = 0.05`.
  - Added dense `expandedCandidateLords(...)` sampling across `[startMoon - 0.05°, endMoon + 0.05°]`.
  - Sampled 8 interior points to verify strict forward Moon monotonicity before marking ranges as proven (`isMonotonicEnvelopeProven`).
  - Updated UI (`DashaTimelineScreen.kt`) to display explicit "Approximate range only" labels whenever monotonicity/boundary stability is not proven.
  - Bumped `DashaTimeline.CONVENTION_VERSION` from `5b2e-vimshottari-v1` to `5b2f-vimshottari-v1`.
- **Verification:** `dashaUncertaintyPropagatesAyanamsaMarginAndTracksMonotonicity`.
