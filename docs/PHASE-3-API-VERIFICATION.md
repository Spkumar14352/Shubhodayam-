# Shubhodayam — Phase 3 API Verification Report

**Date:** 2026-12-22  
**Supabase Project:** `shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai, Free plan)

## 1. Live Read-Only Probes Executed
Unauthenticated `POST` requests were sent with empty JSON `{}` (no API keys or user tokens used; zero upstream Gemini/Cricket/YouTube quota consumed):

| Endpoint | HTTP Status | Response Summary | Verification Status |
| --- | --- | --- | --- |
| `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy` | **401** | `{"code":"UNAUTHORIZED_NO_AUTH_HEADER","message":"Missing authorization header"}` | **PASS** (Deployed, JWT verification active) |
| `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/cricket-proxy` | **401** | `{"code":"UNAUTHORIZED_NO_AUTH_HEADER","message":"Missing authorization header"}` | **PASS** (Deployed, JWT verification active) |
| `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status` | **404** | `{"code":"NOT_FOUND","message":"Requested function was not found"}` | **BLOCKED** (Not yet deployed remotely) |

## 2. Authenticated Live Upstream API Verification
| Integration | Status | Reason |
| --- | --- | --- |
| Gemini via `ai-proxy` (live response, cache hit/miss, 429) | **NOT EXECUTED** | Requires valid user session JWT + owner confirmation & backend `GEMINI_API_KEY` secret |
| `ai-proxy` `task: "report"` persistence | **NOT EXECUTED** | Requires applying `20261221000000_phase3_security_hardening_and_reports.sql` and redeploying updated `ai-proxy` |
| CricketData.org via `cricket-proxy` (live match JSON) | **NOT EXECUTED** | Requires valid user session JWT & backend `CRICKET_API_KEY` secret |
| YouTube Data API via `live-status` | **BLOCKED** | `live-status` function returned HTTP 404 (not deployed) and requires backend `YOUTUBE_API_KEY` |
| RSS News via `rss2json` | **PASS (Mocked Unit/Robolectric)** / **NOT EXECUTED (Live)** | Unit tests verify parsing, URL sanitization, deduplication, 429 fallback; live publisher feeds require device/network QA |
| Radio Browser API | **PASS (Mocked Unit/Robolectric)** / **NOT EXECUTED (Live)** | Unit tests verify HTTPS filtering and safe fallbacks; live audio streaming requires device QA |

## 3. Channel ID Synchronization Check
- `app/src/main/java/com/example/data/model/Channel.kt`: **11** configured YouTube channel IDs.
- `supabase/functions/live-status/index.ts` `CHANNEL_IDS`: **11** channel IDs.
- **Result:** Exact ordered match (`True`).
- Four channels (`dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, `maa_gold`) currently have empty `youtubeChannelId` values and fall back gracefully.

## 4. Required Backend Secrets (Supabase Dashboard / CLI — Never in APK)
- `GEMINI_API_KEY`
- `CRICKET_API_KEY`
- `YOUTUBE_API_KEY`
- Optional rate/quota tuning: `AI_RATE_LIMIT_USER_PER_MIN`, `AI_RATE_LIMIT_IP_PER_MIN`, `AI_DAILY_USER_LIMIT`, `AI_DAILY_GLOBAL_LIMIT`, `CRICKET_DAILY_UPSTREAM_LIMIT`, `YOUTUBE_DAILY_UPSTREAM_LIMIT`, `AI_REPORT_DAILY_USER_LIMIT`.
- Optional future attestation (do NOT set until client sends tokens): `FIREBASE_PROJECT_NUMBER`.

## 5. Exact Deployment Commands for Project Owner
```bash
# 1. Link project (one-time)
supabase login
supabase link --project-ref vdumcpaxmdgjzmfxeplu

# 2. Apply Phase 3 idempotent migration (RLS grants, cleanup RPC, ai_content_reports)
supabase db push

# 3. Verify secrets exist (set any missing secrets)
supabase secrets list
# supabase secrets set YOUTUBE_API_KEY="<your-key>"

# 4. Deploy updated hardened functions and pending live-status
supabase functions deploy ai-proxy --no-verify-jwt=false
supabase functions deploy cricket-proxy --no-verify-jwt=false
supabase functions deploy live-status --no-verify-jwt=false
```
