# Phase 5B.2-C — Birth Time Uncertainty & Responsible Astrology Report

## Three Accuracy Modes
1. **`EXACT`:** Computes full D1 chart, Ascendant, and Whole-Sign houses at the resolved UTC instant. Emits warnings if Lagna or Moon lies within `0.1°` of a Rashi/Nakshatra/Pada boundary, if birthplace uses centroid coordinates, or if `|lat| >= 66.5°`.
2. **`APPROXIMATE` (`±Δ min`, default `±30 min`, clamped `1..720`):** Evaluates **5 UTC samples** spanning `[t − Δ, t + Δ]`. Explicitly detects and warns in Telugu and English if Lagna Rashi, Moon Rashi, Moon Nakshatra, or Pada changes within the window.
   - Verified in `Phase5B2CKundaliValidationTest.approximateBirthTime_detectsLagnaInstability_acrossLargeWindow` (`±120 min` Tirupati window crosses multiple Lagna signs and sets `isLagnaStable = false`).
3. **`UNKNOWN`:**
   - **Never** fabricates 12:00 PM, midnight, or any substitute birth time.
   - Blocks Lagna, Whole-Sign Houses, and full D1 chart completely.
   - Evaluates **5 UTC samples** spanning the full local civil birth date in the birthplace's IANA time zone. Only exposes Moon Sign / Nakshatra / Pada if demonstrably unchanged across the entire day.

## Blocking Conditions (`JanmaKundaliResult.Blocked`)
- Pre-1906 Indian birth dates (`HistoricalVerificationRequired`).
- Ambiguous DST fall-back times without explicit UTC offset or nonexistent spring-forward gap times (`UnresolvedTimeZone`).
- Unrecognized IANA timezone ID (`UnresolvedTimeZone`).
- Invalid birthplace coordinates (`InvalidBirthplace`).
- Dates outside `1800–2200` (`UnsupportedCalculationDate`).

## Responsible Astrology Guardrails
- `ResponsibleAstrologyNotice` is rendered on **every** state of `JanmaKundaliScreen` (empty, blocked, unknown-time summary, full chart) in Telugu and English.
- States plainly that Vedic astrology is a traditional belief system whose interpretations are not scientifically established.
- Zero predictions, medical/death/financial claims, fear-based dosha assertions, or paid remedies.
