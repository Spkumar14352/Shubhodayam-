# Phase 5A.3-B — Security Review

## Secret Hygiene & Credential Isolation

- **No Gemini API key in Android:** Release builds strictly suppress any direct `GEMINI_API_KEY` usage and communicate only with the authenticated HTTPS `ai-proxy` Edge Function.
- **No `service_role` keys in client code:** `BackendConfigValidator.kt` remains intact and enforced.
- **Static hygiene scan:** `node .github/scripts/check_static_hygiene.mjs` passed with **0 findings**; regression suite `check_static_hygiene.test.mjs` passed **7/7**.
- **Sanitized logging:** `ai-proxy` and `AiPanditService` log only sanitized status codes/reasons (`X-Upstream-Error-Reason`, `X-AI-Model`, exception simple name) — never API keys, JWTs, prompts, raw user questions, or raw upstream error messages.

## Authentication, Authorization & Quotas

- **JWT verification:** `authenticateRequest(req)` remains mandatory on every `ai-proxy` call.
- **Expired token handling:** `AiPanditService` attempts at most one `authRefreshProvider` refresh on HTTP `401` before failing gracefully.
- **Rate limits & daily quotas:** `ai_read` per-user/per-IP limits still run **before** cache lookup; `ai_upstream` daily quotas guard Gemini calls.
- **Privacy:** Personal `pandit` Q&A uses `cacheTtlMs: 0` (never cached across users, never stored in `ai_response_cache`).

## Prompt Injection & Role Spoofing Defenses

- **System instruction separation:** Behavioral rules and calculated Panchangam context live exclusively in `system_instruction.parts` — never concatenated with untrusted user text.
- **Privileged role filtering:** Both `AiPanditService.sanitizeHistory` and `pandit.ts#sanitizeConversationHistory` strictly allow only `"user"` and `"model"`; `system`, `developer`, `tool`, and `function` roles are dropped.
- **History & input bounds:** Max `8` turns, `500` chars/turn, `3200` total history chars, `800` chars/question, `16_384` max request body bytes.
- **Response validation:** `parseGeminiGenerateContent` strips internal `thought: true` parts and rejects `SAFETY`, `PROHIBITED_CONTENT`, `promptFeedback.blockReason`, empty candidates, and malformed JSON.
- **Location privacy:** `latitude`, `longitude`, `lat`, `lon`, `gps`, and `coordinates` are excluded client-side in `PanchangPromptContext.toJsonObject()` and explicitly ignored server-side in `formatPanchangContext()`.

## Content & Cultural Safety

- System prompt forbids medical/legal/financial/emergency advice, fear-based claims, supernatural guarantees, and invented scriptural citations or Panchangam timings.
- Cultural disclaimer is displayed visibly inside the chat screen, and per-message AI content reporting remains intact with idempotent `clientReportId`.
