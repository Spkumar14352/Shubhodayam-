# Phase 6A — QA & Test Report

## Automated Checks Executed (Container)
| Check | Command | Status | Exact Result |
|---|---|---|---|
| Static Hygiene & Permissions Scan | `node .github/scripts/check_static_hygiene.mjs` | **PASS** | 0 findings |
| Backend & Hygiene Node Tests (incl. `ai_proxy_personalized.test.mjs`) | `node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs supabase/tests/ai_proxy_personalized.test.mjs .github/scripts/check_static_hygiene.test.mjs` | **PASS** | **44 passed, 0 failed, 0 skipped** |
| Android Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** | **58 suites, 367 tests, 0 failures, 0 errors, 0 skipped** |
| Debug APK Assembly | `./gradlew :app:assembleDebug --no-daemon` + `compile_applet` | **PASS** | `app/build/outputs/apk/debug/app-debug.apk` — `34,931,067` bytes (`33.31 MiB`), SHA-256 `0db16d0f97c6ed822c72c8c236129d05fa4121df162d086ea52744b54b7cb3ed` |
| Android Lint (Debug) | `./gradlew :app:lintDebug --no-daemon` | **PASS** | **0 errors, 141 warnings, 2 hints** |
| Binary 16 KB & ELF Alignment Check | Python `zipfile` + ELF64 `PT_LOAD` parser on `app-debug.apk` | **PASS** | `8/8` uncompressed `.so`, all zip offsets `mod 16384 == 0`, all 64-bit `PT_LOAD` `p_align == 16384` |
| Platform Applet Compile | `compile_applet` | **PASS** | Build succeeded |

## Not Executed in Container
| Check | Reason |
|---|---|
| Signed Release AAB (`:app:bundleRelease`) | **BLOCKED** — No upload keystore (`UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or production AdMob IDs present |
| Signed Release APK (`:app:assembleRelease`) & Release Lint (`:app:lintRelease`) | **BLOCKED** — Same signing/config prerequisites |
| Connected QA APK (`REQUIRE_CONNECTED_BACKEND=true`) | **BLOCKED** — `SUPABASE_ANON_KEY` not configured in container |
| Live Supabase Endpoint & Gemini Smoke Tests | **NOT EXECUTED** — `ai-proxy` not deployed |
| Physical Device / Emulator UAT & Screenshots | **NOT EXECUTED** — No ADB/emulator in container |
| Remote GitHub Actions CI Run | **NOT EXECUTED** — Container workspace is not a `.git` repo (`PyYAML` also unavailable for offline YAML parsing) |

## Feature Regression Audit Coverage (Static / Unit Verified)
- Startup & splash lifecycle (`StartupCoordinator`, `MainActivity` defers AdMob & notifications until after splash)
- Panchangam, Telugu Calendar, Festival Calendar, Muhurthams, Pooja Vidhanam, Vrathams, Devotional library/audio
- Temple directory (24 entries, caution flags on unverified pins, foreground-only GPS + manual city picker), Pilgrimage Planner
- Horoscope, Kundali, Dasha/Antardasha (sampled-estimate disclosures), Planetary Transits, Marriage Compatibility (partial Rashi-only + complete modes)
- General & Personalized AI Pandit (`5b3-astro-ctx-v1`, consent-gated, zero-PII, report redaction)
- Live TV (11 enabled verified YouTube IDs synced with `live-status`; 4 blank IDs disabled), Radio (HTTPS-only), News (HTTPS publisher links), Cricket (`cricket-proxy`)
- Greeting cards & Shubhalekha (zero-permission `PickVisualMedia`, Sharesheet, gallery save, Phase 6A thumbnail `inSampleSize` downsampling)
- Daily calculators, Family profiles, WorkManager reminders, Settings, EN/TE translations, Privacy/Legal links, Account deletion (`delete-account` cleanup-before-Auth gate)
