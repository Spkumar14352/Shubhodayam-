# Shubhodayam — Phase 5A.1 Account Deletion Report

**Endpoint:** `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account`  
**Live Deployment Status:** **NOT YET DEPLOYED** (currently returns `NOT_FOUND` until owner deploys `20261223000000_phase5a1_account_deletion.sql` + `delete-account`).  
**In-App Entry Point:** `More > Settings > Privacy & Data > Delete Account & Data`  
**Web Information URL:** `https://shubhodayam.prodxstore.com/data-deletion`

---

## Corrected Atomic Deletion Sequence

1. **Identity & Confirmation:** Derives `userId` strictly from verified Supabase Auth session JWT (gateway `verify_jwt = true` in `supabase/config.toml` + `authenticateRequest(req)`), validates canonical UUID format, blocks cross-user targets (`403`), requires `confirm === true` (`400`), and rate-limits under `delete_account` (`429`).
2. **Server-Side Data Cleanup First:** Invokes `public.delete_user_account_data(p_user_id)` RPC (`service_role` only, atomic PL/pgSQL transaction cleaning `ai_content_reports`, `api_rate_limits`, and `api_daily_quotas`, plus anonymized audit row). Falls back to scoped table deletes **only** when the RPC itself is not yet installed (`42883` / `PGRST202`).
3. **Hard Security Gate:** If data cleanup fails (`dataDeleted === false`), returns HTTP **`503`** (`retryable: true`, `stage: "data_cleanup"`, `authAccountDeleted: false`) and **never calls `auth.admin.deleteUser()`**. Account ownership and session JWT remain intact for safe retry.
4. **Auth Account Deletion:** Only after confirmed `dataDeleted === true`, calls `ctx.db.auth.admin.deleteUser(ctx.userId)`. Treats `404` / not-found as idempotent success (`200`). If `deleteUser` fails, returns HTTP **`207`** (`dataDeleted: true`, `authAccountDeleted: false`, `retryable: true`, `stage: "auth_deletion"`).
5. **Android Client Session Preservation:** `AccountDeletionRepository` revokes and clears local session tokens **only** on confirmed `Success` (`200`/`204` with both flags true). On `503`, `207`, `404` (`FUNCTION_NOT_DEPLOYED`), `429`, `403`, `401`, network errors, or active-session `NOT_CONFIGURED`, tokens are preserved and clear bilingual retry messages are shown.

---

## Verification Matrix

| Test | Status |
|---|---|
| Backend contracts & behavioral ordering simulation (`backend_contracts.test.mjs`) | **9 / 9 PASS** |
| Android regression tests (`503`, `207`, `404`, active `NOT_CONFIGURED`, `401` retry, confirm gate) | **PASS** (`Phase5A1SecurityAndDeletionTest`) |
| Live deployment & disposable account HTTP test on `vdumcpaxmdgjzmfxeplu` | **PENDING** (awaiting owner deploy) |
