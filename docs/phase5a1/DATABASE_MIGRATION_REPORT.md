# Shubhodayam — Phase 5A.1 Database Migration Report

**Target Project:** `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region)  
**Migration File:** `supabase/migrations/20261223000000_phase5a1_account_deletion.sql`  
**Execution Status:** **PENDING LIVE APPLICATION** (not yet applied to live Supabase; no CLI or credentials in build container).

---

## Change Overview

This migration is **additive, idempotent, and backward-compatible**. It performs zero table drops, zero column removals, and zero database resets.

### 1. Anonymized Audit Table: `public.account_deletion_audit`
- Stores minimal operational deletion metadata only (zero PII, zero `user_id`, zero email, zero IP address).
- **Row Level Security (RLS):** Enabled.
- **Access Control:** Restricted to `service_role` only; `public`, `anon`, and `authenticated` have no read or write privileges.

### 2. Server-Only RPC: `public.delete_user_account_data(p_user_id uuid)`
- Defined with `SECURITY DEFINER` to remove user-scoped rows consistently inside a single database call.
- Explicitly revokes `EXECUTE` from `public`, `anon`, and `authenticated`.
- Grants `EXECUTE` exclusively to `service_role`.
- Safe to call repeatedly (idempotent deletion semantics).

---

## Verification Status

| Check | Status |
|---|---|
| Static SQL & contract assertions (`supabase/tests/backend_contracts.test.mjs`) | **PASS (8/8 suite)** |
| Live schema inspection on `vdumcpaxmdgjzmfxeplu` | **PENDING** |
| Migration dry-run / `supabase db push` | **PENDING** |
| Post-migration RLS & privilege verification query | **PENDING** |

---

## Owner Application Instructions

### Option A — Supabase CLI
```bash
supabase link --project-ref vdumcpaxmdgjzmfxeplu
supabase db push
```

### Option B — Supabase Dashboard SQL Editor
1. Open project **Shubhodayam** (`vdumcpaxmdgjzmfxeplu`) in the Supabase Dashboard.
2. Paste and run the full contents of `supabase/migrations/20261223000000_phase5a1_account_deletion.sql`.
3. Verify `public.account_deletion_audit` exists with RLS enabled and `public.delete_user_account_data(uuid)` is executable only by `service_role`.
