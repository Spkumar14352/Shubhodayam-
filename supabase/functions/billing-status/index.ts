import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
  sha256Hex,
} from "../_shared/security.ts";
import {
  ALLOWED_BASE_PLANS_LIST,
  buildNextUtcMidnightIso,
  computeObfuscatedAccountId,
  EXPECTED_PACKAGE_NAME,
  EXPECTED_PRODUCT_ID,
  generateRecoveryCode,
  isGoldEntitlementValid,
  normalizeRecoveryCode,
  type PlayApiAuthCheckResult,
  resolveBillingReadiness,
  resolvePanditDailyLimit,
  verifyPlayApiAuthorization,
} from "../_shared/billing.ts";

interface StatusActionBody {
  action?: unknown;
}

// Short isolate-scoped cache for live Play Developer API authorization probes.
// Failure TTL is kept brief so newly fixed credentials recover rapidly; success TTL
// stays short enough to detect revoked keys quickly without spamming Play API.
const AUTH_CACHE_SUCCESS_TTL_MS = 5 * 60 * 1000;
const AUTH_CACHE_FAILURE_TTL_MS = 60 * 1000;
let cachedAuthCheck: PlayApiAuthCheckResult | null = null;
let cachedCredentialsFingerprint: string | null = null;

async function getCachedPlayApiAuthCheck(serviceAccountJsonRaw: string | undefined): Promise<PlayApiAuthCheckResult> {
  const nowMs = Date.now();
  const fingerprint = serviceAccountJsonRaw?.trim()
    ? await sha256Hex(`play_sa_fp:${serviceAccountJsonRaw.trim()}`)
    : "missing";

  if (cachedAuthCheck && cachedCredentialsFingerprint === fingerprint) {
    const ttl = cachedAuthCheck.authorized ? AUTH_CACHE_SUCCESS_TTL_MS : AUTH_CACHE_FAILURE_TTL_MS;
    if (nowMs - cachedAuthCheck.checkedAtMs < ttl) {
      return cachedAuthCheck;
    }
  }

  const check = await verifyPlayApiAuthorization(
    EXPECTED_PACKAGE_NAME,
    EXPECTED_PRODUCT_ID,
    serviceAccountJsonRaw,
    { nowMs },
  );
  cachedAuthCheck = check;
  cachedCredentialsFingerprint = fingerprint;
  return check;
}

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

  const serviceAccountJson = Deno.env.get("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON");
  const playApiCheck = await getCachedPlayApiAuthCheck(serviceAccountJson);
  const readiness = resolveBillingReadiness({
    playApiCheck,
    checkoutEnabledEnv: Deno.env.get("BILLING_CHECKOUT_ENABLED"),
  });

  const accountPepper = Deno.env.get("BILLING_ACCOUNT_BINDING_PEPPER")?.trim() || "shubhodayam_play_v1";
  const obfuscatedAccountId = await computeObfuscatedAccountId(ctx.userId, accountPepper);

  let requestedAction = "";
  if (req.method === "POST") {
    const rawText = await req.text();
    if (rawText.trim().length > 0) {
      try {
        const parsedBody = JSON.parse(rawText) as StatusActionBody;
        requestedAction = typeof parsedBody.action === "string" ? parsedBody.action.trim() : "";
      } catch {
        return jsonResponse({ error: "invalid_json", message: "Malformed JSON request." }, 400);
      }
    }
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
  const expiryIso = typeof rawEnt.expiryTime === "string" ? rawEnt.expiryTime : null;
  const expiryMs = expiryIso ? Date.parse(expiryIso) : NaN;
  const expiryEpochMs = Number.isFinite(expiryMs) ? expiryMs : null;

  const goldValid = isGoldEntitlementValid({
    tier: rawEnt.tier,
    status: rawEnt.status,
    productId: rawEnt.productId,
    basePlanId: rawEnt.basePlanId,
    expiryTimeEpochMs: expiryEpochMs,
    verified: rawEnt.verified !== false,
  });

  const tier: "FREE" | "GOLD" = goldValid ? "GOLD" : "FREE";
  const status = goldValid
    ? "GOLD"
    : (typeof rawEnt.status === "string" && rawEnt.status !== "GOLD" ? rawEnt.status : "FREE");

  // One-time recovery code generation strictly for authenticated active Gold subscribers.
  if (requestedAction === "issue_recovery_code") {
    if (!goldValid) {
      return jsonResponse(
        { error: "gold_required", message: "An active Shubhodayam Gold subscription is required to generate a recovery code." },
        403,
      );
    }
    const recoveryCode = generateRecoveryCode();
    const normalized = normalizeRecoveryCode(recoveryCode)!;
    const recoveryCodeHash = await sha256Hex(`recovery:${normalized}`);
    const { data: updatedCount, error: setErr } = await ctx.db.rpc("set_subscription_recovery_code", {
      p_user_id: ctx.userId,
      p_recovery_code_hash: recoveryCodeHash,
    });
    if (setErr || Number(updatedCount ?? 0) < 1) {
      console.warn(JSON.stringify({ event: "billing_recovery_code_set_failed", code: setErr?.code ?? "none" }));
      return jsonResponse(
        { error: "recovery_code_unavailable", message: "Unable to create recovery code right now." },
        503,
      );
    }
    return jsonResponse({
      userId: ctx.userId,
      recoveryCode,
      hasRecoveryCode: true,
    });
  }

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
    userId: ctx.userId,
    billingReady: readiness.billingReady,
    playApiAuthorized: readiness.playApiAuthorized,
    checkoutEnabled: readiness.checkoutEnabled,
    billingReadinessReason: readiness.reason,
    packageName: EXPECTED_PACKAGE_NAME,
    productId: EXPECTED_PRODUCT_ID,
    allowedBasePlans: ALLOWED_BASE_PLANS_LIST,
    obfuscatedAccountId,
    entitlement: {
      tier,
      status,
      productId: typeof rawEnt.productId === "string" ? rawEnt.productId : null,
      basePlanId: typeof rawEnt.basePlanId === "string" ? rawEnt.basePlanId : null,
      expiryTime: expiryIso,
      expiryTimeEpochMs: expiryEpochMs,
      autoRenewing: goldValid && rawEnt.autoRenewing === true,
      verified: true,
      lastVerifiedAt: typeof rawEnt.lastVerifiedAt === "string" ? rawEnt.lastVerifiedAt : new Date().toISOString(),
      hasRecoveryCode: goldValid && rawEnt.hasRecoveryCode === true,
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
