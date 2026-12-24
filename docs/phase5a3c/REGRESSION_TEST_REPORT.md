# Phase 5A.3-C — Regression Test Report

**Environment:** Cloud Linux build container (JVM, Node.js, Gradle). **No Android emulator, ADB, physical GPS, Supabase CLI, or live API keys** are present in this environment.

## Executed Automated Verification

### 1. Static Hygiene & Backend Contract Tests (Node.js)
Command:
```bash
node --test .github/scripts/check_static_hygiene.test.mjs && node .github/scripts/check_static_hygiene.mjs && node --test supabase/tests/backend_contracts.test.mjs && node --test supabase/tests/live_status_discovery.test.mjs && node --test supabase/tests/ai_proxy_pandit.test.mjs
```
Results:
- `.github/scripts/check_static_hygiene.test.mjs`: **7/7 passed** (includes `ACCESS_BACKGROUND_LOCATION` rejection & `ACCESS_COARSE_LOCATION`/`ACCESS_FINE_LOCATION` allowlist assertions)
- `.github/scripts/check_static_hygiene.mjs`: **0 findings**
- `supabase/tests/backend_contracts.test.mjs`: **9/9 passed**
- `supabase/tests/live_status_discovery.test.mjs`: **12/12 passed**
- `supabase/tests/ai_proxy_pandit.test.mjs`: **8/8 passed**

### 2. Android Unit Tests (`:app:testDebugUnitTest`)
Command: `./gradlew :app:testDebugUnitTest --no-daemon`  
Result: **BUILD SUCCESSFUL** — **49 suites, 272 tests, 0 failures, 0 errors, 0 skipped**.

Key suites verified:
- `com.example.Phase5A3CLocationIntelligenceTest`: **9/9 passed** (deterministic fake `LocationProvider`, public city coordinates, zero personal GPS)
- `com.example.Phase5A3BAiPanditRecoveryTest`: **6/6 passed**
- `com.example.phase4d.Phase4DGisDistanceTest`: **3/3 passed**
- `com.example.phase4d.Phase4DTempleAndPlannerRepoTest`: **2/2 passed**
- `com.example.phase4d.Phase4DTempleCatalogTest`: **3/3 passed**

### 3. Debug APK Build (`:app:assembleDebug`)
Command: `./gradlew :app:assembleDebug --no-daemon`  
Result: **BUILD SUCCESSFUL**
- Output: `app/build/outputs/apk/debug/app-debug.apk`
- Size: `44,881,569` bytes (`42.80 MiB`)
- SHA-256: `87f4cde9b16910a4c8b295725ff6bc740a0e6c1a315dec4c82bdb608296ebe3b`
- Uncompressed native libraries (`.so`): `8/8` (`ZIP_STORED`)

### 4. Android Lint (`:app:lintDebug`)
Command: `./gradlew :app:lintDebug --no-daemon`  
Result: **BUILD SUCCESSFUL** — **0 errors, 0 fatal, 130 warnings, 1 hint** (`app/build/reports/lint-results-debug.xml`).

## Important Honesty Note
- `Phase5A3CLocationIntelligenceTest` validates GIS math, state transitions, permissions logic, and privacy invariants using a **mock `LocationProvider`**. It does **not** verify live GPS hardware reception, OS permission dialogs, or real Google Maps app handoff.
- The AI Studio `compile_applet` wrapper remains blocked at `app/build.gradle.kts:199` because `SUPABASE_ANON_KEY` in the **AI Studio Secrets panel** currently holds a privileged `service_role` JWT. This guard was intentionally **not** weakened or bypassed.
