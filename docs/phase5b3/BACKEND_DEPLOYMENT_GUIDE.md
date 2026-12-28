# Phase 5B.3 — Backend Deployment Guide (`ai-proxy`)

> **DEPLOYMENT STATUS: NOT DEPLOYED.** Changes under `supabase/functions/ai-proxy/` exist in source only. Live endpoint verification against `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy` has **NOT** been executed.

## Target Project
- **Project Ref:** `vdumcpaxmdgjzmfxeplu`
- **URL:** `https://vdumcpaxmdgjzmfxeplu.supabase.co`
- **Function to Deploy:** `ai-proxy` ONLY
- **Unmodified Functions (DO NOT redeploy/alter):** `cricket-proxy`, `live-status`, `delete-account`
- **Database Migrations:** **None**

## Required Supabase Secrets (Names Only — Never Commit Values)
Ensure the following secret names are configured in the existing Supabase project before deploying:
- `GEMINI_API_KEY`
- `GEMINI_MODEL`
- `GEMINI_FALLBACK_MODEL`
- `GEMINI_API_VERSION`
- `AI_PANDIT_MAX_OUTPUT_TOKENS`
- `AI_RATE_LIMIT_USER_PER_MIN`
- `AI_DAILY_USER_LIMIT`
- `AI_DAILY_GLOBAL_LIMIT`

## Pre-Deployment Verification Checklist
1. Confirm Node tests pass locally:
   ```bash
   node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs supabase/tests/ai_proxy_personalized.test.mjs .github/scripts/check_static_hygiene.test.mjs
   ```
2. Confirm static hygiene passes:
   ```bash
   node .github/scripts/check_static_hygiene.mjs
   ```

## Deployment Command
```bash
supabase functions deploy ai-proxy --project-ref vdumcpaxmdgjzmfxeplu
```

## Post-Deployment Smoke Checks (Manual — Pending)
1. **GENERAL mode without context:** `POST /functions/v1/ai-proxy` with valid JWT and `mode: "GENERAL"` returns HTTP `200` and grounded general response.
2. **GENERAL mode with unexpected `astrologyContext`:** rejected with HTTP `400`.
3. **PERSONALIZED_ASTROLOGY without `consentConfirmed: true`:** rejected with HTTP `400`/`403`.
4. **PERSONALIZED_ASTROLOGY with unknown/PII key (e.g., `name`, `birthDate`, `latitude`):** rejected with HTTP `400`.
5. **PERSONALIZED_ASTROLOGY with valid `5b3-astro-ctx-v1` + `consentConfirmed: true`:** returns HTTP `200`, non-predictive tone, and no cross-user cache headers.
6. **Report submission with `isPersonalized: true`:** server redacts `excerpt` to `"[personalized_astrology_response_redacted]"`.
