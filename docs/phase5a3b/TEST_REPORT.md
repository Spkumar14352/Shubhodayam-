# Phase 5A.3-B — Verification & Test Report

> **Important Honesty Note:** All Node and Android tests below ran against **local deterministic mocks and Robolectric** inside this build container. No live Gemini API key, Supabase CLI deployment, or physical Android device was available here. Live Gemini connectivity verification is tracked separately in `PENDING_VERIFICATION.md`.

## Automated Test & Check Results

| Check | Command | Result |
|---|---|---|
| AI Proxy Pandit unit tests (real `pandit.ts` in Node `v22.24.0`) | `node --test supabase/tests/ai_proxy_pandit.test.mjs` | **8/8 PASS** |
| Live TV discovery regression tests | `node --test supabase/tests/live_status_discovery.test.mjs` | **12/12 PASS** |
| Backend contract tests | `node --test supabase/tests/backend_contracts.test.mjs` | **9/9 PASS** |
| Static hygiene regression tests | `node --test .github/scripts/check_static_hygiene.test.mjs` | **7/7 PASS** |
| Static manifest & secret hygiene scan | `node .github/scripts/check_static_hygiene.mjs` | **0 findings** |
| Android Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **48 suites / 263 tests / 0 failures / 0 errors / 0 skipped** |
| Phase 5A.3-B Android test suite | `com.example.Phase5A3BAiPanditRecoveryTest` | **6/6 PASS** |
| Repository hardening regression | `com.example.data.RepositoryHardeningTest` | **9/9 PASS** |
| Bilingual UI regression | `com.example.ui.BilingualUiRegressionTest` | **5/5 PASS** |
| Debug APK build | `./gradlew :app:assembleDebug --no-daemon` | **BUILD SUCCESSFUL** (39s) |
| Android Lint (Debug) | `./gradlew :app:lintDebug --no-daemon` | **0 errors, 129 warnings, 1 hint** |

## Debug APK Verification Metrics

- **Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `35,213,775` bytes (`33.58 MiB`)
- **SHA-256:** `656cc82abac9aa1796130f1f2a48c1c12120b9c90c280aa8272107a3a7727e32`
- **Uncompressed `.so` libraries:** `8/8` (`ZIP_STORED`)

## Minor Compiler Deprecation Noted (Non-Blocking)

- `app/src/main/java/com/example/screens/AiPanditChatUi.kt:99`: `LocalClipboardManager` is deprecated in favor of `LocalClipboard`. Left unchanged to avoid unnecessary churn after verification; zero errors.

## Coverage Highlights

- **Backend (`ai_proxy_pandit.test.mjs`):** configurable model/API version, `extractGenerateContentModels`, privileged role rejection & turn/char bounds, GPS stripping, prompt-injection isolation, `thought: true` filtering, `SAFETY`/`PROHIBITED_CONTENT`/empty/malformed rejection, sanitized error extraction, 404 without fallback (no retry), 404 with explicit fallback (1 retry), 429 (no fallback), timeout (`504`), malformed JSON (`502`).
- **Android (`Phase5A3BAiPanditRecoveryTest.kt`):** GPS & duplicate-alias exclusion in `PanchangPromptContext`, distinct Telugu/English/Roman-Telugu/mixed offline behavior, removal of hardcoded `"11:45 AM – 12:32 PM"` timings, unmatched questions returning `SERVICE_UNAVAILABLE`, multi-turn history & privileged role stripping in `ai-proxy` payload, HTTP `404 model_not_found`, `429`, `SocketTimeoutException` (`timeout`), malformed JSON, 1x HTTP `401` refresh recovery, permanent `401`, release suppression of direct API keys, and prompt injection isolation.
