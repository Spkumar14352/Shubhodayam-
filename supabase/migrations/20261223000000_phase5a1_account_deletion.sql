-- Phase 5A.1 backward-compatible, idempotent migration for authenticated Account & Data Deletion.
-- Status: NOT YET APPLIED REMOTELY (apply via Supabase Dashboard SQL Editor or `supabase db push`
-- after owner review). Does NOT modify or drop any existing tables or records.
-- Zero anonymous/public DELETE permissions are granted.

-- 1. Anonymized deletion audit log (no user_id, no IP, no personal identifiers).
--    Supports compliance verification of completed deletions without retaining PII.
create table if not exists public.account_deletion_audit (
  id uuid primary key default gen_random_uuid(),
  deleted_at timestamptz not null default now(),
  deleted_reports_count integer not null default 0 check (deleted_reports_count >= 0),
  deleted_rate_limit_count integer not null default 0 check (deleted_rate_limit_count >= 0),
  deleted_quota_count integer not null default 0 check (deleted_quota_count >= 0),
  outcome text not null check (outcome in ('completed', 'partial'))
);

create index if not exists idx_account_deletion_audit_deleted_at
  on public.account_deletion_audit (deleted_at desc);

alter table public.account_deletion_audit enable row level security;
revoke all on table public.account_deletion_audit from public, anon, authenticated;
grant all on table public.account_deletion_audit to service_role;

-- 2. Service-role-only RPC deleting all server-side records linked to a single verified user UUID.
--    Called exclusively by the authenticated `delete-account` Edge Function after JWT verification.
create or replace function public.delete_user_account_data(
  p_user_id uuid
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_suffix text;
  v_deleted_reports integer := 0;
  v_deleted_rate_limits integer := 0;
  v_deleted_quotas integer := 0;
begin
  if p_user_id is null then
    raise exception 'p_user_id must not be null';
  end if;

  v_suffix := '%:user:' || p_user_id::text;

  if to_regclass('public.ai_content_reports') is not null then
    delete from public.ai_content_reports
    where user_id = p_user_id;
    get diagnostics v_deleted_reports = row_count;
  end if;

  if to_regclass('public.api_rate_limits') is not null then
    delete from public.api_rate_limits
    where client_key like v_suffix;
    get diagnostics v_deleted_rate_limits = row_count;
  end if;

  if to_regclass('public.api_daily_quotas') is not null then
    delete from public.api_daily_quotas
    where quota_key like v_suffix;
    get diagnostics v_deleted_quotas = row_count;
  end if;

  insert into public.account_deletion_audit (
    deleted_reports_count,
    deleted_rate_limit_count,
    deleted_quota_count,
    outcome
  ) values (
    v_deleted_reports,
    v_deleted_rate_limits,
    v_deleted_quotas,
    'completed'
  );

  return jsonb_build_object(
    'deleted_reports', v_deleted_reports,
    'deleted_rate_limits', v_deleted_rate_limits,
    'deleted_quotas', v_deleted_quotas,
    'completed_at', now()
  );
end;
$$;

revoke all on function public.delete_user_account_data(uuid) from public, anon, authenticated;
grant execute on function public.delete_user_account_data(uuid) to service_role;
