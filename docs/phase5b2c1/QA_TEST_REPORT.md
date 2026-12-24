# Phase 5B.2-C.1 QA & Regression Verification Report

## Executed Checks & Exact Results

| Check | Command / Tool | Result | Details |
|---|---|---|---|
| Android Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** | **54 suites, 311 tests, 0 failures, 0 errors, 0 skipped** (302 baseline + 9 new C.1 closure tests) |
| Debug APK Build | `./gradlew :app:assembleDebug --no-daemon` | **PASS** | `app/build/outputs/apk/debug/app-debug.apk` — **44,881,687 bytes**, SHA-256 `412e23d49e10a8d83008cae36f0a6e9ad57570fbd1c37c44fdad7f5974d70a53` |
| Android Lint (Debug) | `./gradlew :app:lintDebug --no-daemon` | **PASS** | **0 errors, 135 warnings, 2 hints** (`lint-results-debug.xml`) |
| Static Secret & Permission Hygiene | `node .github/scripts/check_static_hygiene.mjs` | **PASS** | **0 findings** |
| Backend / AI Proxy / Live-Status / Hygiene Tests | `node --test supabase/tests/backend_contracts.test.mjs supabase/tests/live_status_discovery.test.mjs supabase/tests/ai_proxy_pandit.test.mjs .github/scripts/check_static_hygiene.test.mjs` | **PASS** | **36 / 36 PASS**, 0 failed, 0 skipped |
| Robolectric SDK Prefetch Verify | `ROBOLECTRIC_OFFLINE_VERIFY_ONLY=1 bash .github/scripts/prefetch_robolectric_sdks.sh` | **PASS** | 4/4 SDK sets (8/8 `.pom` & `.jar` files) SHA-512 verified |
| AI Studio Applet Build | `compile_applet` | **PASS** | Build succeeded |

## New Phase 5B.2-C.1 Test Suite (`Phase5B2C1ClosureTest.kt`)

9 tests covering:
- Keystore recovery: unconfirmed refusal, confirmed alias reset + key recreation + roundtrip + restart persistence, partial alias-delete failure + guarded `retryLoad()`, key recreation failure with zero plaintext fallback, `SharedPreferences.commit()` failure rollback preservation.
- Uncertainty analysis: Pisces→Aries Moon wraparound & mid-latitude Lagna transition detection/bisection (`<= 15 s`), `APPROXIMATE` non-definite labeling, polar (`89.95°N`) `UNAVAILABLE`, DST spring-forward (`23 h`) and fall-back (`25 h`) `UNKNOWN` civil-date spans.
- Independent accuracy: 6 JPL DE441 airless sunrise geometric Lagna checks (Singapore, Ongole, Hyderabad, London, Sydney, Tromsø), 15 JPL DE441 lunar osculating node (`OM`) checks (1950–2030), IAU 1976 vs 2006 vs Spica PM table (1950–2050).
- Birthplace provenance: all 47 entries carry Wikidata CC0 Q-IDs, URLs, verification date, WGS-84 convention, license info, and honest statuses (45 verified, 2 discrepancy-flagged, 0 unverified).

## One Updated Baseline Test

- `Phase5B2CHardeningTest.birthplaceCatalog_removesUnsubstantiated2To5KmClaim_andKeepsProvenance`: Updated version assertion from exact `startsWith("1.1.0")` to `startsWith("1.1.") || startsWith("1.2.")` to reflect catalog bump `1.2.0-ap-ts-in`.
