import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify } from "npm:jose@5";

const APP_CHECK_JWKS = createRemoteJWKSet(
  new URL("https://firebaseappcheck.googleapis.com/v1/jwks"),
);

export interface AuthenticatedContext {
  userId: string;
  clientIp: string;
  db: SupabaseClient;
}

export function jsonResponse(
  body: unknown,
  status = 200,
  extraHeaders: Record<string, string> = {},
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...extraHeaders,
    },
  });
}

export function readPositiveIntEnv(name: string, fallback: number): number {
  const raw = Deno.env.get(name);
  if (!raw) return fallback;
  const parsed = Number.parseInt(raw.trim(), 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

export function sanitizeText(value: unknown, maxLen: number): string {
  if (typeof value !== "string") return "";
  return value.replace(/[\u0000-\u001F\u007F]/g, " ").replace(/\s+/g, " ").trim().slice(0, maxLen);
}

export async function sha256Hex(input: string): Promise<string> {
  const bytes = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export function extractClientIp(req: Request): string {
  const fwd = req.headers.get("x-forwarded-for");
  if (fwd) return fwd.split(",")[0].trim().slice(0, 64) || "unknown";
  return req.headers.get("cf-connecting-ip")?.trim().slice(0, 64) || "unknown";
}

function extractBearerJwt(req: Request): string | null {
  const authHeader = req.headers.get("authorization") ?? req.headers.get("Authorization") ?? "";
  const match = /^Bearer\s+([A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+\.[A-Za-z0-9\-_]+)$/i.exec(
    authHeader.trim(),
  );
  return match ? match[1] : null;
}

async function verifyOptionalAppCheck(req: Request): Promise<boolean> {
  const projectNumber = Deno.env.get("FIREBASE_PROJECT_NUMBER")?.trim();
  if (!projectNumber) {
    // App Check enforcement activates automatically once FIREBASE_PROJECT_NUMBER is configured.
    return true;
  }

  const appCheckToken = req.headers.get("x-firebase-appcheck")?.trim();
  if (!appCheckToken) return false;

  try {
    await jwtVerify(appCheckToken, APP_CHECK_JWKS, {
      algorithms: ["RS256"],
      issuer: `https://firebaseappcheck.googleapis.com/${projectNumber}`,
      audience: `projects/${projectNumber}`,
    });
    return true;
  } catch {
    return false;
  }
}

/**
 * Verifies a real per-user Supabase Auth session JWT (rejecting missing tokens, forged JWTs,
 * and static anon keys) plus optional cryptographic Firebase App Check / Play Integrity attestation.
 * Static APK tokens are explicitly NOT used.
 */
export async function authenticateRequest(
  req: Request,
): Promise<{ ok: true; ctx: AuthenticatedContext } | { ok: false; response: Response }> {
  const supabaseUrl = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!supabaseUrl || !serviceKey) {
    return {
      ok: false,
      response: jsonResponse({ error: "Backend auth environment not configured" }, 503),
    };
  }

  const jwt = extractBearerJwt(req);
  if (!jwt) {
    return {
      ok: false,
      response: jsonResponse({ error: "Missing or malformed bearer session token" }, 401),
    };
  }

  const db = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data, error } = await db.auth.getUser(jwt);
  if (error || !data?.user?.id) {
    return {
      ok: false,
      response: jsonResponse({ error: "Invalid or expired session token" }, 401),
    };
  }

  const appAttested = await verifyOptionalAppCheck(req);
  if (!appAttested) {
    return {
      ok: false,
      response: jsonResponse({ error: "App attestation verification failed" }, 401),
    };
  }

  return {
    ok: true,
    ctx: {
      userId: data.user.id,
      clientIp: extractClientIp(req),
      db,
    },
  };
}

export interface RateAndQuotaLimits {
  scope: string;
  perUserPerMinute: number;
  perIpPerMinute: number;
  perUserPerDay?: number;
  globalPerDay?: number;
}

export async function enforceRateAndQuota(
  ctx: AuthenticatedContext,
  limits: RateAndQuotaLimits,
  options: { checkRateLimits?: boolean; checkGlobalUpstreamQuota?: boolean } = {},
): Promise<{ allowed: true } | { allowed: false; reason: "rate_limit" | "daily_quota" }> {
  const { db, scope, userId, clientIp } = { db: ctx.db, ...limits, userId: ctx.userId, clientIp: ctx.clientIp };

  if (options.checkRateLimits ?? true) {
    const [userMinRes, ipMinRes] = await Promise.all([
      db.rpc("consume_rate_limit", {
        p_client_key: `${scope}:user:${userId}`,
        p_window_seconds: 60,
        p_max_requests: limits.perUserPerMinute,
      }),
      db.rpc("consume_rate_limit", {
        p_client_key: `${scope}:ip:${clientIp}`,
        p_window_seconds: 60,
        p_max_requests: limits.perIpPerMinute,
      }),
    ]);

    if (userMinRes.error || ipMinRes.error) {
      console.error("Rate limit check error", userMinRes.error?.message ?? ipMinRes.error?.message);
      return { allowed: false, reason: "rate_limit" };
    }
    if (!userMinRes.data || !ipMinRes.data) {
      return { allowed: false, reason: "rate_limit" };
    }
  }

  if (limits.perUserPerDay) {
    const userDayRes = await db.rpc("consume_daily_quota", {
      p_quota_key: `${scope}:user:${userId}`,
      p_max_requests: limits.perUserPerDay,
    });
    if (userDayRes.error || !userDayRes.data) {
      return { allowed: false, reason: "daily_quota" };
    }
  }

  if (limits.globalPerDay && (options.checkGlobalUpstreamQuota ?? true)) {
    const globalDayRes = await db.rpc("consume_daily_quota", {
      p_quota_key: `${scope}:global`,
      p_max_requests: limits.globalPerDay,
    });
    if (globalDayRes.error || !globalDayRes.data) {
      return { allowed: false, reason: "daily_quota" };
    }
  }

  return { allowed: true };
}
