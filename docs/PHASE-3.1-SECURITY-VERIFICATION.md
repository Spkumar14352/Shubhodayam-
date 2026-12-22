# Phase 3.1 Security & Compliance Verification

**Execution Date:** 2026-12-22

## 1. Compiled Debug APK & DEX Secret Scan
- **Artifact:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `32,134,809` bytes (`30.65 MiB`)
- **SHA-256:** `43097fb092ef19d89dd9b35e906e688ea6a66a46bd41d17fc19e74bf48f3ba1b`
- **DEX files scanned:** `16` (plus `AndroidManifest.xml`)
- **Forbidden packaged entries** (`.jks`, `.keystore`, `.pem`, `.p12`, `.env`): **`0` found**
- **Secret regex hits** (`AIza...`, `sk-...`, `service_role`, `x-app-client-token`, private key headers): **`0` found**

## 2. BuildConfig Secret & AdMob Isolation Verification
- **Debug (`app/build/generated/source/buildConfig/debug/com/example/BuildConfig.java`):**
  - `APPLICATION_ID = "com.spk.shubhodaya"`, `VERSION_CODE = 1`, `VERSION_NAME = "1.0"`, `DEBUG = true`
  - Uses exclusively official Google test AdMob IDs (`~3347511713`, `/9214589741`, `/1033173712`, `/2247696110`)
  - `ADMOB_RELEASE_APP_CONFIGURED = false`
  - All provider & Supabase fields blank in unconfigured container build (`""`)
- **Release (`app/build/generated/source/buildConfig/release/com/example/BuildConfig.java`):**
  - `APPLICATION_ID = "com.spk.shubhodaya"`, `VERSION_CODE = 1`, `VERSION_NAME = "1.0"`, `DEBUG = false`
  - `GEMINI_API_KEY = ""`, `CRICKET_API_KEY = ""`, `YOUTUBE_API_KEY = ""` (hard-enforced blank in `app/build.gradle.kts`)

## 3. Data-at-Rest & Backup Protection
- Supabase session tokens encrypted with Android Keystore AES-256-GCM (`SecureSessionStorage.kt`).
- Queued AI content reports encrypted with Android Keystore AES-256-GCM (`AiReportService.kt`, key alias `shubhodaya_ai_reports_v1`). Fail-closed: never writes plaintext if encryption fails; scrubs `excerpt`/`note` upon confirmed HTTP 2xx server acceptance.
- `backup_rules.xml` and `data_extraction_rules.xml` strictly `<include>` only `shubhodaya_user_prefs.xml`; session tokens, AI report queue, caches, and scheduler prefs remain excluded from cloud backup and device-to-device transfer.

## 4. Android Lint Verification
- **`:app:lintDebug`:** `0` errors, `111` warnings, `3` hints (down from `123` warnings in Phase 3)
- **`:app:lintRelease`:** `0` errors, `111` warnings, `3` hints
- Breakdown: `UseKtx` (46), `GradleDependency` (31), `NewerVersionAvailable` (10), `ModifierParameter` (9), `IconLauncherShape` (5), `HardcodedText` (4 — `"—"` placeholders in `widget_panchang.xml`), `AutoboxingStateCreation` (3 hints), `AndroidGradlePluginVersion` (2), `IconLocation` (2), `OldTargetApi` (1 — `targetSdk 36` vs `compileSdk 36.1`), `SetJavaScriptEnabled` (1 — reviewed in `NewsScreen.kt:674`, guarded by HTTPS sanitization).

## 5. AdMob, Privacy & Play Policy
- UMP consent flow, privacy options entry, interstitial cooldown, radio-playback interstitial guard, ad failure handling, and AI content reporting remain intact.
- Bilingual `privacy_policy_body` discloses AdMob, Supabase, Gemini, CricketData, YouTube, Keystore encryption, and AI reporting.
- Play Console Data Safety form and hosted privacy policy URL must be completed by the owner before store submission.
