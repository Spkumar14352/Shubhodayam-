# Shubhodayam — Release Blockers Register (Updated Phase 3)

**Date:** 2026-12-22

| Blocker ID | Category | Severity | Description | Required Owner Action |
| --- | --- | --- | --- | --- |
| RB-01 | Release Signing | **CRITICAL** | Production upload keystore (`my-upload-key.jks`) and passwords (`STORE_PASSWORD`, `KEY_PASSWORD`) absent in container; `:app:bundleRelease` cannot run | Build signed AAB locally or in protected GitHub Actions environment with upload signing secrets |
| RB-02 | Production Env | **CRITICAL** | `.env` absent in container so release `BuildConfig` has empty `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `*_PROXY_URL`, and `ADMOB_*` prod IDs | Supply production AdMob IDs and public Supabase URL/anon/proxy URLs in release CI secrets (never commit `.env` or private keys) |
| RB-03 | Backend Deploy | **HIGH** | `supabase/functions/live-status` returns **HTTP 404** live; updated `ai-proxy`, `cricket-proxy`, and Phase 3 migration (`20261221000000_phase3_security_hardening_and_reports.sql`) not yet pushed/deployed | Run `supabase db push`, verify `GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY` secrets, and deploy `ai-proxy`, `cricket-proxy`, `live-status` |
| RB-04 | Remote CI | **HIGH** | `.git` absent in container; fixed `.github/workflows/android.yml` has not been pushed or executed on GitHub Actions | Push branch `release/phase-3-hardening`, open PR against `main`, confirm green CI run |
| RB-05 | Physical Device QA | **HIGH** | No Android emulator, ADB, or physical device in container | Run manual QA checklist on API 24/25 + modern Android device (Radio background playback, Live TV, WorkManager reminders, WebView, TalkBack, dark mode, AdMob consent) |
| RB-06 | Live API Smoke Test | **MEDIUM** | Authenticated Gemini, Cricket, YouTube, and `ai_content_reports` live round-trips not executed | Execute post-deploy smoke tests with a valid Supabase Auth session JWT |
| RB-07 | Play Store Assets | **MEDIUM** | Public HTTPS Privacy Policy URL, real support email, `app-ads.txt`, Data Safety confirmation, IARC rating, and store listing assets required | Publish privacy policy webpage, verify `app-ads.txt`, complete Play Console declarations |
| RB-08 | Live TV Channel IDs | **LOW** | 4 channels (`dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, `maa_gold`) lack verified official YouTube channel IDs | Populate verified IDs in both `Channel.kt` and `supabase/functions/live-status/index.ts`, then redeploy `live-status` |
| RB-09 | App Check (Future) | **LOW** | Server supports optional `x-firebase-appcheck` JWT verification, but Android client does not generate tokens yet | Keep `FIREBASE_PROJECT_NUMBER` unset until Play Integrity / Firebase App Check is integrated into the Android client |
| RB-10 | R8 / Minification | **LOW** | `isMinifyEnabled = false` on release build | Enable R8 + resource shrinking only after adding/verifying keep rules and testing release APK/AAB on device |
