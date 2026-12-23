# Shubhodayam — Phase 5A.1 Account Deletion Report

**Endpoint:** `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/delete-account`  
**In-App Entry Point:** `More > Settings > Privacy & Data > Delete Account & Data`  
**Web Information URL:** `https://shubhodayam.prodxstore.com/data-deletion`

---

## Architecture & User Flow

1. **Discovery & Clarity (`PrivacyAndDataDialogs.kt`):**
   - Users open `More > Settings > Privacy & Data`, which displays links to Privacy Policy, Terms of Use, Support & Help, Email Support (`prodxstoresupport@gmail.com`), Data Deletion Info, and the destructive **Delete Account & Data** action.
   - `DeleteAccountAndDataDialog` explains in Telugu and English what is deleted, requires an explicit confirmation checkbox before enabling submission, and includes an optional checkbox to also clear on-device local data.
   - Users without a cloud account (or who want to keep their account) have a separate **Clear Local Data Only** button that calls `AccountDeletionRepository.clearAllLocalData(context)`.
2. **Client Request (`AccountDeletionRepository.kt`):**
   - Sends only `{ "confirm": true }` over HTTPS to the strictly validated `DELETE_ACCOUNT_URL` with redirect disabled.
   - Uses the caller's Supabase JWT session via `SupabaseSessionProvider`, retrying once on HTTP `401` after refreshing the session.
   - Maps HTTP `207` to `PartialFailure`, `IOException` to `NETWORK_ERROR`, and handles unconfigured/offline states safely without crashing or faking success.
   - On confirmed success, revokes and clears the stored session (`revokeAndClearSession()`) and clears local data if requested.
3. **Server Deletion (`supabase/functions/delete-account/index.ts`):**
   - Derives `userId` strictly from the verified JWT (never trusting client-supplied IDs; rejects mismatched target IDs with `403`).
   - Requires `confirm === true` and applies `delete_account` rate limiting.
   - Calls `public.delete_user_account_data(p_user_id)` RPC (`service_role` only, with backward-compatible scoped fallback).
   - Deletes the Auth user via `ctx.db.auth.admin.deleteUser(ctx.userId)`, treating `404` / not-found as idempotent success.
   - Writes an anonymized audit entry to `public.account_deletion_audit` (zero PII) and returns `200` (complete) or `207` (partial) with a clear `retentionNote`.

---

## Verification Status

| Test Area | Result |
|---|---|
| Android repository & payload validation (`Phase5A1SecurityAndDeletionTest`) | **PASS** |
| Edge Function & SQL migration contract checks (`backend_contracts.test.mjs`) | **PASS (8/8 suite)** |
| End-to-end live deletion on disposable test account (`vdumcpaxmdgjzmfxeplu`) | **PENDING** (awaiting deployment) |
| Web `data-deletion` page verification (mirrors in-app flow & email option) | **PENDING OWNER UPDATE** |
