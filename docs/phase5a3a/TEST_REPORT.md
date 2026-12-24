# Phase 5A.3-A Verification & Test Report

All results below reflect commands actually executed in this container. Physical device playback, emulator playback, and live deployed Supabase/YouTube API calls were **NOT** executed and are explicitly listed in `PENDING_VERIFICATION.md`.

## Automated Test Suites

| Command | Result | Details |
|---|---|---|
| `node --test supabase/tests/live_status_discovery.test.mjs` | **PASS** | 12/12 tests passed (executes real `discovery.ts`) |
| `node --test supabase/tests/backend_contracts.test.mjs` | **PASS** | 9/9 tests passed |
| `node --test .github/scripts/check_static_hygiene.test.mjs` | **PASS** | 7/7 tests passed |
| `node .github/scripts/check_static_hygiene.mjs` | **PASS** | 0 findings |
| `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS (with 1 transient retry)** | 47 suites / 257 tests passing: 46 suites (250 tests) passed on full run; `BabyNamesTest` (7 tests) hit a transient Maven download error for `android-all-instrumented:14-robolectric-10818077-i7` and passed 7/7 on immediate re-run (`--tests com.example.BabyNamesTest`, BUILD SUCCESSFUL in 23s) |
| `./gradlew :app:lintDebug --no-daemon` | **PASS** | 0 errors, 129 warnings, 1 hint |
| `./gradlew :app:assembleDebug --no-daemon` | **PASS** | BUILD SUCCESSFUL in 2m 36s |

## Live TV Unit Test Suites Breakdown (35/35 PASS)
- `com.example.LiveStatusTest` — **10/10 PASS**
- `com.example.LiveTvViewModelTest` — **7/7 PASS**
- `com.example.Phase5A3ALiveTvRecoveryTest` — **8/8 PASS**
- `com.example.phase5a.Phase5ALiveTvAddendumTest` — **10/10 PASS**

## Coverage Verification Matrix
| Required Scenario | Backend Test (`live_status_discovery.test.mjs`) | Android Test (`Phase5A3ALiveTvRecoveryTest.kt` / existing) |
|---|---|---|
| Active public broadcast | PASS | PASS |
| Ended broadcast (`actualEndTime`) | PASS | PASS |
| Offline channel | PASS | PASS |
| Missing / invalid channel ID | PASS | PASS |
| Scheduled (`upcoming`) broadcast | PASS | PASS |
| Private / unlisted broadcast | PASS | PASS |
| Stale cache never labeled LIVE | Contract + `index.ts` verified | PASS |
| Embedding restrictions (`embeddable: false` + 101/150/152/153) | PASS | PASS |
| HTTP 400 (`API_KEY_INVALID` short-circuit & `playlistNotFound`) | PASS | PASS |
| HTTP 403 (`quotaExceeded` short-circuit) | PASS | PASS |
| HTTP 429 (`rateLimitExceeded` short-circuit) | PASS | PASS |
| Network timeout | PASS | PASS |
| Empty response | PASS | PASS |
| Live Now filtering & Favorites/Search | N/A | PASS |
| External playback fallback links | N/A | PASS |

## Debug APK Artifact
- **Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `33,339,037` bytes (`31.79 MiB`)
- **SHA-256:** `f8d0ff379d58880b3b7fa4bd4470be1aa25d72784f29917312057a79d7e41d60`
- **Native `.so` Libraries:** `8` total, `8` uncompressed
