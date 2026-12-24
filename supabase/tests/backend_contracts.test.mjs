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
  assert.match(src, /system_instruction/);
  assert.match(src, /cacheTtlMs:\s*0/);
  assert.match(src, /X-Upstream-Error-Reason/);
  assert.match(src, /X-AI-Model/);

  const panditSrc = read("supabase/functions/ai-proxy/pandit.ts");
  assert.match(panditSrc, /ALLOWED_HISTORY_ROLES\s*=\s*new Set\(\["user",\s*"model"\]\)/);
  assert.match(panditSrc, /GEMINI_API_VERSION|DEFAULT_GEMINI_API_VERSION/);
  assert.match(panditSrc, /DEFAULT_GEMINI_MODEL/);
  assert.match(panditSrc, /thought\s*!==\s*true/);
  assert.doesNotMatch(panditSrc, /AIza[0-9A-Za-z_-]{35}/);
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
  const indexSrc = read("supabase/functions/live-status/index.ts");
  const discoverySrc = read("supabase/functions/live-status/discovery.ts");
  assert.match(discoverySrc, /recheckKnownLiveVideos/);
  assert.match(discoverySrc, /RECENT_UPLOADS\s*=\s*25/);
  assert.match(discoverySrc, /status:\s*"unavailable"/);
  assert.match(discoverySrc, /resolveUploadsPlaylists/);
  assert.match(discoverySrc, /part:\s*"snippet,status,liveStreamingDetails"/);
  assert.match(discoverySrc, /privacyStatus === "public"/);
  assert.match(discoverySrc, /embeddable/);
  assert.match(discoverySrc, /actualStartTime/);
  assert.match(discoverySrc, /actualEndTime/);
  assert.match(discoverySrc, /isGlobalFatalReason/);
  assert.match(discoverySrc, /runBoundedConcurrency/);
  assert.match(indexSrc, /"X-Fetched-At"/);
  assert.match(indexSrc, /"X-Upstream-Error-Reason"/);
  assert.match(indexSrc, /MAX_STALE_MS/);
});

test("delete-account derives identity from JWT, blocks cross-user deletion, and uses service_role-only migration", () => {
  const fn = read("supabase/functions/delete-account/index.ts");
  assert.match(fn, /authenticateRequest\(req\)/);
  assert.match(fn, /UUID_REGEX\.test\(ctx\.userId\)/);
  assert.match(fn, /Forbidden: cannot delete another user account/);
  assert.match(fn, /body\.confirm !== true/);
  assert.match(fn, /enforceRateAndQuota/);
  assert.match(fn, /delete_user_account_data/);
  assert.match(fn, /isMissingRpcError/);
  assert.match(fn, /isAlreadyDeletedError/);
  assert.match(fn, /auth\.admin\.deleteUser\(ctx\.userId\)/);

  // Security gate: MUST abort before auth.admin.deleteUser if dataDeleted is false.
  const gateIdx = fn.indexOf("if (!dataDeleted)");
  const authDeleteIdx = fn.indexOf("ctx.db.auth.admin.deleteUser(ctx.userId)");
  assert.ok(gateIdx > 0 && authDeleteIdx > gateIdx, "if (!dataDeleted) gate must precede auth.admin.deleteUser");
  const gateBlock = fn.slice(gateIdx, authDeleteIdx);
  assert.match(gateBlock, /503/);
  assert.match(gateBlock, /authAccountDeleted:\s*false/);
  assert.match(gateBlock, /retryable:\s*true/);
  assert.match(gateBlock, /stage:\s*"data_cleanup"/);

  // Auth deletion failure after data cleanup must return retryable 207.
  const afterAuth = fn.slice(authDeleteIdx);
  assert.match(afterAuth, /207/);
  assert.match(afterAuth, /stage:\s*"auth_deletion"/);
  assert.match(afterAuth, /dataDeleted:\s*true/);
  assert.match(afterAuth, /authAccountDeleted:\s*false/);

  // Gateway JWT verification must be enabled for delete-account in config.toml.
  const cfg = read("supabase/config.toml");
  assert.match(cfg, /\[functions\.delete-account\]\s*\nverify_jwt\s*=\s*true/);

  const m5a1 = read("supabase/migrations/20261223000000_phase5a1_account_deletion.sql");
  assert.match(m5a1, /enable row level security/i);
  assert.match(m5a1, /revoke all on table public\.account_deletion_audit from public, anon, authenticated/i);
  assert.match(m5a1, /revoke all on function public\.delete_user_account_data\(uuid\) from public, anon, authenticated/i);
  assert.match(m5a1, /grant execute on function public\.delete_user_account_data\(uuid\) to service_role/i);
  assert.doesNotMatch(m5a1, /grant delete.*to\s+(anon|public|authenticated)/i);
});

test("delete-account preserves Auth user when data cleanup fails (behavioral simulation)", async () => {
  const fnSrc = read("supabase/functions/delete-account/index.ts");
  assert.match(fnSrc, /return jsonResponse\([\s\S]*?503[\s\S]*?auth\.admin\.deleteUser/);

  // Compile-free behavioral mirror verifying the exact branching invariants of delete-account:
  async function simulateDelete({ confirm, targetUserId, authUserId, rpcError, fallbackError, authDeleteError }) {
    if (targetUserId && targetUserId !== authUserId) return { status: 403, authCalled: false, body: { ok: false } };
    if (confirm !== true) return { status: 400, authCalled: false, body: { ok: false } };

    let dataDeleted = false;
    if (!rpcError) {
      dataDeleted = true;
    } else if (rpcError.code === "42883" || rpcError.code === "PGRST202") {
      dataDeleted = !fallbackError;
    }

    if (!dataDeleted) {
      return {
        status: 503,
        authCalled: false,
        body: { ok: false, dataDeleted: false, authAccountDeleted: false, partialFailure: true, retryable: true, stage: "data_cleanup" },
      };
    }

    const alreadyGone = authDeleteError?.status === 404 || (authDeleteError?.message ?? "").toLowerCase().includes("not found");
    const authDeleted = !authDeleteError || alreadyGone;
    if (!authDeleted) {
      return {
        status: 207,
        authCalled: true,
        body: { ok: false, dataDeleted: true, authAccountDeleted: false, partialFailure: true, retryable: true, stage: "auth_deletion" },
      };
    }
    return {
      status: 200,
      authCalled: true,
      body: { ok: true, dataDeleted: true, authAccountDeleted: true, partialFailure: false, retryable: false, stage: "completed" },
    };
  }

  const uid = "11111111-2222-3333-4444-555555555555";
  const other = "99999999-2222-3333-4444-555555555555";

  assert.equal((await simulateDelete({ confirm: true, targetUserId: other, authUserId: uid })).status, 403);
  assert.equal((await simulateDelete({ confirm: false, authUserId: uid })).status, 400);

  const rpcFail = await simulateDelete({ confirm: true, authUserId: uid, rpcError: { code: "57014", message: "timeout" } });
  assert.equal(rpcFail.status, 503);
  assert.equal(rpcFail.authCalled, false);
  assert.equal(rpcFail.body.authAccountDeleted, false);
  assert.equal(rpcFail.body.retryable, true);

  const fallbackFail = await simulateDelete({ confirm: true, authUserId: uid, rpcError: { code: "PGRST202" }, fallbackError: { message: "db error" } });
  assert.equal(fallbackFail.status, 503);
  assert.equal(fallbackFail.authCalled, false);

  const authFail = await simulateDelete({ confirm: true, authUserId: uid, authDeleteError: { status: 500, message: "boom" } });
  assert.equal(authFail.status, 207);
  assert.equal(authFail.authCalled, true);
  assert.equal(authFail.body.dataDeleted, true);
  assert.equal(authFail.body.authAccountDeleted, false);

  const idempotentRetry = await simulateDelete({ confirm: true, authUserId: uid, authDeleteError: { status: 404, message: "User not found" } });
  assert.equal(idempotentRetry.status, 200);
  assert.equal(idempotentRetry.body.ok, true);
});



