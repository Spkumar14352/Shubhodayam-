import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";
import { buildNextUtcMidnightIso, resolvePanditDailyLimit } from "../_shared/billing.ts";

Deno.serve(async (req) => {
  if (req.method !== "GET" && req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "GET, POST" });
  }

  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;
  const { ctx } = auth;

  const rate = await enforceRateAndQuota(
    ctx,
    {
      scope: "billing_status",
      perUserPerMinute: readPositiveIntEnv("BILLING_STATUS_RATE_USER_PER_MIN", 20),
      perIpPerMinute: readPositiveIntEnv("BILLING_STATUS_RATE_IP_PER_MIN", 40),
    },
    { checkRateLimits: true, checkGlobalUpstreamQuota: false },
  );
  if (!rate.allowed) {
    return jsonResponse({ error: "rate_limited", message: "Too many status requests." }, 429, {
      "Retry-After": "60",
    });
  }

  const entRes = await ctx.db.rpc("get_user_active_entitlement", { p_user_id: ctx.userId });
  if (entRes.error) {
    console.warn(JSON.stringify({ event: "billing_status_rpc_failed", code: entRes.error.code ?? "unknown" }));
    return jsonResponse(
      { error: "status_unavailable", message: "Unable to check subscription status right now." },
      503,
    );
  }

  const rawEnt = (entRes.data ?? {}) as Record<string, unknown>;
  const tier: "FREE" | "GOLD" = rawEnt.tier === "GOLD" && rawEnt.status === "GOLD" ? "GOLD" : "FREE";
  const status = typeof rawEnt.status === "string" ? rawEnt.status : "FREE";
  const expiryIso = typeof rawEnt.expiryTime === "string" ? rawEnt.expiryTime : null;
  const expiryMs = expiryIso ? Date.parse(expiryIso) : NaN;

  const dailyLimit = resolvePanditDailyLimit(
    tier,
    Deno.env.get("AI_PANDIT_FREE_DAILY_LIMIT"),
    Deno.env.get("AI_PANDIT_GOLD_DAILY_LIMIT"),
  );
  const quotaRes = await ctx.db.rpc("get_ai_pandit_quota_status", {
    p_quota_key: `ai_pandit:user:${ctx.userId}`,
    p_max_requests: dailyLimit,
  });
  const quotaData = (quotaRes.data ?? {}) as Record<string, unknown>;

  return jsonResponse({
    entitlement: {
      tier,
      status,
      productId: typeof rawEnt.productId === "string" ? rawEnt.productId : null,
      basePlanId: typeof rawEnt.basePlanId === "string" ? rawEnt.basePlanId : null,
      expiryTime: expiryIso,
      expiryTimeEpochMs: Number.isFinite(expiryMs) ? expiryMs : null,
      autoRenewing: rawEnt.autoRenewing === true,
      verified: true,
      lastVerifiedAt: typeof rawEnt.lastVerifiedAt === "string" ? rawEnt.lastVerifiedAt : new Date().toISOString(),
    },
    quota: {
      tier,
      used: Number(quotaData.used ?? 0),
      limit: Number(quotaData.limit ?? dailyLimit),
      remaining: Number(quotaData.remaining ?? dailyLimit),
      resetAt: String(quotaData.resetAt ?? buildNextUtcMidnightIso()),
    },
  });
});
