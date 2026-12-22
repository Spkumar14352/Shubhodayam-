-- Phase 3.1 OPTIONAL idempotent migration: AI report idempotency key & maintenance notes.
-- Status: NOT YET APPLIED REMOTELY (apply explicitly via Supabase Dashboard SQL Editor or CLI
-- after owner review). Does NOT alter previously applied Phase 3 migration files.

-- 1. Add nullable client_report_id column for WorkManager retry deduplication.
do $$
begin
  if to_regclass('public.ai_content_reports') is not null then
    alter table public.ai_content_reports
      add column if not exists client_report_id text;

    if not exists (
      select 1
      from pg_constraint
      where conname = 'chk_ai_content_reports_client_report_id'
        and conrelid = 'public.ai_content_reports'::regclass
    ) then
      alter table public.ai_content_reports
        add constraint chk_ai_content_reports_client_report_id
        check (client_report_id is null or client_report_id ~ '^[A-Za-z0-9_-]{8,64}$');
    end if;

    create unique index if not exists idx_ai_content_reports_user_client_id
      on public.ai_content_reports (user_id, client_report_id)
      where client_report_id is not null;

    -- Re-assert zero-trust privileges.
    alter table public.ai_content_reports enable row level security;
    revoke all on table public.ai_content_reports from public, anon, authenticated;
    grant all on table public.ai_content_reports to service_role;
  end if;
end $$;

-- 2. OPTIONAL safe periodic maintenance scheduling using pg_cron (Free plan: enable pg_cron
--    in Supabase Dashboard -> Database -> Extensions first, then run the snippet below once):
--
--    select cron.schedule(
--      'shubhodaya_daily_backend_cleanup',
--      '15 3 * * *',
--      $$select public.cleanup_expired_backend_records(30, 24);$$
--    );
--
--    Retention safeguards:
--      - Deletes ONLY expired rows in ai_response_cache (expires_at < now()).
--      - Deletes ONLY stale rate-limit windows (> 24h old; minimum floor 1h).
--      - Deletes ONLY old quota rows (> 30 days old; minimum floor 7 days).
--      - NEVER deletes ai_content_reports or user account records.

-- 3. Read-only monitoring query for table sizes and row counts (run manually as needed):
--
--    select
--      table_name,
--      pg_size_pretty(pg_total_relation_size(format('public.%I', table_name))) as total_size,
--      (xpath('/row/cnt/text()', query_to_xml(format('select count(*) as cnt from public.%I', table_name), false, true, '')))[1]::text::int as approx_rows
--    from information_schema.tables
--    where table_schema = 'public'
--      and table_name in (
--        'live_status_cache',
--        'cricket_cache',
--        'ai_response_cache',
--        'api_rate_limits',
--        'api_daily_quotas',
--        'ai_content_reports'
--      )
--    order by table_name;
