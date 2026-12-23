# Shubhodayam — RC1 Backend Verification Report

**Existing Supabase Project Reused:**
- **Project Name:** Shubhodayam
- **Project Reference:** `vdumcpaxmdgjzmfxeplu`
- **Project URL:** `https://vdumcpaxmdgjzmfxeplu.supabase.co`
- **Region:** Mumbai (`ap-south-1`)
- **Plan:** Free

**No new Supabase project was created. No schema migrations or Edge Functions were altered during Phase 5A.**

---

## 1. Local Contract & Migration Verification (Executed)

Command executed: `node --test supabase/tests/backend_contracts.test.mjs`  
**Result:** **6 / 6 passed (0 failed, 0 skipped, ~225 ms)**

Verified contracts:
1. `cricket-proxy` enforces HTTP `429` rate limits before fresh or stale cache returns.
2. `live-status` enforces HTTP `429` rate limits before fresh or stale cache returns.
3. `ai-proxy` enforces rate limits before cache and supports idempotent report submission (`clientReportId`).
4. `live-status` `CHANNEL_IDS` match Android `Channel.kt` configured YouTube channel IDs.
5. Edge Functions forbid static APK client tokens and verify JWTs via Supabase Auth.
6. Phase 3 and optional Phase 3.1 migrations preserve RLS and `service_role`-only grants.

## 2. Preserved Repository Database Artifacts

Migrations under `supabase/migrations/`:
- `20261109000000_live_status_cache.sql`
- `20261218000000_proxy_cache_and_rate_limits.sql`
- `20261221000000_phase3_security_hardening_and_reports.sql`
- `20261222000000_phase3_1_report_idempotency_and_maintenance.sql`

Edge Functions under `supabase/functions/`:
- `ai-proxy`
- `cricket-proxy`
- `live-status`
- `_shared/` (`security.ts` reads `Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")` strictly server-side)

## 3. Static Secret Audit (Executed)

- Scanned `app/src/main/`: **0** hardcoded `service_role`, `SUPABASE_SERVICE_ROLE`, `AIzaSy...`, `sk-...`, or private key literals.
- Scanned `supabase/functions/`: **0** hardcoded API keys or private keys; only the expected server-side `Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")` reference in `_shared/security.ts`.
- Verified `app/build.gradle.kts`: `GEMINI_API_KEY`, `CRICKET_API_KEY`, and `YOUTUBE_API_KEY` are forced to `""` on `release`.

## 4. Live Supabase Verification (NOT EXECUTED / PENDING)

No live Supabase CLI credentials or anonymous JWT session were available in this build container. Before public rollout, the Backend Owner must execute against `https://vdumcpaxmdgjzmfxeplu.supabase.co`:
- Confirm all 4 SQL migrations are applied (`supabase migration list`).
- Confirm RLS enabled on all application tables and no accidental `anon` write access.
- Smoke-test `POST /functions/v1/ai-proxy` (normal prompt + `task: "report"` idempotency + 429 burst check).
- Smoke-test `GET /functions/v1/cricket-proxy` (cache hit + 429 check).
- Smoke-test `GET /functions/v1/live-status` (channel status accuracy + 429 check).
- Verify HTTP reachability of external URLs (official temple portals, privacy policy, YouTube channels).
