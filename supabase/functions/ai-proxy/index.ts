import {
  authenticateRequest,
  enforceRateAndQuota,
  jsonResponse,
  readPositiveIntEnv,
  sanitizeText,
  sha256Hex,
} from "../_shared/security.ts";

const GEMINI_ENDPOINT =
  "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";
const MAX_BODY_BYTES = 8192;

interface AiProxyRequest {
  task?: "pandit" | "baby_names" | "greeting" | "invitation" | "report";
  language?: "te" | "en";
  question?: string;
  rasiName?: string;
  panchangSummary?: string;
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

interface BuiltPrompt {
  prompt: string;
  jsonMode: boolean;
  maxTokens: number;
  temperature: number;
  cacheTtlMs: number;
  cacheInput: string | null;
}

function buildValidatedPrompt(payload: AiProxyRequest): BuiltPrompt | null {
  if (!payload || typeof payload !== "object") return null;
  if (!payload.task || !VALID_TASKS.has(payload.task)) return null;
  if (!payload.language || !VALID_LANGUAGES.has(payload.language)) return null;

  const isTelugu = payload.language === "te";
  switch (payload.task) {
    case "pandit": {
      const question = sanitizeText(payload.question, 400);
      if (question.length < 2) return null;
      const rasi = sanitizeText(payload.rasiName, 60) || "Mesha";
      const summary = sanitizeText(payload.panchangSummary, 240);
      const targetLang = isTelugu ? "Telugu (natural Telugu script)" : "English";
      const contextLine = summary ? `Today's Panchangam context: ${summary}\n` : "";
      return {
        jsonMode: false,
        maxTokens: 260,
        temperature: 0.5,
        cacheTtlMs: 0, // Personal Q&A is not cached across users
        cacheInput: null,
        prompt: [
          "You are a respectful, knowledgeable Telugu Vedic & cultural scholar assisting users of Shubhodaya.",
          `Answer in ${targetLang} in 2 to 4 concise sentences (under 110 words).`,
          `User's selected Rasi: ${rasi}.`,
          contextLine,
          "Rules: Keep advice grounded in traditional Panchangam/festivals/slokas; do NOT provide medical, legal, or financial advice; do NOT make fearful claims or guaranteed supernatural promises; plain text only.",
          `Question: ${question}`,
        ].join("\n"),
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
        jsonMode: true,
        maxTokens: 1200,
        temperature: 0.6,
        cacheTtlMs: 24 * 60 * 60 * 1000, // 24 hours
        cacheInput: normalizedKey,
        prompt: [
          `Suggest 20 Telugu or Sanskrit baby names for ${gender} whose first syllable sounds like "${syllable}".`,
          "Only use real names with a widely accepted meaning. Do not invent names or meanings.",
          `Return only a JSON array of 20 objects with keys: "name" (English letters), "telugu" (Telugu script), "meaning" (brief ${meaningLang}).`,
        ].join("\n"),
      };
    }

    case "greeting": {
      const category = sanitizeText(payload.category, 60);
      const topic = sanitizeText(payload.topic, 120);
      if (!category || !topic) return null;
      const targetLang = isTelugu ? "Telugu" : "English";
      const normalizedKey = `greeting:${payload.language}:${category.toLowerCase()}:${topic.toLowerCase()}`;
      return {
        jsonMode: false,
        maxTokens: 80,
        temperature: 0.7,
        cacheTtlMs: 12 * 60 * 60 * 1000, // 12 hours
        cacheInput: normalizedKey,
        prompt: [
          `Write a short, warm, polite greeting message in ${targetLang} for a greeting card.`,
          `Category: ${category}`,
          `Topic: ${topic}`,
          "Rules: Under 25 words; warm and respectful; no quotes or markdown; output ONLY the greeting text.",
        ].join("\n"),
      };
    }

    case "invitation": {
      const occasion = sanitizeText(payload.occasion, 60);
      const details = sanitizeText(payload.details, 600);
      if (!occasion || !VALID_OCCASIONS.has(occasion) || details.length < 4) return null;
      const targetLang = isTelugu ? "Telugu (in Telugu script)" : "English";
      return {
        jsonMode: false,
        maxTokens: 140,
        temperature: 0.7,
        cacheTtlMs: 0, // Contains family names/venue details — never cached across users
        cacheInput: null,
        prompt: [
          `Write a traditional, warm and respectful invitation paragraph in ${targetLang} for this family function (${occasion}).`,
          "Use at most 60 words. Use only the details below; do not invent names, dates, or places.",
          "Output only the paragraph, with no title, quotes, or markdown.",
          details,
        ].join("\n"),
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
    const excerpt = sanitizeText(body.excerpt, 600);
    const note = sanitizeText(body.note, 400);
    const sourceKind = body.sourceKind === "offline_fallback" ? "offline_fallback" : "ai";
    const rawClientReportId = typeof body.clientReportId === "string" ? body.clientReportId.trim() : "";
    const clientReportId = rawClientReportId.length > 0 ? rawClientReportId : null;

    if (clientReportId !== null && !VALID_CLIENT_REPORT_ID.test(clientReportId)) {
      return jsonResponse({ error: "Invalid clientReportId format" }, 400);
    }

    if (!feature || !VALID_TASKS.has(feature) || !reason || !VALID_REPORT_REASONS.has(reason) || !language || !VALID_LANGUAGES.has(language) || excerpt.length < 1) {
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
      return jsonResponse({ error: "Too many reports submitted. Please try again later." }, 429, { "Retry-After": "60" });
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
      console.error("Could not persist AI content report", insertResult.error.message);
      return jsonResponse({ error: "Could not save report right now" }, 503);
    }

    return jsonResponse({ ok: true, reportId: insertResult.data?.id ?? null, deduplicated: false }, 201);
  }

  const spec = buildValidatedPrompt(body);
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

  // Charge daily per-user and global upstream quotas only on a cache miss before calling Gemini.
  const upstreamQuotaCheck = await enforceRateAndQuota(
    auth.ctx,
    {
      scope: "ai_upstream",
      perUserPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_USER_PER_MIN", 15),
      perIpPerMinute: readPositiveIntEnv("AI_RATE_LIMIT_IP_PER_MIN", 30),
      perUserPerDay: readPositiveIntEnv("AI_DAILY_USER_LIMIT", 40),
      globalPerDay: readPositiveIntEnv("AI_DAILY_GLOBAL_LIMIT", 2000),
    },
    { checkRateLimits: false, checkGlobalUpstreamQuota: true },
  );

  if (!upstreamQuotaCheck.allowed) {
    return jsonResponse(
      { error: "Daily AI quota reached. Please try again later." },
      429,
      { "Retry-After": "3600" },
    );
  }

  const apiKey = Deno.env.get("GEMINI_API_KEY")?.trim();
  if (!apiKey) {
    return jsonResponse({ error: "AI service is not configured on backend" }, 503);
  }

  const generationConfig: Record<string, unknown> = {
    temperature: spec.temperature,
    maxOutputTokens: spec.maxTokens,
  };
  if (spec.jsonMode) {
    generationConfig.responseMimeType = "application/json";
  }

  try {
    const upstream = await fetch(GEMINI_ENDPOINT, {
      method: "POST",
      signal: AbortSignal.timeout(15_000),
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify({
        contents: [{ parts: [{ text: spec.prompt }] }],
        generationConfig,
      }),
    });

    if (upstream.status === 429) {
      await upstream.body?.cancel();
      return jsonResponse({ error: "AI upstream quota temporarily exceeded" }, 429, { "Retry-After": "60" });
    }
    if (!upstream.ok) {
      console.error(`Gemini upstream HTTP ${upstream.status}`);
      await upstream.body?.cancel();
      return jsonResponse({ error: "AI service temporarily unavailable" }, 502);
    }

    const data = await upstream.json();
    const text = data?.candidates?.[0]?.content?.parts?.[0]?.text ?? "";
    if (!text) {
      return jsonResponse({ error: "AI service returned an empty response" }, 502);
    }

    if (cacheKey && spec.cacheTtlMs > 0) {
      const expiresAt = new Date(Date.now() + spec.cacheTtlMs).toISOString();
      const { error: cacheErr } = await auth.ctx.db.from("ai_response_cache").upsert({
        cache_key: cacheKey,
        task: body.task!,
        response_text: text,
        created_at: new Date().toISOString(),
        expires_at: expiresAt,
      });
      if (cacheErr) console.error("Could not persist AI cache", cacheErr.message);
    }

    return jsonResponse({ text }, 200, { "X-Cache": "MISS" });
  } catch (err) {
    console.error("AI proxy request failed", err instanceof Error ? err.message : err);
    return jsonResponse({ error: "AI service temporarily unavailable" }, 502);
  }
});
