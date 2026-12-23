import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

const rootDir = process.cwd();
const read = (rel) => fs.readFileSync(path.join(rootDir, rel), "utf8");

test("cricket-proxy enforces HTTP 429 rate limits before fresh or stale cache returns", () => {
  const src = read("supabase/functions/cricket-proxy/index.ts");
  const limitCheckIdx = src.indexOf("if (!perUserLimitCheck.allowed)");
  const cacheQueryIdx = src.indexOf('.from("cricket_cache")');
  assert.ok(limitCheckIdx > 0, "perUserLimitCheck guard must exist");
  assert.ok(cacheQueryIdx > 0, "cricket_cache lookup must exist");
  assert.ok(limitCheckIdx < cacheQueryIdx, "rate-limit check must precede cache lookup");

  const limitBlock = src.slice(limitCheckIdx, cacheQueryIdx);
  assert.match(limitBlock, /429/);
  assert.match(limitBlock, /Retry-After/);
  assert.doesNotMatch(limitBlock, /STALE/);
  assert.match(src, /checkRateLimits:\s*false,\s*checkGlobalUpstreamQuota:\s*true/);
});

test("live-status enforces HTTP 429 rate limits before fresh or stale cache returns", () => {
  const src = read("supabase/functions/live-status/index.ts");
  const limitCheckIdx = src.indexOf("if (!readLimitCheck.allowed)");
  const cacheQueryIdx = src.indexOf('.from("live_status_cache")');
  assert.ok(limitCheckIdx > 0, "readLimitCheck guard must exist");
  assert.ok(cacheQueryIdx > 0, "live_status_cache lookup must exist");
  assert.ok(limitCheckIdx < cacheQueryIdx, "rate-limit check must precede cache lookup");

  const limitBlock = src.slice(limitCheckIdx, cacheQueryIdx);
  assert.match(limitBlock, /429/);
  assert.match(limitBlock, /Retry-After/);
  assert.doesNotMatch(limitBlock, /STALE/);
  assert.match(src, /checkRateLimits:\s*false,\s*checkGlobalUpstreamQuota:\s*true/);
});

test("ai-proxy enforces rate limit before cache and supports idempotent report submission", () => {
  const src = read("supabase/functions/ai-proxy/index.ts");
  const limitCheckIdx = src.indexOf("if (!readRateCheck.allowed)");
  const cacheQueryIdx = src.indexOf('.from("ai_response_cache")');
  assert.ok(limitCheckIdx > 0 && cacheQueryIdx > 0);
  assert.ok(limitCheckIdx < cacheQueryIdx, "ai_read rate limit must precede cache lookup");
  assert.match(src, /checkRateLimits:\s*false,\s*checkGlobalUpstreamQuota:\s*true/);
  assert.match(src, /VALID_CLIENT_REPORT_ID\s*=/);
  assert.match(src, /client_report_id/);
  assert.match(src, /23505/);
  assert.match(src, /deduplicated:\s*true/);
  assert.match(src, /42703/);
  assert.match(src, /PGRST204/);
});

test("live-status CHANNEL_IDS match Channel.kt configured YouTube IDs", () => {
  const liveSrc = read("supabase/functions/live-status/index.ts");
  const channelKt = read("app/src/main/java/com/example/data/model/Channel.kt");

  const arrMatch = liveSrc.match(/const CHANNEL_IDS\s*=\s*\[([\s\S]*?)\];/);
  assert.ok(arrMatch, "CHANNEL_IDS array must exist in live-status");
  const edgeIds = [...arrMatch[1].matchAll(/"(UC[A-Za-z0-9_-]{22})"/g)].map((m) => m[1]);
  const appIds = [...channelKt.matchAll(/youtubeChannelId\s*=\s*"(UC[A-Za-z0-9_-]{22})"/g)].map((m) => m[1]);

  assert.equal(edgeIds.length, 11, "Expected 11 configured channel IDs in live-status");
  assert.deepEqual(edgeIds, appIds, "live-status CHANNEL_IDS must stay in sync with Channel.kt");
});

test("edge functions forbid static APK client tokens and verify JWTs via Supabase Auth", () => {
  const shared = read("supabase/functions/_shared/security.ts");
  assert.match(shared, /db\.auth\.getUser\(jwt\)/);
  assert.match(shared, /FIREBASE_PROJECT_NUMBER/);

  const files = [
    "supabase/functions/_shared/security.ts",
    "supabase/functions/ai-proxy/index.ts",
    "supabase/functions/cricket-proxy/index.ts",
    "supabase/functions/live-status/index.ts",
  ];
  for (const rel of files) {
    const src = read(rel);
    assert.doesNotMatch(src, /x-app-client-token/i, `${rel} must not use static APK tokens`);
    assert.doesNotMatch(src, /AIza[0-9A-Za-z_-]{35}/, `${rel} must not hardcode Google API keys`);
  }
});

test("Phase 3 and optional Phase 3.1 migrations preserve RLS and service_role-only grants", () => {
  const m3 = read("supabase/migrations/20261221000000_phase3_security_hardening_and_reports.sql");
  assert.match(m3, /enable row level security/i);
  assert.match(m3, /revoke all on table public\.ai_content_reports from public, anon, authenticated/i);
  assert.match(m3, /grant all on table public\.ai_content_reports to service_role/i);
  assert.match(m3, /revoke all on function public\.cleanup_expired_backend_records/i);

  const m31 = read("supabase/migrations/20261222000000_phase3_1_report_idempotency_and_maintenance.sql");
  assert.match(m31, /add column if not exists client_report_id text/i);
  assert.match(m31, /create unique index if not exists idx_ai_content_reports_user_client_id/i);
  assert.match(m31, /enable row level security/i);
  assert.match(m31, /revoke all on table public\.ai_content_reports from public, anon, authenticated/i);
});

test("live-status rechecks known live videos, preserves unavailable status, and emits X-Fetched-At", () => {
  const src = read("supabase/functions/live-status/index.ts");
  assert.match(src, /recheckKnownLiveVideos/);
  assert.match(src, /RECENT_UPLOADS\s*=\s*25/);
  assert.match(src, /status:\s*"unavailable"/);
  assert.match(src, /"X-Fetched-At"/);
  assert.match(src, /MAX_STALE_MS/);
});

test("delete-account derives identity from JWT, blocks cross-user deletion, and uses service_role-only migration", () => {
  const fn = read("supabase/functions/delete-account/index.ts");
  assert.match(fn, /authenticateRequest\(req\)/);
  assert.match(fn, /Forbidden: cannot delete another user account/);
  assert.match(fn, /body\.confirm !== true/);
  assert.match(fn, /enforceRateAndQuota/);
  assert.match(fn, /delete_user_account_data/);
  assert.match(fn, /isAlreadyDeletedError/);
  assert.match(fn, /auth\.admin\.deleteUser\(ctx\.userId\)/);

  const m5a1 = read("supabase/migrations/20261223000000_phase5a1_account_deletion.sql");
  assert.match(m5a1, /enable row level security/i);
  assert.match(m5a1, /revoke all on table public\.account_deletion_audit from public, anon, authenticated/i);
  assert.match(m5a1, /revoke all on function public\.delete_user_account_data\(uuid\) from public, anon, authenticated/i);
  assert.match(m5a1, /grant execute on function public\.delete_user_account_data\(uuid\) to service_role/i);
  assert.doesNotMatch(m5a1, /grant delete.*to\s+(anon|public|authenticated)/i);
});


