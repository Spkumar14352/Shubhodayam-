import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
} from "../_shared/security.ts";

const CACHE_MS = 5 * 60 * 1000;
const CRICKET_ENDPOINT = "https://api.cricapi.com/v1/currentMatches";

Deno.serve(async (req) => {
  if (req.method !== "GET") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "GET" });
  }

  // Reject unexpected query parameters to prevent abuse or cache-busting attempts.
  const url = new URL(req.url);
  if ([...url.searchParams.keys()].length > 0) {
    return jsonResponse({ error: "Unexpected query parameters" }, 400);
  }

  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;

  const perUserLimitCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "cricket_read",
      perUserPerMinute: readPositiveIntEnv("CRICKET_RATE_LIMIT_USER_PER_MIN", 12),
      perIpPerMinute: readPositiveIntEnv("CRICKET_RATE_LIMIT_IP_PER_MIN", 30),
    },
    { checkGlobalUpstreamQuota: false },
  );

  const { data: cached } = await auth.ctx.db
    .from("cricket_cache")
    .select("payload, fetched_at")
    .eq("id", 1)
    .maybeSingle();

  const isFresh = cached && Date.now() - Date.parse(cached.fetched_at) < CACHE_MS;
  if (isFresh) {
    if (!perUserLimitCheck.allowed) {
      return jsonResponse({ error: "Too many requests. Please try again shortly." }, 429, { "Retry-After": "60" });
    }
    return jsonResponse(cached.payload, 200, {
      "Cache-Control": "private, max-age=60",
      "X-Cache": "HIT",
    });
  }

  if (!perUserLimitCheck.allowed) {
    return cached
      ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=60", "X-Cache": "STALE" })
      : jsonResponse({ error: "Too many requests. Please try again shortly." }, 429, { "Retry-After": "60" });
  }

  // Protect daily CricAPI upstream quota globally across all users on cache miss.
  const upstreamQuotaCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "cricket_upstream",
      perUserPerMinute: readPositiveIntEnv("CRICKET_RATE_LIMIT_USER_PER_MIN", 12),
      perIpPerMinute: readPositiveIntEnv("CRICKET_RATE_LIMIT_IP_PER_MIN", 30),
      globalPerDay: readPositiveIntEnv("CRICKET_DAILY_UPSTREAM_LIMIT", 80),
    },
    { checkRateLimits: false, checkGlobalUpstreamQuota: true },
  );

  if (!upstreamQuotaCheck.allowed) {
    return cached
      ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=120", "X-Cache": "STALE" })
      : jsonResponse({ error: "Cricket score quota reached. Please try again later." }, 429, { "Retry-After": "300" });
  }

  const apiKey = Deno.env.get("CRICKET_API_KEY")?.trim();
  if (!apiKey) {
    return cached
      ? jsonResponse(cached.payload, 200, { "X-Cache": "STALE" })
      : jsonResponse({ error: "Cricket service is not configured on backend" }, 503);
  }

  try {
    const upstreamUrl = `${CRICKET_ENDPOINT}?apikey=${encodeURIComponent(apiKey)}&offset=0`;
    const upstream = await fetch(upstreamUrl, {
      signal: AbortSignal.timeout(12_000),
      headers: { "User-Agent": "ShubhodayaServerProxy/1.0" },
    });

    if (upstream.status === 429) {
      await upstream.body?.cancel();
      return cached
        ? jsonResponse(cached.payload, 200, { "Cache-Control": "private, max-age=120", "X-Cache": "STALE" })
        : jsonResponse({ error: "Upstream cricket quota temporarily exceeded" }, 429, { "Retry-After": "60" });
    }
    if (!upstream.ok) {
      console.error(`Cricket upstream HTTP ${upstream.status}`);
      await upstream.body?.cancel();
      return cached
        ? jsonResponse(cached.payload, 200, { "X-Cache": "STALE" })
        : jsonResponse({ error: "Cricket service temporarily unavailable" }, 502);
    }

    const payload = await upstream.json();
    if (payload?.status === "success" && Array.isArray(payload?.data)) {
      const { error } = await auth.ctx.db.from("cricket_cache").upsert({
        id: 1,
        payload,
        fetched_at: new Date().toISOString(),
      });
      if (error) console.error("Could not save cricket cache", error.message);
    }

    return jsonResponse(payload, 200, {
      "Cache-Control": "private, max-age=60",
      "X-Cache": "MISS",
    });
  } catch (err) {
    console.error("Cricket proxy refresh failed", err instanceof Error ? err.message : err);
    return cached
      ? jsonResponse(cached.payload, 200, { "X-Cache": "STALE" })
      : jsonResponse({ error: "Cricket service temporarily unavailable" }, 502);
  }
});
