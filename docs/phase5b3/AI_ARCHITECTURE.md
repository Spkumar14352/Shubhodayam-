# Phase 5B.3 — AI Architecture

## High-Level Flow
1. **Local Calculation (Device-Only):**
   - `JanmaKundaliEngine`, `DashaUncertaintyEvaluator`, and `PlanetaryTransitEngine` compute chart placements, Vimshottari Dasha periods, and current planetary transits locally using `io.github.cosinekitty:astronomy:2.1.19` (MIT).
   - No raw birth profile data leaves the encrypted local store (`BirthProfilesRepository`).
2. **Typed Zero-PII Context Assembly (`PanditAstrologyContext`):**
   - Only derived astrological attributes conforming to schema `"5b3-astro-ctx-v1"` are exported (no names, dates of birth, times, locations, coordinates, timezones, identifiers, or partner data).
   - `toPreviewLines()` generates an exact human-readable preview shown to the user before granting session consent.
3. **Explicit Session Consent & Isolation (`MainViewModel`):**
   - `panditConsentGranted` defaults to `false` and is **never persisted** across app restarts.
   - Conversations are held ephemerally in memory keyed by `(PanditMode, profileId)`.
   - Calling `invalidateKundali()` or changing/deleting a profile cancels in-flight Pandit requests, wipes personalized conversations and cached contexts, resets consent to `false`, and falls back to `GENERAL`.
   - In-flight replies whose `(mode, profileId)` no longer matches active state are discarded.
4. **Client Transport (`AiPanditService`):**
   - Enforces client-side consent verification and `hasForbiddenPiiKeys()` prior to sending any HTTP request.
   - Disables debug direct API key path for personalized modes so traffic strictly flows through `ai-proxy`.
   - Performs at most **1 bounded retry** (`400 ms` delay) on transient HTTP `502`/`503`/`504` only; never retries `400`, `401`, `403`, `429`, or coroutine cancellations.
   - Produces transparent offline responses via `OFFLINE_CURATED_GUIDANCE` (context summary / category guidance) or `VERIFIED_OFFLINE_INFO` when unavailable or consent is missing.
5. **Supabase Edge Function (`supabase/functions/ai-proxy/`):**
   - Parses request body up to `20_480` bytes.
   - Resolves `mode` (`GENERAL`, `PERSONALIZED_ASTROLOGY`, `DAILY_PERSONAL_GUIDANCE`) and optional `category`.
   - Rejects non-`GENERAL` requests without `consentConfirmed === true` or a valid `astrologyContext`.
   - Rejects unexpected `astrologyContext` on `GENERAL` mode.
   - Injects validated context inside a read-only `<CALCULATED_ASTROLOGY_DATA_READ_ONLY>` block separated from user input.
   - Sets `cacheTtlMs: 0, cacheInput: null` to prohibit cross-user caching.
   - Note: `ai-proxy` changes are implemented in source only and **NOT deployed** to `vdumcpaxmdgjzmfxeplu`.

## Response Source Badges (`PanditResponseSource`)
| Enum | Meaning |
|---|---|
| `AI` | Live AI response in `GENERAL` mode |
| `AI_WITH_HOROSCOPE` | Live AI response grounded in consented zero-PII astrology context |
| `VERIFIED_OFFLINE_INFO` | Local factual / consent-required / configuration notice |
| `OFFLINE_CURATED_GUIDANCE` | Deterministic offline summary or category guidance (no network) |
| `SERVICE_UNAVAILABLE` | Transient/upstream failure message with retry option |

## Safety & Tone Guardrails
System instructions in `pandit.ts` require non-predictive reflective framing, zero fear-mongering, no paid remedy/gemstone/pooja sales, resistance to prompt injection inside `<CALCULATED_ASTROLOGY_DATA_READ_ONLY>`, explicit uncertainty acknowledgment, and referral to licensed professionals for medical, legal, financial, or mental-health concerns.
