# Phase 5A.3-B — Gemini Model Configuration Guide

## Server-Side Environment Variables (`ai-proxy`)

Configure these secrets/env vars in the Supabase project (`vdumcpaxmdgjzmfxeplu`). Never place API keys in Android source code, Gradle files, or `metadata.json`.

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `GEMINI_API_KEY` | Yes | *(none)* | Google AI / Gemini API key used solely by `ai-proxy` via `x-goog-api-key` header. |
| `GEMINI_API_VERSION` | No | `v1beta` | Allowed values: `v1` or `v1beta` (validated by `^v1(beta)?$`). |
| `GEMINI_MODEL` | No | `gemini-3.5-flash-lite` | Primary model ID (leading `models/` stripped automatically; validated by `^[a-z0-9][a-z0-9._-]{1,63}$`). |
| `GEMINI_FALLBACK_MODEL` | No | *(unset)* | Optional backup model tried **only** if the primary model returns HTTP `404` (`NOT_FOUND`). Must differ from `GEMINI_MODEL`. Never triggered on `429` or `401`. |
| `AI_PANDIT_MAX_OUTPUT_TOKENS` | No | `512` | Output token cap clamped to `128..1024`. |
| `GEMINI_TIMEOUT_MS` | No | `18000` | Upstream fetch timeout in milliseconds (`AbortSignal.timeout`). |

## Verifying Available Models for Your Key (`models.list`)

Before finalizing `GEMINI_MODEL` or `GEMINI_FALLBACK_MODEL` in production, query the live Gemini API with your configured server-side key (do **not** paste the key into logs or git):

```bash
curl -sS -H "x-goog-api-key: $GEMINI_API_KEY" \
  "https://generativelanguage.googleapis.com/v1beta/models" \
  | node -e '
    const fs = require("fs");
    const data = JSON.parse(fs.readFileSync(0, "utf8"));
    const models = (data.models || [])
      .filter(m => Array.isArray(m.supportedGenerationMethods) && m.supportedGenerationMethods.includes("generateContent"))
      .map(m => m.name.replace(/^models\//, ""));
    console.log(models.join("\n"));
  '
```

The same filtering logic is exported in `supabase/functions/ai-proxy/pandit.ts` as `extractGenerateContentModels(data)`.

## Setting Secrets & Deploying

```bash
# Example (replace placeholder securely at runtime; do not commit values)
supabase secrets set GEMINI_MODEL="gemini-3.5-flash-lite" --project-ref vdumcpaxmdgjzmfxeplu
# Optional: set ONLY after verifying the fallback model supports generateContent for your key
# supabase secrets set GEMINI_FALLBACK_MODEL="<verified-fallback-model>" --project-ref vdumcpaxmdgjzmfxeplu

supabase functions deploy ai-proxy --project-ref vdumcpaxmdgjzmfxeplu
```

## Out-of-Scope Debug Constants Observed

The following unrelated services still contain hardcoded `gemini-2.5-flash` constants used **only** for debug-build direct fallback (production calls route through `ai-proxy`):
- `app/src/main/java/com/example/services/GreetingAiService.kt` (line ~260)
- `app/src/main/java/com/example/services/InvitationAiService.kt` (line ~150)
- `app/src/main/java/com/example/services/BabyNamesAiService.kt` (line ~179)

These were intentionally left unchanged to keep Phase 5A.3-B strictly scoped to AI Vedic Pandit.
