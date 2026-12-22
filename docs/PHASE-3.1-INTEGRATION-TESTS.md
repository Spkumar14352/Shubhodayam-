# Phase 3.1 Live Backend Integration Test Results

**Supabase Project:** `vdumcpaxmdgjzmfxeplu` (Mumbai, Free plan)
**Execution Date:** 2026-12-22
**Environment Constraint:** `.env` (`SUPABASE_ANON_KEY`) is **not** present in this container. No publishable key was hardcoded or guessed.

## Executed Live Probes

| Endpoint | Method | Auth Header | Expected | Actual | Result |
|----------|--------|-------------|----------|--------|--------|
| `/functions/v1/ai-proxy` | `POST` | None | `401` | `401` (`UNAUTHORIZED_NO_AUTH_HEADER`) | **PASS** |
| `/functions/v1/ai-proxy` | `POST` | `Bearer invalid.jwt.token` | `401` | `401` (`UNAUTHORIZED_INVALID_JWT_FORMAT`) | **PASS** |
| `/functions/v1/cricket-proxy` | `GET` | None | `401` | `401` (`UNAUTHORIZED_NO_AUTH_HEADER`) | **PASS** |
| `/functions/v1/cricket-proxy` | `GET` | `Bearer invalid.jwt.token` | `401` | `401` (`UNAUTHORIZED_INVALID_JWT_FORMAT`) | **PASS** |
| `/functions/v1/live-status` | `GET` | None | `401` | `401` (`UNAUTHORIZED_NO_AUTH_HEADER`) | **PASS** |
| `/functions/v1/live-status` | `GET` | `Bearer invalid.jwt.token` | `401` | `401` (`UNAUTHORIZED_INVALID_JWT_FORMAT`) | **PASS** |

*Note:* Previously reported `live-status` 404 from early Phase 3 is **resolved** — all three Edge Functions are live and enforcing JWT verification.

## Blocked Authenticated Integration Cases

The following live end-to-end tests could **not** be executed because `SUPABASE_ANON_KEY` (required to mint an anonymous Supabase Auth session JWT) is unavailable in this environment:

| Scenario | Status | Blocker |
|----------|--------|---------|
| Anonymous Supabase Auth signup, session persistence & token refresh | **BLOCKED** | Missing `SUPABASE_ANON_KEY` in container `.env` |
| Authenticated `ai-proxy` (`pandit`, `baby_names`, `greeting`, `invitation`) | **BLOCKED** | Missing `SUPABASE_ANON_KEY` |
| Authenticated `ai-proxy` (`report` insert + `clientReportId` dedup) | **BLOCKED** | Missing `SUPABASE_ANON_KEY` + optional Phase 3.1 migration/redeploy pending |
| Authenticated `cricket-proxy` cache hit/miss & HTTP `429` | **BLOCKED** | Missing `SUPABASE_ANON_KEY` |
| Authenticated `live-status` cache hit/miss & HTTP `429` | **BLOCKED** | Missing `SUPABASE_ANON_KEY` |
| Upstream quota exhaustion, timeout, missing provider secret tests | **BLOCKED** | Requires authenticated session + backend staging/env control |

## Local Automated Verification of Same Flows

- Offline fallback, invalid payload rejection, HTTP `400` permanent failure, HTTP `503`/transient retry, idempotency key stability across retries, and encryption/corruption recovery are verified locally via Robolectric in `Phase3SecurityAndRegressionTest` and `Phase3_1ReleaseCandidateTest`.
- Rate-limit-before-cache/stale ordering, `CHANNEL_IDS` parity, static-token absence, and SQL RLS/grants are verified via `node --test supabase/tests/backend_contracts.test.mjs`.
