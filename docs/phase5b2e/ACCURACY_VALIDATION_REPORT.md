# Phase 5B.2-E — Accuracy Validation Report

## 1. Automated Numerical Agreement
- **Vimshottari 120-Year Sequence:** Exact sum `7+20+6+10+7+18+16+19+17 = 120` years.
- **27 Nakshatra Midpoints:** **27/27 exact matches** (number, lord, nominal years) vs independent Python fixture.
- **28 Synthetic Birth Profiles:** **28/28 exact second-level matches** for `elapsedSeconds`, `remainingSeconds`, `theoreticalFullStartUtc`, `firstMahadashaEndUtc`, contiguous `[startUtc, endUtc)` boundaries, exact `120 × secondsPerYear` span, and all Mahadasha rows across all 3 `DashaYearConvention`s.
- **Nested Antardasha & Pratyantardasha:** Exact second-level match against independent Python reference for all tested partial birth periods (never restarted at birth) and zero rounding drift on full post-birth Mahadashas (`sum(children) == parent`).
- **Transit Event Search:** Adaptive scan + bisection (`<= 60 s` inner/fast, `<= 180 s` outer) verified to detect real Mercury retrograde and direct stations in the March–April 2025 window.

## 2. Explicit Accuracy Limitations (Carried Forward)
1. **Preliminary Mean Lahiri Ayanamsa:** Polynomial Mean Lahiri differs from printed IAE True Chitra Paksha Lahiri by nutation (~±17″). For a Moon moving ~0.55°/hour, ±17″ shifts Moon Nakshatra boundaries by roughly ~30 seconds, which can shift Vimshottari Mahadasha dates by several days on a 19–20 year period. Disclosed directly in UI warnings and method cards.
2. **Mean Lunar Nodes:** Rahu and Ketu use mean lunar node longitude (distinct from true osculating node); clearly labeled `MEAN_RETROGRADE_NODE`.
3. **Year-Length Sensitivity:** 360-day Savana years span ~118.28 Gregorian years over 120 Vimshottari years and can differ substantially from 365.25-day Julian dates. Controlled via explicit user selector (`DashaYearConvention`).
4. **External Validation Pending:** Printed IAE comparison and physical-device verification against authoritative reference Panchangam tables remain pending.
