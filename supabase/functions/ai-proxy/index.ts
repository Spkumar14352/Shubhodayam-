import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
  sanitizeText,
  sha256Hex,
} from "../_shared/security.ts";
import {
  buildNextUtcMidnightIso,
  DEFAULT_IP_AI_DAILY_ABUSE_LIMIT,
  type QuotaSummary,
  resolvePanditDailyLimit,
} from "../_shared/billing.ts";
import {
  buildPanditContents,
  buildPanditSystemInstruction,
  callGeminiWithOptionalFallback,
  clampMaxOutputTokens,
  cleanText,
  DEFAULT_GEMINI_API_VERSION,
  DEFAULT_GEMINI_MODEL,
  DEFAULT_PANDIT_MAX_TOKENS,
  DEFAULT_UPSTREAM_TIMEOUT_MS,
  formatAstrologyContextBlock,
  formatPanchangContext,
  MAX_QUESTION_CHARS,
  resolveGeminiApiVersion,
  resolveGeminiModel,
  resolveOptionalFallbackModel,
  resolvePanditCategory,
  resolvePanditMode,
  sanitizeConversationHistory,
  validateAstrologyContext,
} from "./pandit.ts";

const MAX_BODY_BYTES = 20_480; // Bounded headroom for validated multi-turn history, Panchangam & optional zero-PII astrologyContext

interface AiProxyRequest {
  task?: "pandit" | "baby_names" | "greeting" | "invitation" | "report";
  language?: "te" | "en";
  mode?: string;
  consentConfirmed?: boolean;
  question?: string;
  history?: Array<{ role?: string; text?: string }>;
  rasiName?: string;
  panchangSummary?: string;
  panchangContext?: Record<string, unknown>;
  astrologyContext?: Record<string, unknown>;
  syllable?: string;
  gender?: string;
  category?: string;
  topic?: string;
  occasion?: string;
  details?: string;
  feature?: "pandit" | "baby_names" | "greeting" | "invitation";
  reason?: "inaccurate" | "inappropriate" | "offensive" | "misleading" | "other";
  excerpt?: string;
  note?: string;
  sourceKind?: "ai" | "offline_fallback";
  isPersonalized?: boolean;
  clientReportId?: string;
}

const VALID_TASKS = new Set(["pandit", "baby_names", "greeting", "invitation"]);
const VALID_REPORT_REASONS = new Set(["inaccurate", "inappropriate", "offensive", "misleading", "other"]);
const VALID_CLIENT_REPORT_ID = /^[A-Za-z0-9_-]{8,64}$/;
const VALID_LANGUAGES = new Set(["te", "en"]);
const VALID_GENDERS = new Set([
  "boys",
  "girls",
  "either boys or girls (unisex names)",
  "boys or girls",
]);
const VALID_OCCASIONS = new Set([
  "Wedding",
  "Griha Pravesam",
  "Upanayanam",
  "Namakaranam",
  "Half-saree / Dhoti",
  "Birthday",
]);

interface BuiltRequest {
  requestBody: Record<string, unknown>;
  cacheTtlMs: number;
  cacheInput: string | null;
}

function logSanitized(event: string, meta: Record<string, string | number | boolean | null>) {
  // Never log API keys, prompts, user messages, or auth tokens.
  console.warn(JSON.stringify({ event, ...meta }));
}

function buildValidatedRequest(payload: AiProxyRequest): BuiltRequest | null {
  if (!payload || typeof payload !== "object") return null;
  if (!payload.task || !VALID_TASKS.has(payload.task)) return null;
  if (!payload.language || !VALID_LANGUAGES.has(payload.language)) return null;

  const isTelugu = payload.language === "te";
  switch (payload.task) {
    case "pandit": {
      const question = cleanText(payload.question, MAX_QUESTION_CHARS);
      if (question.length < 2) return null;
      const mode = resolvePanditMode(payload.mode);
      if (!mode) return null;
      const category = resolvePanditCategory(payload.category);
      if (category === null) return null;

      let astrologyBlock: string | undefined;
      if (mode !== "GENERAL") {
        // Explicit opt-in consent + strictly validated zero-PII context are mandatory.
        if (payload.consentConfirmed !== true) return null;
        const validated = validateAstrologyContext(payload.astrologyContext);
        if (!validated.ok) return null;
        astrologyBlock = formatAstrologyContextBlock(validated.context);
      } else if (payload.astrologyContext !== undefined) {
        // Reject unexpected astrologyContext on GENERAL mode to prevent accidental leakage.
        return null;
      }

      const rasi = sanitizeText(payload.rasiName, 60) || "Mesha";
      const history = sanitizeConversationHistory(payload.history);
      const panchangBlock = formatPanchangContext(payload.panchangContext, payload.panchangSummary);
      const systemText = buildPanditSystemInstruction(payload.language, rasi, panchangBlock, {
        mode,
        category,
        astrologyContextBlock: astrologyBlock,
      });
      const contents = buildPanditContents(history, question);
      const maxTokens = clampMaxOutputTokens(
        Deno.env.get("AI_PANDIT_MAX_OUTPUT_TOKENS"),
        DEFAULT_PANDIT_MAX_TOKENS,
      );

      return {
        cacheTtlMs: 0, // Personal multi-turn Q&A and astrology context are NEVER cached across users
        cacheInput: null,
        requestBody: {
          system_instruction: {
            parts: [{ text: systemText }],
          },
          contents,
          generationConfig: {
            temperature: mode === "GENERAL" ? 0.45 : 0.35,
            maxOutputTokens: maxTokens,
          },
        },
      };
    }

    case "baby_names": {
      const syllable = sanitizeText(payload.syllable, 12);
      if (!/^[A-Za-z]{1,12}$/.test(syllable)) return null;
      const rawGender = sanitizeText(payload.gender, 48).toLowerCase() || "boys or girls";
      const gender = VALID_GENDERS.has(rawGender) ? rawGender : "boys or girls";
      const meaningLang = isTelugu ? "Telugu" : "English";
      const normalizedKey = `baby_names:${payload.language}:${syllable.toLowerCase()}:${gender}`;
      return {
        cacheTtlMs: 24 * 60 * 60 * 1000,
        cacheInput: normalizedKey,
        requestBody: {
          contents: [{
            parts: [{
              text: [
                `Suggest 20 Telugu or Sanskrit baby names for ${gender} whose first syllable sounds like "${syllable}".`,
                "Only use real names with a widely accepted meaning. Do not invent names or meanings.",
                `Return only a JSON array of 20 objects with keys: "name" (English letters), "telugu" (Telugu script), "meaning" (brief ${meaningLang}).`,
              ].join("\n"),
            }],
          }],
          generationConfig: {
            temperature: 0.6,
            maxOutputTokens: 1200,
            responseMimeType: "application/json",
          },
        },
      };
    }

    case "greeting": {
      const category = sanitizeText(payload.category, 60);
      const topic = sanitizeText(payload.topic, 120);
      if (!category || !topic) return null;
      const targetLang = isTelugu ? "Telugu" : "English";
      const normalizedKey = `greeting:${payload.language}:${category.toLowerCase()}:${topic.toLowerCase()}`;
      return {
        cacheTtlMs: 12 * 60 * 60 * 1000,
        cacheInput: normalizedKey,
        requestBody: {
          contents: [{
            parts: [{
              text: [
                `Write a short, warm, polite greeting message in ${targetLang} for a greeting card.`,
                `Category: ${category}`,
                `Topic: ${topic}`,
                "Rules: Under 25 words; warm and respectful; no quotes or markdown; output ONLY the greeting text.",
              ].join("\n"),
            }],
          }],
          generationConfig: {
            temperature: 0.7,
            maxOutputTokens: 80,
          },
        },
      };
    }

    case "invitation": {
      const occasion = sanitizeText(payload.occasion, 60);
      const details = sanitizeText(payload.details, 600);
      if (!occasion || !VALID_OCCASIONS.has(occasion) || details.length < 4) return null;
      const targetLang = isTelugu ? "Telugu (in Telugu script)" : "English";
      return {
        cacheTtlMs: 0, // Contains family names/venue details — never cached across users
        cacheInput: null,
        requestBody: {
          contents: [{
            parts: [{
              text: [
                `Write a traditional, warm and respectful invitation paragraph in ${targetLang} for this family function (${occasion}).`,
                "Use at most 60 words. Use only the details below; do not invent names, dates, or places.",
                "Output only the paragraph, with no title, quotes, or markdown.",
                details,
              ].join("\n"),
            }],
          }],
          generationConfig: {
            temperature: 0.7,
            maxOutputTokens: 140,
          },
        },
      };
    }
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405, { Allow: "POST" });
  }

  const contentType = req.headers.get("content-type") ?? "";
  if (!contentType.toLowerCase().includes("application/json")) {
    return jsonResponse({ error: "Content-Type must be application/json" }, 415);
  }

  const contentLength = Number.parseInt(req.headers.get("content-length") ?? "0", 10);
  if (Number.isFinite(contentLength) && contentLength > MAX_BODY_BYTES) {
    return jsonResponse({ error: "Request payload too large" }, 413);
  }

  const auth = await authenticateRequest(req);
  if (!auth.ok) return auth.response;

  let rawBody: string;
  try {
    rawBody = await req.text();
  } catch {
    return jsonResponse({ error: "Unable to read request body" }, 400);
  }
  if (new TextEncoder().encode(rawBody).byteLength > MAX_BODY_BYTES) {
    return jsonResponse({ error: "Request payload too large" }, 413);
  }

  let body: AiProxyRequest;
  try {
    body = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "Invalid JSON payload" }, 400);
  }

  // Handle validated in-app AI content reporting under a dedicated rate/daily cap.
  if (body?.task === "report") {
    const feature = body.feature;
    const reason = body.reason;
    const language = body.language;
    const isPersonalizedReport = body.isPersonalized === true;
    const rawExcerpt = sanitizeText(body.excerpt, 600);
    // Defense-in-depth: never persist personalized astrology response excerpts in reports.
    const excerpt = isPersonalizedReport
      ? "[personalized_astrology_response_redacted]"
      : rawExcerpt;
    const note = sanitizeText(body.note, 400);
    const sourceKind = body.sourceKind === "offline_fallback" ? "offline_fallback" : "ai";
    const rawClientReportId = typeof body.clientReportId === "string" ? body.clientReportId.trim() : "";
    const clientReportId = rawClientReportId.length > 0 ? rawClientReportId : null;

    if (clientReportId !== null && !VALID_CLIENT_REPORT_ID.test(clientReportId)) {
      return jsonResponse({ error: "Invalid clientReportId format" }, 400);
    }

    if (
      !feature ||
      !VALID_TASKS.has(feature) ||
      !reason ||
      !VALID_REPORT_REASONS.has(reason) ||
      !language ||
      !VALID_LANGUAGES.has(language) ||
      excerpt.length < 1
    ) {
      return jsonResponse({ error: "Invalid AI report payload" }, 400);
    }

    const reportLimit = await enforceRateAndQuota(
      auth.ctx,
      {
        scope: "ai_report",
        perUserPerMinute: readPositiveIntEnv("AI_REPORT_RATE_LIMIT_USER_PER_MIN", 5),
        perIpPerMinute: readPositiveIntEnv("AI_REPORT_RATE_LIMIT_IP_PER_MIN", 15),
        perUserPerDay: readPositiveIntEnv("AI_REPORT_DAILY_USER_LIMIT", 25),
      },
      { checkRateLimits: true, checkGlobalUpstreamQuota: false },
    );
    if (!reportLimit.allowed) {
      return jsonResponse(
        { error: "Too many reports submitted. Please try again later." },
        429,
        { "Retry-After": "60" },
      );
    }

    const baseRow = {
      user_id: auth.ctx.userId,
      feature,
      reason,
      excerpt,
      user_note: note,
      language,
      source_kind: sourceKind,
    };

    let insertResult = await auth.ctx.db
      .from("ai_content_reports")
      .insert(clientReportId ? { ...baseRow, client_report_id: clientReportId } : baseRow)
      .select("id")
      .single();

    // Backward compatibility: if optional Phase 3.1 column migration has not been applied yet,
    // retry insert without client_report_id so reporting remains operational.
    if (
      insertResult.error &&
      clientReportId &&
      (insertResult.error.code === "42703" || insertResult.error.code === "PGRST204")
    ) {
      insertResult = await auth.ctx.db
        .from("ai_content_reports")
        .insert(baseRow)
        .select("id")
        .single();
    }

    if (insertResult.error && clientReportId && insertResult.error.code === "23505") {
      const { data: existing } = await auth.ctx.db
        .from("ai_content_reports")
        .select("id")
        .eq("user_id", auth.ctx.userId)
        .eq("client_report_id", clientReportId)
        .maybeSingle();
      return jsonResponse(
        { ok: true, reportId: existing?.id ?? null, deduplicated: true },
        200,
      );
    }

    if (insertResult.error) {
      logSanitized("ai_report_insert_failed", { code: insertResult.error.code ?? "unknown" });
      return jsonResponse({ error: "Could not save report right now" }, 503);
    }

    return jsonResponse({ ok: true, reportId: insertResult.data?.id ?? null, deduplicated: false }, 201);
  }

  const spec = buildValidatedRequest(body);
  if (!spec) {
    return jsonResponse({ error: "Invalid or incomplete AI request parameters" }, 400);
  }

  // Always enforce per-user and per-IP request rate limits BEFORE cache lookup/return.
  const readRateCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "ai_read",
      perUserPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_USER_PER_MIN", 15),
      perIpPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_IP_PER_MIN", 30),
    },
    { checkRateLimits: true, checkGlobalUpstreamQuota: false },
  );
  if (!readRateCheck.allowed) {
    return jsonResponse({ error: "Too many AI requests. Please wait a moment." }, 429, { "Retry-After": "60" });
  }

  // Check shared cache for non-PII deterministic tasks (baby_names, greeting)
  let cacheKey: string | null = null;
  if (spec.cacheInput && spec.cacheTtlMs > 0) {
    cacheKey = await sha256Hex(spec.cacheInput);
    const { data: cached } = await auth.ctx.db
      .from("ai_response_cache")
      .select("response_text, expires_at")
      .eq("cache_key", cacheKey)
      .maybeSingle();

    if (cached && Date.parse(cached.expires_at) > Date.now()) {
      return jsonResponse({ text: cached.response_text }, 200, { "X-Cache": "HIT" });
    }
  }

  // Plan-based server-verified daily quota for AI Pandit (FREE=3/day, GOLD=30/day).
  // Failed requests, missing API keys, and global capacity rejections are refunded atomically.
  let panditQuota: QuotaSummary | null = null;
  let panditQuotaKey: string | null = null;
  const isPanditTask = body.task === "pandit";

  if (isPanditTask) {
    let tier: "FREE" | "GOLD" = "FREE";
    const entRes = await auth.ctx.db.rpc("get_user_active_entitlement", { p_user_id: auth.ctx.userId });
    if (!entRes.error && entRes.data && typeof entRes.data === "object") {
      const ent = entRes.data as Record<string, unknown>;
      if (ent.tier === "GOLD" && ent.status === "GOLD") {
        tier = "GOLD";
      }
    }

    const dailyLimit = resolvePanditDailyLimit(
      tier,
      Deno.env.get("AI_PANDIT_FREE_DAILY_LIMIT"),
      Deno.env.get("AI_PANDIT_GOLD_DAILY_LIMIT"),
    );
    panditQuotaKey = `ai_pandit:user:${auth.ctx.userId}`;
    const resetAtFallback = buildNextUtcMidnightIso();

    const ipGuardLimit = Math.max(
      readPositiveIntEnv("AI_PANDIT_IP_DAILY_LIMIT", DEFAULT_IP_AI_DAILY_ABUSE_LIMIT),
      tier === "GOLD" ? dailyLimit : 0,
    );
    const ipQuotaRes = await auth.ctx.db.rpc("consume_daily_quota", {
      p_quota_key: `ai_pandit:ip:${auth.ctx.clientIp}`,
      p_max_requests: ipGuardLimit,
    });
    if (ipQuotaRes.error || !ipQuotaRes.data) {
      return jsonResponse(
        {
          error: "Daily AI Pandit limit reached for this network. Please try again tomorrow.",
          reason: "daily_quota_exceeded",
          quota: { tier, used: dailyLimit, limit: dailyLimit, remaining: 0, resetAt: resetAtFallback },
        },
        429,
        { "Retry-After": "3600", "X-Upstream-Error-Reason": "daily_quota_exceeded" },
      );
    }

    const reserveRes = await auth.ctx.db.rpc("try_consume_ai_pandit_quota", {
      p_quota_key: panditQuotaKey,
      p_max_requests: dailyLimit,
    });
    if (!reserveRes.error && reserveRes.data && typeof reserveRes.data === "object") {
      const q = reserveRes.data as Record<string, unknown>;
      panditQuota = {
        tier,
        used: Number(q.used ?? 0),
        limit: Number(q.limit ?? dailyLimit),
        remaining: Number(q.remaining ?? 0),
        resetAt: String(q.resetAt ?? resetAtFallback),
      };
      if (q.allowed !== true) {
        return jsonResponse(
          {
            error: tier === "GOLD"
              ? "You have reached today's 30 AI Pandit questions. Your limit resets tomorrow."
              : "You have used today's 3 free AI Pandit questions. Upgrade to Gold for 30 questions/day.",
            reason: "daily_quota_exceeded",
            quota: panditQuota,
          },
          429,
          { "Retry-After": "3600", "X-Upstream-Error-Reason": "daily_quota_exceeded" },
        );
      }
    } else {
      // Backward-compatible fallback if Phase 6B SQL migration has not yet been applied.
      const fallbackCheck = await auth.ctx.db.rpc("consume_daily_quota", {
        p_quota_key: panditQuotaKey,
        p_max_requests: dailyLimit,
      });
      if (fallbackCheck.error || !fallbackCheck.data) {
        return jsonResponse(
          {
            error: tier === "GOLD"
              ? "You have reached today's 30 AI Pandit questions. Your limit resets tomorrow."
              : "You have used today's 3 free AI Pandit questions. Upgrade to Gold for 30 questions/day.",
            reason: "daily_quota_exceeded",
            quota: { tier, used: dailyLimit, limit: dailyLimit, remaining: 0, resetAt: resetAtFallback },
          },
          429,
          { "Retry-After": "3600", "X-Upstream-Error-Reason": "daily_quota_exceeded" },
        );
      }
      panditQuota = { tier, used: 1, limit: dailyLimit, remaining: Math.max(dailyLimit - 1, 0), resetAt: resetAtFallback };
    }
  }

  const refundPanditQuotaIfNeeded = async () => {
    if (!isPanditTask || !panditQuotaKey) return;
    await auth.ctx.db.rpc("refund_ai_pandit_quota", { p_quota_key: panditQuotaKey });
    if (panditQuota) {
      panditQuota = {
        ...panditQuota,
        used: Math.max(panditQuota.used - 1, 0),
        remaining: Math.min(panditQuota.remaining + 1, panditQuota.limit),
      };
    }
  };

  // Charge global upstream quota (and per-user cap for non-pandit tasks) on cache miss before calling Gemini.
  const upstreamQuotaCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "ai_upstream",
      perUserPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_USER_PER_MIN", 15),
      perIpPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_IP_PER_MIN", 30),
      perUserPerDay: isPanditTask ? undefined : readPositiveIntEnv("AI_DAILY_USER_LIMIT", 40),
      globalPerDay: readPositiveIntEnv("AI_DAILY_GLOBAL_LIMIT", 2000),
    },
    { checkRateLimits: false, checkGlobalUpstreamQuota: true },
  );

  if (!upstreamQuotaCheck.allowed) {
    await refundPanditQuotaIfNeeded();
    return jsonResponse(
      {
        error: "AI service is temporarily at daily capacity. Please try again later.",
        reason: isPanditTask ? "global_capacity_reached" : "quota_exceeded",
        ...(panditQuota ? { quota: panditQuota } : {}),
      },
      429,
      {
        "Retry-After": "3600",
        "X-Upstream-Error-Reason": isPanditTask ? "global_capacity_reached" : "quota_exceeded",
      },
    );
  }

  const apiKey = Deno.env.get("GEMINI_API_KEY")?.trim();
  if (!apiKey) {
    await refundPanditQuotaIfNeeded();
    logSanitized("ai_proxy_missing_key", { task: body.task ?? "unknown" });
    return jsonResponse(
      { error: "AI service is not configured on backend", reason: "missing_api_key" },
      503,
      { "X-Upstream-Error-Reason": "missing_api_key" },
    );
  }

  const apiVersion = resolveGeminiApiVersion(Deno.env.get("GEMINI_API_VERSION") ?? DEFAULT_GEMINI_API_VERSION);
  const primaryModel = resolveGeminiModel(Deno.env.get("GEMINI_MODEL"), DEFAULT_GEMINI_MODEL);
  const fallbackModel = resolveOptionalFallbackModel(Deno.env.get("GEMINI_FALLBACK_MODEL"), primaryModel);
  const timeoutMs = readPositiveIntEnv("GEMINI_TIMEOUT_MS", DEFAULT_UPSTREAM_TIMEOUT_MS);

  const result = await callGeminiWithOptionalFallback({
    apiKey,
    apiVersion,
    primaryModel,
    fallbackModel,
    requestBody: spec.requestBody,
    timeoutMs,
  });

  if (!result.ok || !result.text || result.text.trim().length === 0) {
    await refundPanditQuotaIfNeeded();
    logSanitized("ai_proxy_upstream_failed", {
      task: body.task ?? "unknown",
      model: result.modelUsed,
      httpStatus: result.httpStatus,
      reason: result.errorReason ?? "unknown",
      attemptedFallback: result.attemptedFallback,
    });

    const reason = result.errorReason ?? "upstream_error";
    if (result.httpStatus === 429) {
      return jsonResponse(
        {
          error: "AI service is temporarily at capacity. Your question was not counted.",
          reason: isPanditTask ? "global_capacity_reached" : reason,
          ...(panditQuota ? { quota: panditQuota } : {}),
        },
        429,
        {
          "Retry-After": "60",
          "X-Upstream-Error-Reason": isPanditTask ? "global_capacity_reached" : reason,
          "X-AI-Model": result.modelUsed,
        },
      );
    }
    if (result.httpStatus === 404) {
      return jsonResponse(
        { error: "Configured AI model is unavailable", reason: "model_not_found" },
        502,
        { "X-Upstream-Error-Reason": "model_not_found", "X-AI-Model": result.modelUsed },
      );
    }
    const status = result.httpStatus === 504 ? 504 : 502;
    return jsonResponse(
      { error: "AI service temporarily unavailable. Your question was not counted.", reason },
      status,
      { "X-Upstream-Error-Reason": reason, "X-AI-Model": result.modelUsed },
    );
  }

  if (cacheKey && spec.cacheTtlMs > 0) {
    const expiresAt = new Date(Date.now() + spec.cacheTtlMs).toISOString();
    const { error: cacheErr } = await auth.ctx.db.from("ai_response_cache").upsert({
      cache_key: cacheKey,
      task: body.task!,
      response_text: result.text,
      created_at: new Date().toISOString(),
      expires_at: expiresAt,
    });
    if (cacheErr) logSanitized("ai_cache_upsert_failed", { code: cacheErr.code ?? "unknown" });
  }

  return jsonResponse(
    {
      text: result.text,
      model: result.modelUsed,
      finishReason: result.finishReason,
      ...(panditQuota ? { quota: panditQuota } : {}),
    },
    200,
    {
      "X-Cache": "MISS",
      "X-AI-Model": result.modelUsed,
    },
  );
});
