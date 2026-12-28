# Phase 5B.3 — Astrology Context Contract (`5b3-astro-ctx-v1`)

## Overview
`PanditAstrologyContext` defines the strict, versioned, zero-PII contract exchanged between the Android client (`app/src/main/java/com/example/services/PanditAstrologyContext.kt`) and the Supabase Edge Function (`supabase/functions/ai-proxy/pandit.ts`).

## Limits & Freshness Rules
- **Schema Version:** `"5b3-astro-ctx-v1"`
- **Max Serialized Size:** `4096` bytes (`MAX_ASTROLOGY_CONTEXT_BYTES`)
- **Max Context Staleness:** `7` days (`MAX_CONTEXT_STALENESS_DAYS`)
- **Strict Allowlist:** Server rejects any unknown top-level or nested keys with HTTP `400`.
- **Mode Rules:**
  - `GENERAL`: `astrologyContext` MUST be omitted/null.
  - `PERSONALIZED_ASTROLOGY` / `DAILY_PERSONAL_GUIDANCE`: `consentConfirmed === true` AND a valid `astrologyContext` object are required.

## Allowed Derived Fields
- Schema & generation metadata: `schemaVersion`, `generatedDateIso` (date only, no exact timestamp), `calculationStatus` (`FULL` / `PARTIAL` / `UNAVAILABLE`), `preliminaryLahiri` (`true`), `birthTimeAccuracy` (coarse accuracy class only, never raw time).
- Core chart placements (when stable/available): `moonRashi`, `moonNakshatra`, `moonPada` (withheld when unknown/unstable), `lagnaRashi` (withheld when birth time is unknown or unstable).
- Planetary positions summary: bounded allowlisted array of planet sign/house/retrograde/stability attributes (no exact birth coordinates or raw UTC epochs).
- Vimshottari Dasha summary: current Mahadasha/Antardasha/Pratyantardasha lords, coarse period dates, and explicit sampled-estimate uncertainty flags (`isMonotonicEnvelopeProven = false`).
- Transit summary: reference date, Moon/major planet transit Rashis, and optional Sade Sati phase label.
- Optional Panchangam summary: today's coarse Tithi/Nakshatra/Vara/Yoga labels (no user coordinates).

## Explicitly Forbidden PII Keys (`FORBIDDEN_PII_KEYS`)
Rejected on both client (`hasForbiddenPiiKeys`) and server (strict allowlist):
- `name`, `displayName`, `fullName`, `profileId`, `userId`, `id`
- `birthDate`, `dob`, `dateOfBirth`, `birthTime`, `timeOfBirth`, `exactBirthTime`
- `birthplace`, `birthPlace`, `city`, `placeName`, `address`, `country`, `state`
- `latitude`, `lat`, `longitude`, `lon`, `lng`, `coordinates`, `gps`, `location`
- `timeZone`, `timezone`, `timeZoneId`, `utcOffset`
- `email`, `phone`, `phoneNumber`, `deviceId`, `androidId`, `token`, `jwt`, `accessToken`, `refreshToken`
- `partner`, `spouse`, `family`, `partnerProfile`, `familyMembers`

## Unknown Birth Time Behavior
When `birthTimeAccuracy == UNKNOWN` or chart stability is uncertain:
- `lagnaRashi` and unstable Nakshatra/Pada/house assignments are withheld instead of guessed.
- The server receives explicit uncertainty metadata and instructs Gemini to avoid asserting Rising sign, exact house placements, or precise Dasha transition dates.
