# Phase 5B.2-E — Antardasha & Pratyantardasha Specification

## Proportional Rule
Within any parent period of **unclamped** theoretical duration `P = theoreticalFullEndUtc - theoreticalFullStartUtc` (in integer seconds), the 9 child periods rotate starting from the parent's lord:

- For child index `0..7`: `childSec = roundHalfUp(P * childYears / 120)` using `MathContext(24, RoundingMode.HALF_UP)`.
- For child index `8` (final child): `childSec = P - sum(allocated 0..7)` so child durations sum **exactly** to `P` with zero cumulative rounding drift.

## Critical Partial Birth-Period Guarantee
When the birth Mahadasha is partially elapsed (`elapsedSeconds > 0`), its `theoreticalFullStartUtc = birthUtc - elapsedSeconds` precedes `birthUtc`.
- **Antardashas** partition `[theoreticalFullStartUtc, firstMahadashaEndUtc)`. Children ending at or before `birthUtc` are omitted; the child straddling `birthUtc` preserves its theoretical start and displays `startUtc = birthUtc` with `isPartialBirthPeriod = true`.
- **Pratyantardashas** follow the identical rule against the parent Antardasha's unclamped `[theoreticalFullStartUtc, theoreticalFullEndUtc)`.
- **Nested periods are NEVER restarted at birth.**

Verified against 28 synthetic reference profiles generated independently in Python (`phase5b2e_reference_fixtures.json`) and full-period exact-sum assertions in `Phase5B2EDashaTransitTest`.
