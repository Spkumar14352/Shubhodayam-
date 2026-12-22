# Release Blockers — Shubhodayam RC1 (Phase 3.1)

**Updated:** 2026-12-22
**Accepted Baseline:** `df0203558f3166f87761b739ccd1a196c661fda7`

## Resolved Since Phase 3
- **`live-status` 404 deployment gap:** **RESOLVED** — Live probes confirm `ai-proxy`, `cricket-proxy`, and `live-status` all return HTTP `401` on missing auth and invalid JWTs.
- **GitHub Actions SDK setup failure:** **RESOLVED** — Remote CI run `51022590872` on `df02035` completed with `success`.
- **AI report queue encryption, idempotency & WorkManager sync (client):** **RESOLVED** in Phase 3.1 source (Keystore AES-256-GCM, UUID v4 `clientReportId`, `PENDING`/`SUBMITTED`/`FAILED`, retention pruning, WorkManager retry).
- **Rate-limit stale-cache inconsistency (source):** **RESOLVED** in Phase 3.1 source (`cricket-proxy` and `live-status` return HTTP `429` before cache/stale lookups).
- **Deprecated `LocalClipboardManager` & actionable lint warnings:** **RESOLVED** (`123` → `111` warnings, `0` errors, `0` Kotlin warnings).

## Remaining Release Blockers (Must Clear Before Google Play Submission)

| # | Blocker | Severity | Owner Action |
|---|---------|----------|--------------|
| 1 | **Production signing credentials unavailable** | **CRITICAL** | Supply existing `my-upload-key.jks` + `STORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` via secure CI secrets or local release environment and run `:app:bundleRelease`. Do **not** replace an existing Play upload key. |
| 2 | **Release `.env` & production AdMob/Supabase config missing in container** | **CRITICAL** | Configure `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `AI_PROXY_URL`, `CRICKET_PROXY_URL`, `LIVE_STATUS_URL`, and production `ADMOB_*` IDs in release build secrets. Verify no provider keys (`GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY`) enter release builds. |
| 3 | **Live authenticated backend tests blocked** | **HIGH** | Execute anonymous Supabase Auth + authenticated `ai-proxy`, `cricket-proxy`, `live-status`, report insert/dedup, and HTTP `429` tests once `SUPABASE_ANON_KEY` is configured. |
| 4 | **Phase 3.1 Edge Function updates & optional migration not yet deployed** | **HIGH** | Deploy updated `ai-proxy`, `cricket-proxy`, and `live-status`. Optionally apply `supabase/migrations/20261222000000_phase3_1_report_idempotency_and_maintenance.sql` and schedule `cleanup_expired_backend_records` via `pg_cron`. |
| 5 | **Physical device / emulator QA not executed** | **HIGH** | Execute `docs/PHASE-3.1-DEVICE-QA.md` checklist across API 24/31/33/34/35/36 devices, including AdMob UMP consent, background audio, notifications, widget, offline/online, and 2027 Panchangam spot-checks. |
| 6 | **Git push & CI re-run for Phase 3.1 local edits** | **MEDIUM** | Push Phase 3.1 source changes (container has no `.git`), open PR against `main`, and verify GitHub Actions passes including `node --test supabase/tests/backend_contracts.test.mjs`. |
| 7 | **Google Play Console metadata & compliance assets** | **HIGH** | Host public privacy policy URL matching `Translations.kt`, complete Data Safety form, content rating, target audience, screenshots, and feature graphic. |
| 8 | **4 Live TV channels missing YouTube channel IDs** | **LOW** | Add verified official IDs for `dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, and `maa_gold` (or remove unused entries before launch). |
| 9 | **Optional R8/shrinking & Firebase App Check** | **LOW** | Evaluate `isMinifyEnabled = true` on a signed test build and optionally add Play Integrity App Check attestation + set `FIREBASE_PROJECT_NUMBER` on Supabase secrets. |
