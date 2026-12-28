# Phase 5B.3 — Known Limitations & Carried-Forward Items

## Carried-Forward Scientific & Ephemeris Limitations
1. **Preliminary Mean Lahiri Ayanamsa:** Calculations continue to carry `isPreliminaryLahiri = true` pending validation against the authoritative printed Indian Astronomical Ephemeris (IAE) reference table. Do not claim full production astrology accuracy while validation is pending.
2. **Unequal House Cusps (Sripati):** Full printed reference verification of unequal Bhava cusps remains pending.
3. **Sampled Dasha Uncertainty Bounds:** `DashaUncertaintyEvaluator` explicitly reports `isMonotonicEnvelopeProven = false` and `areRangesProvenEnvelopes = false`. Displayed ranges represent sampled estimates only, not formally proven continuous mathematical bounds.

## Phase 5B.3 Operational & Environment Limitations
4. **Unverified Live Supabase Deployment:** Updated `supabase/functions/ai-proxy/` source code has **NOT** been deployed to `vdumcpaxmdgjzmfxeplu`. Live HTTP end-to-end checks against Gemini remain **NOT executed**.
5. **No Emulator / Physical Device Screenshots:** Build container has no ADB or emulator; visual verification of the new mode selector, consent preview dialog, category chips, Roman Telugu prompt card, and Telugu wrapping on physical devices remains pending.
6. **No Git Push / Remote CI Access:** Container workspace is not a `.git` repository and has no `gh` CLI; commit creation, push to `Spkumar14352/Shubhodayam-`, and remote GitHub Actions verification must be performed outside this container.
7. **Third-Party AI Provider Terms & Retention:** While the app sends zero PII, disables cross-user caching (`cacheTtlMs: 0`), and redacts personalized report excerpts, exact Gemini API retention and processing terms depend on the Supabase-configured provider account/tier and must be verified by the operator before public launch.
8. **Pre-existing Lint Warnings:** `lintDebug` reports 141 pre-existing warnings and 2 hints (0 errors), including 7 pre-existing `UseKtx` style warnings in `AiReportService.kt`.
9. **Out-of-Scope Features:** Subscriptions, payments, consultations, credits, multi-provider AI (OpenAI/Claude), and Phase 5B.4 features are intentionally excluded.
