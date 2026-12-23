import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";

const RATE_LIMIT_USER_PER_MIN = readPositiveIntEnv("DELETE_ACCOUNT_RATE_LIMIT_USER_PER_MIN", 5);
const RATE_LIMIT_IP_PER_MIN = readPositiveIntEnv("DELETE_ACCOUNT_RATE_LIMIT_IP_PER_MIN", 10);

interface DeletePayload {
  confirm?: unknown;
  userId?: unknown;
  user_id?: unknown;
  targetUserId?: unknown;
  target_user_id?: unknown;
}

function isAlreadyDeletedError(err: { status?: number; message?: string } | null | undefined): boolean {
  if (!err) return false;
  if (err.status === 404) return true;
  const msg = (err.message ?? "").toLowerCase();
  return msg.includes("not found") || msg.includes("no rows");
}

Deno.serve(async (req) => {
  if (req.method !== "POST" && req.method !== "DELETE") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "POST, DELETE" });
  }

  // 1. Derive user identity STRICTLY from verified Supabase Auth session JWT.
  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;
  const { ctx } = auth;

  // 2. Parse optional body; strictly block any cross-user deletion attempt and require explicit confirmation.
  let body: DeletePayload = {};
  const rawBody = await req.text();
  if (rawBody.trim().length > 0) {
    try {
      const parsed = JSON.parse(rawBody);
      if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
        return jsonResponse({ error: "Invalid request payload" }, 400);
      }
      body = parsed as DeletePayload;
    } catch {
      return jsonResponse({ error: "Malformed JSON body" }, 400);
    }
  }

  const suppliedTarget = [body.userId, body.user_id, body.targetUserId, body.target_user_id]
    .find((v) => v !== undefined && v !== null && String(v).trim().length > 0);
  if (suppliedTarget !== undefined && String(suppliedTarget).trim() !== ctx.userId) {
    return jsonResponse({ error: "Forbidden: cannot delete another user account" }, 403);
  }

  if (body.confirm !== true) {
    return jsonResponse({ error: "Explicit confirmation required (confirm: true)" }, 400);
  }

  // 3. Rate-limit deletion calls to prevent abuse while allowing idempotent retries.
  const rateCheck = await enforceRateAndQuota(
    ctx,
    {
      scope: "delete_account",
      perUserPerMinute: RATE_LIMIT_USER_PER_MIN,
      perIpPerMinute: RATE_LIMIT_IP_PER_MIN,
    },
    { checkRateLimits: true, checkGlobalUpstreamQuota: false },
  );
  if (!rateCheck.allowed) {
    return jsonResponse({ error: "Too many deletion requests. Please retry shortly." }, 429, {
      "Retry-After": "60",
    });
  }

  // 4. Delete all user-linked server-side records scoped strictly to ctx.userId.
  let dataDeleted = false;
  let partialFailure = false;
  let deletedCounts: Record<string, unknown> = {};

  const rpcRes = await ctx.db.rpc("delete_user_account_data", { p_user_id: ctx.userId });
  if (!rpcRes.error) {
    dataDeleted = true;
    deletedCounts = (rpcRes.data ?? {}) as Record<string, unknown>;
  } else {
    // Backward-compatible fallback if Phase 5A.1 SQL migration is not yet applied.
    const suffix = `%:user:${ctx.userId}`;
    const [reportsDel, rateDel, quotaDel] = await Promise.all([
      ctx.db.from("ai_content_reports").delete().eq("user_id", ctx.userId),
      ctx.db.from("api_rate_limits").delete().like("client_key", suffix),
      ctx.db.from("api_daily_quotas").delete().like("quota_key", suffix),
    ]);
    const anyErr = Boolean(reportsDel.error || rateDel.error || quotaDel.error);
    dataDeleted = !anyErr;
    partialFailure = anyErr;
    deletedCounts = { fallbackMode: true };
    if (anyErr) {
      console.error("Partial data deletion error during fallback cleanup");
    }
  }

  // 5. Delete the authenticated Supabase Auth account (idempotent if already removed).
  const adminRes = await ctx.db.auth.admin.deleteUser(ctx.userId);
  const authAccountDeleted = !adminRes.error || isAlreadyDeletedError(adminRes.error);
  if (!authAccountDeleted) {
    partialFailure = true;
    console.error("Auth account deletion failed");
  }

  const ok = dataDeleted && authAccountDeleted;
  return jsonResponse(
    {
      ok,
      dataDeleted,
      authAccountDeleted,
      partialFailure,
      deletedCounts,
      retentionNote:
        "Anonymized aggregate deletion audit counts and shared non-personal caches (cricket, live-status, anonymized AI cache) are retained without user identifiers.",
    },
    ok ? 200 : 207,
  );
});
