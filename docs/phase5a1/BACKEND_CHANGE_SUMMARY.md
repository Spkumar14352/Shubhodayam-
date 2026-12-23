# Shubhodayam — Phase 5A.1 Backend Change Summary

**Supabase Project:** `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region)  
**Project URL:** `https://vdumcpaxmdgjzmfxeplu.supabase.co`  
**Deployment Access:** **UNAVAILABLE IN CONTAINER** (`supabase` CLI missing; zero `SUPABASE_*` / `DENO_*` / `GITHUB_*` deployment env vars).  
**Current Live `delete-account` Status:** Reported `NOT_FOUND — Requested function was not found` until owner deploys from CLI/Dashboard.

---

## Required Deployment Bundle (Existing Project Only — No DB Reset)

| File | Purpose |
|---|---|
| `supabase/config.toml` | Gateway JWT verification (`verify_jwt = true`) for `live-status`, `ai-proxy`, `cricket-proxy`, and **`delete-account`** |
| `supabase/migrations/20261223000000_phase5a1_account_deletion.sql` | Additive, idempotent migration creating anonymized `public.account_deletion_audit` (RLS enabled, `service_role` only) and `public.delete_user_account_data(uuid)` (`SECURITY DEFINER`, `service_role` only) |
| `supabase/functions/_shared/security.ts` | Shared JWT verification (`db.auth.getUser(jwt)`), optional App Check verification, rate limiting, and safe JSON response helpers |
| `supabase/functions/delete-account/index.ts` | **UPDATED** — strict cleanup-before-Auth gate (`503` on data cleanup failure, `207` on Auth deletion failure), UUID validation, missing-RPC-only fallback, `confirm === true`, cross-user `403`, rate limit `delete_account` |
| `supabase/functions/live-status/index.ts` | Updated YouTube live-status checker with `recheckKnownLiveVideos`, `RECENT_UPLOADS = 25`, `unavailable` preservation, and `X-Fetched-At` |

### Owner Deployment Commands

```bash
supabase link --project-ref vdumcpaxmdgjzmfxeplu
supabase db push
supabase functions deploy live-status delete-account
```

If applying SQL manually without `supabase db push`, run `supabase/migrations/20261223000000_phase5a1_account_deletion.sql` in the **Supabase Dashboard → SQL Editor** for project `vdumcpaxmdgjzmfxeplu`. Keep `SUPABASE_SERVICE_ROLE_KEY`, `GEMINI_API_KEY`, Cricket, and YouTube secrets exclusively in Supabase Edge Function secrets.

### Required Client Configuration

- `DELETE_ACCOUNT_URL=https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account`
- `REQUIRE_CONNECTED_BACKEND=true` (for connected QA / RC builds in CI)
- `SUPABASE_ANON_KEY` must be the public `anon` JWT or `sb_publishable_*` key (never a `service_role` key).
