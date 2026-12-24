# Phase 5A.3-B — Backend Change Summary

## Files Changed

1. **`supabase/functions/ai-proxy/pandit.ts` (New)**
   - Pure erasable TypeScript module (zero Deno globals; directly testable under Node `v22.24.0`).
   - Provides env validation (`resolveGeminiApiVersion`, `resolveGeminiModel`, `resolveOptionalFallbackModel`, `clampMaxOutputTokens`), endpoint builders (`buildGeminiEndpoint`, `buildGeminiModelsListUrl`), `extractGenerateContentModels`, `sanitizeConversationHistory`, `formatPanchangContext`, `buildPanditSystemInstruction`, `buildPanditContents`, `extractGeminiErrorInfo`, `parseGeminiGenerateContent`, and `callGeminiWithOptionalFallback`.
2. **`supabase/functions/ai-proxy/index.ts` (Modified)**
   - Wired `pandit.ts` for `task: "pandit"`, increased `MAX_BODY_BYTES` safely to `16_384` to carry bounded history and structured Panchangam fields.
   - Moves Pandit rules strictly to `system_instruction.parts`, sends validated multi-turn `contents`, returns `{ text, model, finishReason }`, and attaches sanitized `X-AI-Model` and `X-Upstream-Error-Reason` headers.
   - Logs only sanitized JSON events (`event`, `task`, `model`, `httpStatus`, `reason`, `attemptedFallback`, error `code`).
   - Preserves `baby_names`, `greeting`, `invitation`, `report` (including idempotent `clientReportId`, `42703`/`PGRST204` fallback, and `23505` deduplication), JWT auth (`authenticateRequest`), `ai_read` rate limit before cache, `ai_upstream` daily quota guard, and `cacheTtlMs: 0` for personal `pandit` Q&A.
3. **`supabase/tests/ai_proxy_pandit.test.mjs` (New)**
   - 8 Node tests executing the real `pandit.ts` module.
4. **`supabase/tests/backend_contracts.test.mjs` (Modified)**
   - Extended `ai-proxy` contract test to assert `system_instruction`, `cacheTtlMs: 0`, `X-Upstream-Error-Reason`, `X-AI-Model`, `ALLOWED_HISTORY_ROLES`, configurable model/version, and `thought !== true`.
5. **`.github/workflows/android.yml` (Modified)**
   - Updated the backend test step to run `backend_contracts.test.mjs`, `live_status_discovery.test.mjs`, and `ai_proxy_pandit.test.mjs`.

## Database Migrations

- **None.** No new tables, columns, or RLS changes are required for Phase 5A.3-B. Existing migrations and RLS policies remain untouched.

## Unchanged Edge Functions

- `supabase/functions/live-status/` (Phase 5A.3-A — untouched)
- `supabase/functions/cricket-proxy/` (untouched)
- `supabase/functions/delete-account/` (untouched)

## Required Secret Names (Values Not Committed)

- `GEMINI_API_KEY` (required)
- `GEMINI_API_VERSION` (optional, default `v1beta`)
- `GEMINI_MODEL` (optional, default `gemini-3.5-flash-lite`)
- `GEMINI_FALLBACK_MODEL` (optional, unset by default)
- `AI_PANDIT_MAX_OUTPUT_TOKENS` (optional, default `512`)
- `GEMINI_TIMEOUT_MS` (optional, default `18000`)

## Deployment Command

Run from a machine with Supabase CLI authenticated to project `vdumcpaxmdgjzmfxeplu`:

```bash
supabase functions deploy ai-proxy --project-ref vdumcpaxmdgjzmfxeplu
```
