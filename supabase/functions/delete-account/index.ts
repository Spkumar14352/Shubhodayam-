import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";

const RATE_LIMIT_USER_PER_MIN = readPositiveIntEnv("DELETE_ACCOUNT_RATE_LIMIT_USER_PER_MIN", 5);
const RATE_LIMIT_IP_PER_MIN = readPositiveIntEnv("DELETE_ACCOUNT_RATE_LIMIT_IP_PER_MIN", 10);
const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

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

function isMissingRpcError(err: { code?: string; message?: string } | null | undefined): boolean {
  if (!err) return false;
  if (err.code === "42883" || err.code === "PGRST202") return true;
  const msg = (err.message ?? "").toLowerCase();
  return msg.includes("could not find the function") || (msg.includes("delete_user_account_data") && msg.includes("does not exist"));
}

Deno.serve(async (req) => {
  if (req.method !== "POST" && req.method !== "DELETE") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "POST, DELETE" });
  }

  // 1. Derive user identity STRICTLY from verified Supabase Auth session JWT.
  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;
  const { ctx } = auth;

  if (!UUID_REGEX.test(ctx.userId)) {
    return jsonResponse({ error: "Invalid authenticated user identifier" }, 400);
  }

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

  // 4. Delete all user-linked server-side records scoped strictly to ctx.userId BEFORE touching Auth.
  let dataDeleted = false;
  let deletedCounts: Record<string, unknown> = {};

  const rpcRes = await ctx.db.rpc("delete_user_account_data", { p_user_id: ctx.userId });
  if (!rpcRes.error) {
    dataDeleted = true;
    deletedCounts = (rpcRes.data ?? {}) as Record<string, unknown>;
  } else if (isMissingRpcError(rpcRes.error)) {
    // Backward-compatible fallback ONLY when the Phase 5A.1 SQL migration is not yet applied.
    const suffix = `%:user:${ctx.userId}`;
    const [reportsDel, rateDel, quotaDel] = await Promise.all([
      ctx.db.from("ai_content_reports").delete().eq("user_id", ctx.userId),
      ctx.db.from("api_rate_limits").delete().like("client_key", suffix),
      ctx.db.from("api_daily_quotas").delete().like("quota_key", suffix),
    ]);
    const anyErr = Boolean(reportsDel.error || rateDel.error || quotaDel.error);
    if (!anyErr) {
      dataDeleted = true;
      deletedCounts = { fallbackMode: true };
    } else {
      console.error("Server data deletion failed during fallback cleanup");
    }
  } else {
    console.error("Server data deletion RPC failed:", rpcRes.error.code ?? "rpc_error");
  }

  // CRITICAL SECURITY GATE: NEVER delete the Supabase Auth account when required server-side
  // data cleanup failed. Preserve account ownership so the authenticated user can safely retry.
  if (!dataDeleted) {
    return jsonResponse(
      {
        ok: false,
        dataDeleted: false,
        authAccountDeleted: false,
        partialFailure: true,
        retryable: true,
        stage: "data_cleanup",
        error: "Server data cleanup failed. Your account was kept active so you can safely retry.",
        deletedCounts,
        retentionNote:
          "No Auth account was deleted. Retry account deletion after a short moment or contact support.",
      },
      503,
      { "Retry-After": "30" },
    );
  }

  // 5. Only after confirmed server-side data cleanup, delete the authenticated Supabase Auth account
  //    (idempotent if already removed).
  const adminRes = await ctx.db.auth.admin.deleteUser(ctx.userId);
  const authAccountDeleted = !adminRes.error || isAlreadyDeletedError(adminRes.error);
  if (!authAccountDeleted) {
    console.error("Auth account deletion failed after data cleanup");
    return jsonResponse(
      {
        ok: false,
        dataDeleted: true,
        authAccountDeleted: false,
        partialFailure: true,
        retryable: true,
        stage: "auth_deletion",
        error: "Associated data was removed, but account removal could not finish. Please retry.",
        deletedCounts,
        retentionNote:
          "Your server-side personal data was cleared, and your Auth account remains active solely so you can retry finishing deletion.",
      },
      207,
    );
  }

  return jsonResponse(
    {
      ok: true,
      dataDeleted: true,
      authAccountDeleted: true,
      partialFailure: false,
      retryable: false,
      stage: "completed",
      deletedCounts,
      subscriptionNote:
        "If you have an active Shubhodayam Gold subscription, deleting your app account does not cancel recurring Google Play billing. Cancel anytime in Google Play Store > Payments & subscriptions > Subscriptions.",
      retentionNote:
        "Anonymized aggregate deletion audit counts, non-PII hashed subscription transaction tombstones for replay prevention/accounting, and shared non-personal caches (cricket, live-status, anonymized AI cache) are retained without user identifiers.",
    },
    200,
  );
});
