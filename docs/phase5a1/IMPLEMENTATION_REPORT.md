# Shubhodayam — Phase 5A.1 Implementation Report

**Phase:** 5A.1 — Connected QA, Backend Security & Production Readiness  
**Application ID:** `com.spk.shubhodaya`  
**Version:** `1.0.0-rc1` (`versionCode = 2`)  
**Accepted Base Commit:** `2f93a273d3eb6b51a98cb94d8866faddd6dcfd80`  
**Mandatory Backend:** Supabase project `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region, `https://vdumcpaxmdgjzmfxeplu.supabase.co`)  
**Official Website:** `https://shubhodayam.prodxstore.com`  
**Support Email:** `prodxstoresupport@gmail.com`

---

## Executive Summary

Phase 5A.1 hardens backend endpoint/key validation, adds a complete end-to-end **Account & Data Deletion** backend flow and in-app UI, integrates the already-hosted official legal/support URLs into Settings & About, defers the OS notification permission prompt away from launch/splash, updates CI to emit secret-free build metadata and distinct connected QA artifacts, and expands automated unit and backend contract test coverage.

All existing Phase 1–5A features, Temple Sunrise splash screen, Live TV fixes, bilingual Telugu/English translations, signing configurations (`signingConfigs` and `signingConfig` assignments in `app/build.gradle.kts`), and local user data storage remain preserved. Phase 5B has **not** been started and Google Play publishing was **not** executed.

---

## Completed Scope

### P0 — Backend Configuration & Key Validation Hardening
- **`app/src/main/java/com/example/data/repository/BackendConfigValidator.kt` (new):**
  - Enforces exact approved HTTPS origin `vdumcpaxmdgjzmfxeplu.supabase.co` on port `443`, rejecting HTTP, non-443 ports, credentials, queries, fragments, wrong hosts, and unexpected paths.
  - Validates exact Edge Function paths: `PATH_AI_PROXY`, `PATH_CRICKET_PROXY`, `PATH_LIVE_STATUS`, `PATH_DELETE_ACCOUNT`.
  - Adds `classifyClientKey()` / `validatePublicAnonKey()` accepting only `sb_publishable_*` keys or legacy `anon` JWTs while explicitly rejecting `sb_secret_*`, `service_role`/`admin` JWTs, `AIzaSy*`, `sk-*`, `ghp_*`, `AKIA*`, placeholders, and UUID-style values.
  - Adds `validateHttpsExternalUrl()`, `validateSupportEmail()`, and `createNoRedirectClient()` (`followRedirects(false)`, `followSslRedirects(false)`).
- **`app/build.gradle.kts`:**
  - Upgraded BuildConfig URL/key checks to use `java.net.URI` validation, `isRejectedSecretKey()`, `isValidPublicSupabaseKey()`, `cleanConfigValue()`, `uuidPlaceholderPattern`, and `resolveApprovedFunctionUrl()`.
  - Added `DELETE_ACCOUNT_URL`, `PRIVACY_POLICY_URL`, `TERMS_URL`, `SUPPORT_URL`, `DATA_DELETION_URL`, `SUPPORT_EMAIL`, and `CONNECTED_BACKEND_REQUIRED`.
  - Added new configuration keys and `REQUIRE_CONNECTED_BACKEND` to `secrets.ignoreList`.
  - Preserved `signingConfigs` and `signingConfig` assignments untouched.
- **Repository & Service Clients Updated:**
  - `SupabaseSessionProvider.kt`: uses `BackendConfigValidator`, redirect-disabled HTTP client, `hasStoredSession()`, `revokeAndClearSession()`, `defaultRevokeAndClearSession()`, and `defaultClearSession()`.
  - `LiveStatusRepository.kt`, `CricketRepository.kt`, `AiPanditService.kt`, `GreetingAiService.kt`, `InvitationAiService.kt`, `BabyNamesAiService.kt`, `AiReportService.kt`: all validate approved origin/path and use `BackendConfigValidator.createNoRedirectClient(...)`.

### P0 — Account & Data Deletion (Backend + Android UI)
- **`supabase/migrations/20261223000000_phase5a1_account_deletion.sql` (new):** idempotent backward-compatible migration adding anonymized `public.account_deletion_audit` (RLS enabled, `service_role` only, zero PII/user_id/IP) and `public.delete_user_account_data(p_user_id uuid)` (`SECURITY DEFINER`, executable by `service_role` only).
- **`supabase/functions/delete-account/index.ts` (new):** authenticates caller JWT, derives `userId` strictly from the verified token, rejects cross-user target IDs (`403`), requires `confirm === true`, rate-limits under `delete_account` scope, deletes app data via RPC (with scoped fallback), deletes the auth user (`404`/not-found treated as idempotent success), and returns `200`/`207` with `retentionNote`.
- **`app/src/main/java/com/example/data/repository/AccountDeletionRepository.kt` (new):** sends only `{"confirm":true}`, retries once on `401`, maps `207` to `PartialFailure`, maps `IOException` to `NETWORK_ERROR`, handles offline/unconfigured states safely, and exposes `clearAllLocalData(context)`.

### P1 — Official Legal/Support Links, Launch Permission UX & CI
- **`app/src/main/java/com/example/screens/PrivacyAndDataDialogs.kt` (new) & `MoreSubScreens.kt`:**
  - Added `OfficialLegalLinks`, `PrivacyAndDataCard` (`More > Settings > Privacy & Data`), and `DeleteAccountAndDataDialog` (bilingual notice, required confirmation checkbox, optional local-data wipe checkbox, standalone **Clear Local Data Only** action, loading/error/partial-failure/retry states).
  - Wired **Open Online** in Privacy Policy dialog and Support/Email links in About dialog.
- **`app/src/main/java/com/example/MainActivity.kt`:**
  - Removed automatic `requestNotificationPermissionIfNeeded()` from `onCreate()` so OS permission dialogs never obscure the Temple Sunrise splash screen. Contextual permission prompts remain on reminder toggles and onboarding completion.
- **`.github/workflows/android.yml` & `.env.example`:**
  - Added `DELETE_ACCOUNT_URL`, `PRIVACY_POLICY_URL`, `TERMS_URL`, `SUPPORT_URL`, `DATA_DELETION_URL`, and `SUPPORT_EMAIL` propagation.
  - Emits secret-free `build-manifest.json` and uploads connected QA APKs under `shubhodaya-connected-qa-apk`.

---

## Automated Verification Summary

| Check | Result | Notes |
|---|---|---|
| Backend Contract Tests (`node --test supabase/tests/backend_contracts.test.mjs`) | **8 / 8 PASS** | Includes `delete-account` & migration contracts |
| Android Unit & Robolectric Tests (`:app:testDebugUnitTest`) | **45 suites / 235 tests PASS** | `0 failures`, `0 errors`, `0 skipped` |
| Android Lint (`:app:lintDebug`) | **0 errors** | `127 warnings`, `1 hint` |
| Debug APK Build (`:app:assembleDebug`) | **BUILD SUCCESSFUL** | `33,586,192 bytes` (`32.03 MiB`), `SHA-256: ef34d48c...` |
| Native `.so` & Manifest Inspection | **PASS** | `8` uncompressed `.so` entries, `1` Activity (`.MainActivity`), `0` disallowed permissions |
| Live Supabase Deployment & Smoke Tests | **PENDING** | No `supabase` CLI or live credentials in container |
| Physical Device QA | **NOT EXECUTED** | No device/emulator/ADB available in container |
