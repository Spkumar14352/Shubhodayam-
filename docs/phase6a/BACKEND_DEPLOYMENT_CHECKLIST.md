# Phase 6A — Backend Deployment Checklist (`vdumcpaxmdgjzmfxeplu`)

> **CURRENT STATUS: NOT DEPLOYED / NOT LIVE-VERIFIED.** Do not create a separate Supabase project. Reuse only `https://vdumcpaxmdgjzmfxeplu.supabase.co`.

## 1. Edge Functions Inventory
| Function | Source Status | Deployment Status | Changes in 5B.3 / 6A |
|---|---|---|---|
| `ai-proxy` | Ready & Node-tested | **NOT DEPLOYED** | Phase 5B.3 personalized zero-PII validation, consent gate, read-only block, report redaction |
| `cricket-proxy` | Unchanged & Node-tested | External / Unverified | None |
| `live-status` | Unchanged & Node-tested | External / Unverified | None (11 enabled YouTube IDs synced with `Channel.kt`) |
| `delete-account` | Unchanged & Node-tested | External / Unverified | None (verify `20261223000000_phase5a1_account_deletion.sql` applied) |

## 2. Database Migrations
- **New Phase 6A / 5B.3 Migrations:** **None required.**
- **Existing Migrations to Confirm Applied on Live DB:**
  - `20261109000000_live_status_cache.sql`
  - `20261218000000_proxy_cache_and_rate_limits.sql`
  - `20261221000000_phase3_security_hardening_and_reports.sql`
  - `20261222000000_phase3_1_report_idempotency_and_maintenance.sql`
  - `20261223000000_phase5a1_account_deletion.sql`

## 3. Required Backend Secrets (Names Only — Never Values)
- `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL`, `GEMINI_API_VERSION`, `GEMINI_TIMEOUT_MS`
- `AI_PANDIT_MAX_OUTPUT_TOKENS`, `AI_RATE_LIMIT_USER_PER_MIN`, `AI_RATE_LIMIT_IP_PER_MIN`, `AI_DAILY_USER_LIMIT`, `AI_DAILY_GLOBAL_LIMIT`
- `AI_REPORT_RATE_LIMIT_USER_PER_MIN`, `AI_REPORT_RATE_LIMIT_IP_PER_MIN`, `AI_REPORT_DAILY_USER_LIMIT`
- `CRICKET_API_KEY`, `CRICKET_DAILY_UPSTREAM_LIMIT`
- `YOUTUBE_API_KEY`, `YOUTUBE_DAILY_UPSTREAM_LIMIT`
- `DELETE_ACCOUNT_RATE_LIMIT_USER_PER_MIN`, `DELETE_ACCOUNT_RATE_LIMIT_IP_PER_MIN`
- Optional attestation: `FIREBASE_PROJECT_NUMBER`

## 4. Deployment Commands (Execute Outside Container)
```bash
# 1. Confirm local checks pass
node .github/scripts/check_static_hygiene.mjs
node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs supabase/tests/ai_proxy_personalized.test.mjs .github/scripts/check_static_hygiene.test.mjs

# 2. Deploy ai-proxy to existing project
supabase functions deploy ai-proxy --project-ref vdumcpaxmdgjzmfxeplu
```

## 5. Post-Deployment Smoke Test Plan (Synthetic Test Accounts Only)
1. Confirm unauthenticated request and static anon-key request return HTTP `401`.
2. Confirm anonymous Auth session JWT works for `ai-proxy` (`GENERAL`), `cricket-proxy`, and `live-status`.
3. Confirm `GENERAL` with unexpected `astrologyContext` returns HTTP `400`.
4. Confirm `PERSONALIZED_ASTROLOGY` without `consentConfirmed: true` returns HTTP `400`.
5. Confirm `PERSONALIZED_ASTROLOGY` with PII key (`name`, `birthDate`, `latitude`) returns HTTP `400`.
6. Confirm valid `5b3-astro-ctx-v1` + `consentConfirmed: true` returns HTTP `200`, non-predictive tone, and no cross-user cache.
7. Confirm report with `isPersonalized: true` persists redacted excerpt `"[personalized_astrology_response_redacted]"`.
8. Confirm rate limit (`429` + `Retry-After`) and daily quota protection.
9. Confirm `delete-account` blocks cross-user IDs (`403`), requires `confirm: true` (`400`), cleans records before Auth removal, and works idempotently on a synthetic account.
10. Verify RLS blocks direct `anon`/`authenticated` reads/writes to server-only cache/rate-limit/report tables.
