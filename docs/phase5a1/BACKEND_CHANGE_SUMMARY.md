# Shubhodayam — Phase 5A.1 Backend Change Summary

**Supabase Project:** `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region)  
**Project URL:** `https://vdumcpaxmdgjzmfxeplu.supabase.co`  
**New Project / DB Reset:** **None** (existing project reused exclusively).  
**Live Deployment Status:** **PENDING OWNER DEPLOYMENT** (`supabase` CLI and `SUPABASE_*` credentials are not available in this build container).

---

## Edge Functions Inventory

| Function | Endpoint | Phase 5A.1 Change |
|---|---|---|
| `ai-proxy` | `/functions/v1/ai-proxy` | Unchanged on server; Android client hardened with strict host/path validation and redirect-disabled HTTP client |
| `cricket-proxy` | `/functions/v1/cricket-proxy` | Unchanged on server; Android client hardened with strict host/path validation and redirect-disabled HTTP client |
| `live-status` | `/functions/v1/live-status` | Phase 5A Addendum server-side updates remain pending live deploy alongside `delete-account` |
| `delete-account` | `/functions/v1/delete-account` | **NEW** — authenticated self-service account & user-data deletion (`POST`/`DELETE`) |

---

## New Edge Function: `supabase/functions/delete-account/index.ts`

- Accepts `POST` and `DELETE` only.
- Authenticates caller via existing `authenticateRequest(...)` and derives `userId` strictly from the verified JWT.
- Rejects any request payload attempting to specify a different user ID with HTTP `403`.
- Requires explicit `{ "confirm": true }` confirmation payload.
- Enforces server-side rate limiting under the `delete_account` scope.
- Invokes `public.delete_user_account_data(p_user_id)` RPC using `service_role` on the server (with backward-compatible scoped fallback if the RPC is not yet present).
- Deletes the Supabase Auth user via `ctx.db.auth.admin.deleteUser(ctx.userId)`, treating `404` / not-found as idempotent success.
- Returns `200` on full completion or `207` on partial failure, including a plain-language `retentionNote` explaining anonymized audit retention.
- Never exposes `service_role`, database credentials, or third-party provider API keys to the Android client.

---

## Secrets Handling

- All provider keys (`GEMINI_API_KEY`, Cricket, YouTube) and `SUPABASE_SERVICE_ROLE_KEY` remain exclusively in Supabase Edge Function secrets.
- Android builds accept only `sb_publishable_*` or legacy `anon` JWT public keys and reject secret/service keys at both Gradle build time and runtime.
- No secrets were modified, logged, or committed in Phase 5A.1.

---

## Required Deployment Commands (Owner Environment)

```bash
supabase link --project-ref vdumcpaxmdgjzmfxeplu
supabase db push
supabase functions deploy live-status delete-account
```

If deploying without CLI push, apply `supabase/migrations/20261223000000_phase5a1_account_deletion.sql` via the Supabase Dashboard SQL Editor for project `vdumcpaxmdgjzmfxeplu`.
