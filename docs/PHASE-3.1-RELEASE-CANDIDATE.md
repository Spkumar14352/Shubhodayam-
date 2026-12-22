# Phase 3.1 Release Candidate RC1 Summary

**Date:** 2026-12-22
**Verdict:** **`RC1 ENGINEERING COMPLETE — RELEASE APPROVAL PENDING`**

## Release Configuration Snapshot
| Field | Value | Verified Source |
|-------|-------|-----------------|
| `applicationId` | `com.spk.shubhodaya` | `app/build.gradle.kts`, `BuildConfig.java` |
| `namespace` | `com.example` | `app/build.gradle.kts` |
| `versionCode` | `1` | `app/build.gradle.kts`, `BuildConfig.java` |
| `versionName` | `1.0` | `app/build.gradle.kts`, `BuildConfig.java` |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `36` / `36.1` | `app/build.gradle.kts` |
| `isMinifyEnabled` (release) | `false` | `app/build.gradle.kts` |
| `signingConfig` (release) | `signingConfigs.getByName("release")` | Preserved untouched (`my-upload-key.jks` absent in container) |
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | `32,134,809` bytes (`30.65 MiB`), SHA-256 `43097fb092ef19d89dd9b35e906e688ea6a66a46bd41d17fc19e74bf48f3ba1b` |
| Signed Release AAB (`:app:bundleRelease`) | **NOT BUILT** | Production upload keystore & passwords unavailable in container (no replacement key created) |

## Verification Gate Summary
- **Debug Build:** PASS (`0` Kotlin warnings)
- **Release Kotlin Compile (via `:app:lintRelease`):** PASS (`0` Kotlin warnings)
- **Unit & Robolectric Tests:** PASS (`22` suites, `140 / 140` passed)
- **Backend Contract Tests:** PASS (`6 / 6` passed)
- **Android Lint (Debug & Release):** PASS (`0` errors, `111` warnings, `3` hints)
- **DEX / APK Secret Scan:** PASS (`0` secret hits, `0` forbidden packaged files across 16 DEX files)
- **Live Unauth / Invalid-JWT Probes:** PASS (`401` on all 3 deployed Edge Functions)
- **Live Authenticated Backend Tests:** BLOCKED (missing `SUPABASE_ANON_KEY` in container)
- **Real Device / Emulator QA:** PENDING (no emulator/ADB in container)
- **Signed Release AAB:** BLOCKED (no production keystore/credentials in container)

## R8 / Shrinking Evaluation
Release builds currently have `isMinifyEnabled = false`. Before public Google Play launch, enable R8 minification & resource shrinking in a dedicated verification branch once a signed test build can be exercised on-device (keeping rules for AdMob, UMP, Media3, YouTube player, Moshi/Retrofit, and `kotlinx`/desugaring verified end-to-end).

## Required Owner Actions Before Play Submission
1. Push Phase 3.1 changes to branch `release/phase-3.1-rc1` (or PR to `main`) and verify GitHub Actions passes including the new backend contract test step.
2. Deploy updated `supabase/functions/ai-proxy`, `cricket-proxy`, and `live-status`, and optionally apply `supabase/migrations/20261222000000_phase3_1_report_idempotency_and_maintenance.sql` (and enable `pg_cron` cleanup if desired).
3. Provide `.env` with `SUPABASE_URL`, `SUPABASE_ANON_KEY`, proxy URLs, and production `ADMOB_*` IDs (never commit `.env`), then execute live authenticated tests.
4. Provide production upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) in CI secrets or local release build environment and generate signed `:app:bundleRelease` AAB.
5. Complete physical device QA matrix (`docs/PHASE-3.1-DEVICE-QA.md`).
6. Complete Play Console Data Safety, hosted privacy policy URL, content rating, store graphics, and remaining 4 optional YouTube channel IDs (`dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, `maa_gold`).
