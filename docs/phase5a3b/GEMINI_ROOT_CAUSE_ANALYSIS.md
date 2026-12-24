# Phase 5A.3-B — Gemini HTTP 404 Root Cause Analysis

## Observed Symptoms

- Physical Android testing showed different Telugu questions receiving identical repetitive responses labeled as offline information.
- Independent Supabase log checks previously recorded Gemini-related HTTP `404` responses from `supabase/functions/ai-proxy/`.
- Hardcoded daily Panchangam timings were returned in offline fallback responses.

## Confirmed Root Causes

1. **Hardcoded deprecated model ID in `ai-proxy`**
   - `supabase/functions/ai-proxy/index.ts` previously hardcoded `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent`.
   - `gemini-2.5-flash` is deprecated and restricted on `v1beta` for newer projects/API keys, producing HTTP `404 NOT_FOUND` responses from the Gemini API.
   - No environment variable existed to update the model or API version without code edits and redeploying a hardcoded literal.

2. **Upstream error reasons were discarded**
   - `ai-proxy` previously discarded the Gemini error response body and did not surface sanitized `X-Upstream-Error-Reason` or `X-AI-Model` metadata, making it difficult to distinguish `NOT_FOUND` (model unavailable) from `API_KEY_INVALID`, `RESOURCE_EXHAUSTED`, or `timeout`.

3. **No controlled fallback option**
   - If the configured primary model returned HTTP `404`, the function immediately failed with no operator-configurable fallback model option (`GEMINI_FALLBACK_MODEL`).

4. **Misleading client-side offline fallbacks**
   - On any backend failure (including `404`), `AiPanditService.kt` fell back to a small keyword list plus a catch-all generic devotional paragraph (`"మీ ధర్మ సందేహం శ్లాఘనీయం..."`). That caused distinct Telugu questions to return identical offline text disguised as answers.
   - The offline helper also contained hardcoded `"11:45 AM – 12:32 PM"` Abhijit Muhurtham timings rather than reading from the Panchangam engine.

5. **Insufficient conversational & Panchangam context**
   - Requests did not carry bounded multi-turn conversation history or structured calculated Panchangam fields in `system_instruction`.

## Live Provider Status

- **Note:** This build container has no live `GEMINI_API_KEY` or network access to verify `GET /v1beta/models` against the production Supabase project key.
- Therefore, `gemini-3.5-flash-lite` is configured as the **default** (`GEMINI_MODEL`), and live model availability verification against the configured project key remains tracked in `PENDING_VERIFICATION.md`.
