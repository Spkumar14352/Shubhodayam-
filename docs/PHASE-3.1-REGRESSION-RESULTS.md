# Phase 3.1 Automated Regression Results

**Execution Date:** 2026-12-22
**Command:** `./gradlew :app:testDebugUnitTest --no-daemon` (after `./gradlew clean --no-daemon` and `./gradlew :app:assembleDebug --no-daemon`)

## Android Unit & Robolectric Tests
- **Suites:** `22` (up from `21` in Phase 3)
- **Total Tests:** `140` (up from `135` in Phase 3)
- **Passed:** `140`
- **Failures:** `0`
- **Errors:** `0`
- **Skipped:** `0`
- **Duration:** `1m 9s`

### Phase 3 & 3.1 Suites Highlight
- `com.example.phase3.Phase3SecurityAndRegressionTest`: `8 / 8` passed (Keystore session encryption/migration/corruption, AI report online/offline/bounds/cancellation, news URL deduplication, bilingual privacy disclosures, year boundary & leap-day Panchangam, cricket match ordering, 11 Live TV YouTube channel ID validation).
- `com.example.phase3_1.Phase3_1ReleaseCandidateTest`: `5 / 5` passed (encrypted AI report queue migration & corruption recovery, fail-closed encryption failure, retry sync idempotency stability & sensitive-text scrubbing & HTTP 400 permanent failure & 7-day retention pruning, `AiReportSyncWorker` empty-queue execution, 2027 festival calendar sanity including Ugadi and Sankranti).

## Backend Contract & Regression Tests
- **Command:** `node --test supabase/tests/backend_contracts.test.mjs`
- **Tests:** `6 / 6` passed (`0` failures, `0` skipped, `149.5 ms`)
- Verifies:
  1. `cricket-proxy` HTTP `429` before fresh or stale cache lookups (no `STALE` inside rate-limit rejection block) and separate global upstream quota accounting.
  2. `live-status` HTTP `429` before fresh or stale cache lookups and separate global upstream quota accounting.
  3. `ai-proxy` rate limit before cache, `clientReportId` validation, `23505` deduplication, and `42703`/`PGRST204` fallback.
  4. `live-status` `CHANNEL_IDS` exact sync with the 11 configured `youtubeChannelId` entries in `Channel.kt`.
  5. Zero static `x-app-client-token` headers or hardcoded `AIza...` keys across Edge Functions; JWT verification via `db.auth.getUser(jwt)`.
  6. Phase 3 and optional Phase 3.1 SQL migrations enforce RLS and `service_role`-only grants.

## Scope Not Executed in This Container
- Interactive UI walkthrough across all 20 modules (light/dark, Telugu/English, live streaming audio/video, AdMob ad rendering) requires an Android emulator or physical device; tracked in `docs/PHASE-3.1-DEVICE-QA.md`.
