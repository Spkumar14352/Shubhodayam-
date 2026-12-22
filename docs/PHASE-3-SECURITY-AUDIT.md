# Shubhodayam — Phase 3 Security Audit (OWASP MASVS Checklist)

**Date:** 2026-12-22

## 1. Key Security Improvements Implemented
1. **Encrypted Session Storage (MASVS-STORAGE-1):** `SecureSessionStorage.kt` protects Supabase Auth `access_token` and `refresh_token` via Android Keystore AES-256-GCM (`AES/GCM/NoPadding`, non-exportable 256-bit key, API 24+). Legacy plaintext prefs are migrated once and wiped immediately.
2. **Cache-Hit Rate Limiting Fix (MASVS-AUTH / Backend DoS):** `ai-proxy/index.ts` now executes `ai_read` per-user and per-IP rate limits **before** checking/serving `ai_response_cache`. Daily `ai_upstream` quotas run only on cache misses.
3. **Database Least Privilege (Backend):** `20261221000000_phase3_security_hardening_and_reports.sql` enforces RLS plus explicit `REVOKE ALL` from `public, anon, authenticated` on `live_status_cache`, `cricket_cache`, `ai_response_cache`, `api_rate_limits`, `api_daily_quotas`, and `ai_content_reports`.
4. **No Static APK Secrets (MASVS-CRYPTO / MASVS-CODE):**
   - Verified `app/build/generated/source/buildConfig/release/com/example/BuildConfig.java`: `GEMINI_API_KEY=""`, `CRICKET_API_KEY=""`, `YOUTUBE_API_KEY=""`.
   - Verified `app/build/outputs/apk/debug/app-debug.apk` contains **0** `.jks`, `.keystore`, `.pem`, `.env`, or `service_role` entries.
   - No `x-app-client-token` static token anywhere in client or backend requests.
5. **Verified Live JWT Enforcement:** Unauthenticated probes against deployed `ai-proxy` and `cricket-proxy` returned `HTTP 401 UNAUTHORIZED_NO_AUTH_HEADER`.

## 2. OWASP MASVS Control Review
| Control | Status | Evidence / Notes |
| --- | --- | --- |
| MASVS-STORAGE-1 (Sensitive Data at Rest) | **PASS** | Keystore AES-256-GCM for session tokens; `backup_rules.xml` & `data_extraction_rules.xml` include only `shubhodaya_user_prefs.xml` (excludes session tokens & AI report queue) |
| MASVS-STORAGE-2 (Logs / Clipboard / Cache) | **PASS** | No tokens, keys, or user prompts logged; `AiReportService` & `SupabaseSessionProvider` log only HTTP codes / exception class names |
| MASVS-CRYPTO-1 (Strong Cryptography) | **PASS** | `AES/GCM/NoPadding`, 256-bit key, 128-bit GCM authentication tag, Keystore-managed key |
| MASVS-AUTH-1 (Per-User Authentication) | **PASS (Partial Backend Deploy)** | Gateway `verify_jwt = true` + in-function `db.auth.getUser(jwt)` confirmed live on `ai-proxy` & `cricket-proxy`; `live-status` pending deploy |
| MASVS-NETWORK-1 (TLS / Cleartext) | **PASS** | Repositories reject `http://` proxy URLs; `RadioRepository` filters cleartext streams; `network_security_config.xml` enforces HTTPS |
| MASVS-PLATFORM-1 (Component Export / WebView) | **PASS** | Only `MainActivity` exported; receivers/service/provider `exported="false"`; WebView sets `allowFileAccess = false`, `allowContentAccess = false`, `javaScriptCanOpenWindowsAutomatically = false`, restricts navigation to `http`/`https`, handles `onRenderProcessGone` |
| MASVS-CODE-2 (Third-Party Secrets) | **PASS** | Provider API keys (`GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY`) strictly server-side in Supabase secrets; stripped to `""` in release `BuildConfig` |
| MASVS-RESILIENCE-1 (App Integrity / Attestation) | **PARTIAL / READY** | Server-side optional Firebase App Check JWT verification (`verifyOptionalAppCheck`) exists in `_shared/security.ts`; mandatory enforcement intentionally **disabled** until Android client integrates Play Integrity / App Check tokens |

## 3. Firebase App Check Readiness Review
- **Current state:** Server verifies `x-firebase-appcheck` RS256 JWTs against `https://firebaseappcheck.googleapis.com/v1/jwks` **only when** `FIREBASE_PROJECT_NUMBER` is set in Supabase secrets.
- **Android client state:** Firebase App Check dependencies are commented out in `app/build.gradle.kts` to avoid APK bloat and unprovisioned failures.
- **Recommendation:** Do **not** set `FIREBASE_PROJECT_NUMBER` until Play Integrity / Firebase App Check is provisioned, SHA-256 release signing cert is registered, and the Android client attaches valid `x-firebase-appcheck` headers on proxy calls.

## 4. Residual Risks
- `SetJavaScriptEnabled` Lint warning on `NewsScreen.kt:674` (required by modern publisher news pages inside the in-app WebView; mitigated by disabling file/content access, blocking non-HTTP(S) schemes, and offering external browser fallback).
- `ai_content_reports` table & cleanup RPC require applying `20261221000000_phase3_security_hardening_and_reports.sql` and redeploying `ai-proxy` on Supabase before server-side report storage activates (until then, reports queue safely on-device).
- Release builds must supply production AdMob IDs and Supabase public URL/anon key via CI/environment secrets (never committed).
