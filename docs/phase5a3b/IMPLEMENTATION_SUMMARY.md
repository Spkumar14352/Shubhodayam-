# Phase 5A.3-B — AI Vedic Pandit Recovery Implementation Summary

**App:** Shubhodayam (`com.spk.shubhodaya`, `1.0.0-rc1`, `versionCode = 2`)  
**Supabase Project:** `https://vdumcpaxmdgjzmfxeplu.supabase.co` (ref `vdumcpaxmdgjzmfxeplu`)  
**Scope:** AI Vedic Pandit recovery & conversational intelligence only. Phase 5A.3-A Live TV recovery and all other features were preserved untouched.

## What Was Fixed

1. **Configurable Gemini backend (`supabase/functions/ai-proxy/pandit.ts` & `index.ts`)**
   - Replaced the hardcoded deprecated `gemini-2.5-flash` endpoint with env-configurable `GEMINI_API_VERSION` (default `v1beta`), `GEMINI_MODEL` (default `gemini-3.5-flash-lite`), optional `GEMINI_FALLBACK_MODEL` (only attempted on HTTP `404`), `AI_PANDIT_MAX_OUTPUT_TOKENS` (default `512`, clamped `128..1024`), and `GEMINI_TIMEOUT_MS` (default `18000`).
   - Added sanitized upstream error extraction (`extractGeminiErrorInfo`) and response headers (`X-AI-Model`, `X-Upstream-Error-Reason`) without ever logging API keys, prompts, or auth tokens.
   - Separated system instructions (`system_instruction.parts`) from untrusted multi-turn `contents` (`user` / `model` roles only) and added `extractGenerateContentModels` helper for operator `GET /v1beta/models` checks.
   - Preserved `baby_names`, `greeting`, `invitation`, `report` (idempotent `clientReportId`, `42703`/`PGRST204` fallback, `23505` dedupe), JWT verification, `ai_read` rate limit before cache, `ai_upstream` daily quota guard, and zero caching of personal `pandit` Q&A.

2. **Honest offline handling & live Panchangam context (`PanditPanchangContext.kt`, `AiPanditService.kt`)**
   - Removed all hardcoded daily timings (such as `"11:45 AM – 12:32 PM"`), unsupported weekly horoscope claims, and the repetitive generic Telugu catch-all paragraph.
   - Introduced `PanditResponseSource` (`AI`, `VERIFIED_OFFLINE_INFO`, `SERVICE_UNAVAILABLE`) while preserving `AiPanditResult.OfflineFallback` for existing test/caller compatibility.
   - Built privacy-safe `PanchangPromptContext` from live calculated `PanchangData` + `City` + `Language` (default `Asia/Kolkata`), omitting GPS `latitude`/`longitude` and duplicate alias fields (`durmuhurtham`, `amritKalam`).
   - Returned `SERVICE_UNAVAILABLE` with clear bilingual copy and Retry when an unmatched question cannot be answered by Gemini.

3. **Multi-turn conversation & ViewModel safety (`MainViewModel.kt`)**
   - Enriched `AiPanditMessage` with `sourceKind`, `replyToQuestion`, `contextLabel`, `modelUsed`, and `errorCode`.
   - Added `clearAiPanditConversation()`, `cancelAiPanditRequest()`, `retryAiPanditMessage(messageId)`, and `regenerateAiPanditMessage(messageId)`.
   - Prevented duplicate sends while `isPanditThinking == true`, and restricted outgoing history strictly to `user` and genuine `PanditResponseSource.AI` turns (never sending welcome/offline/unavailable bubbles).
   - Added 1x HTTP `401` token-refresh retry (`authRefreshProvider`) and strict `CancellationException` propagation.

4. **Chat UI & bilingual localization (`AiPanditChatUi.kt`, `MoreSubScreens.kt`, `MoreScreen.kt`, `MainActivity.kt`, `Translations.kt`)**
   - Preserved `AiPanditSubScreen` signature with defaults while delegating to `AiPanditChatContent`.
   - Added Clear/New chat confirmation dialog, active Panchangam context strip (`date • city • TZ`), cultural disclaimer, 6 bilingual suggested prompts, 3 distinct source badges (`AI Response`, `Verified Offline Info`, `AI Service Unavailable`), `SelectionContainer`, per-message Copy/Share/Retry/Regenerate/Report (`48.dp` min height), auto-scroll, `imePadding()`, Stop/Cancel while thinking, disabled Send while thinking/blank, and zero ads.
   - Added Telugu & English `pandit_*` localization keys (and removed duplicate `cancel` entries).

5. **Automated tests & CI**
   - Added `supabase/tests/ai_proxy_pandit.test.mjs` (8/8 PASS) and extended `supabase/tests/backend_contracts.test.mjs` (9/9 PASS).
   - Added `app/src/test/java/com/example/Phase5A3BAiPanditRecoveryTest.kt` (6/6 PASS).
   - Updated `.github/workflows/android.yml` to execute `live_status_discovery.test.mjs` and `ai_proxy_pandit.test.mjs` alongside `backend_contracts.test.mjs`.

## Preserved Modules

- Phase 5A.3-A Live TV (`supabase/functions/live-status/`, `LiveStatusRepository`, `LiveTvViewModel`, `LiveTvPlayer`, `LiveTvScreen`, `Channel.kt`).
- `cricket-proxy`, `delete-account`, Temple Discovery, Pilgrimage Planner, Splash Screen, Greeting Card sharing, AdMob, Privacy/Terms/Support pages, and package ID `com.spk.shubhodaya`.
