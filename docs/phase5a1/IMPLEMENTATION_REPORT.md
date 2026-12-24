# Shubhodayam — Phase 5A.1 Implementation Report (Backend Blocker + Splash Visibility Fix)

**Phase:** 5A.1 — Connected QA, Backend Security, Atomic Account Deletion & Temple Sunrise Splash Fix  
**Application ID:** `com.spk.shubhodaya`  
**Version:** `1.0.0-rc1` (`versionCode = 2`)  
**Accepted Base Commit:** `2f93a273d3eb6b51a98cb94d8866faddd6dcfd80`  
**Mandatory Backend:** Supabase project `Shubhodayam` (`vdumcpaxmdgjzmfxeplu`, Mumbai region, `https://vdumcpaxmdgjzmfxeplu.supabase.co`)  
**Official Website:** `https://shubhodayam.prodxstore.com`  
**Support Email:** `prodxstoresupport@gmail.com`

---

## Summary of Fixes Completed in This Revision

### 1. Account Deletion Security Correction (`supabase/functions/delete-account/index.ts`, `supabase/config.toml`, Android Client)
- **Strict Cleanup-Before-Auth Gate:** `delete-account` now **never** calls `ctx.db.auth.admin.deleteUser(ctx.userId)` unless required server-side data cleanup succeeds (`dataDeleted === true`).
- **Retryable Failure Contracts:**
  - If `delete_user_account_data` RPC returns a non-missing error, or fallback cleanup fails (when RPC is not yet installed, guarded by `isMissingRpcError`), the function aborts immediately with HTTP **`503`** (`dataDeleted: false`, `authAccountDeleted: false`, `partialFailure: true`, `retryable: true`, `stage: "data_cleanup"`, `Retry-After: 30`), keeping the user's Auth account active for safe retry.
  - If `auth.admin.deleteUser(ctx.userId)` fails after confirmed data cleanup, the function returns HTTP **`207`** (`dataDeleted: true`, `authAccountDeleted: false`, `partialFailure: true`, `retryable: true`, `stage: "auth_deletion"`).
  - HTTP `404` / not-found from `deleteUser` remains idempotent success (`200`).
- **Strict Identity & Config Hardening:** Validates `ctx.userId` against `UUID_REGEX`, enforces `confirm === true`, rejects cross-user targets (`403`), rate-limits under `delete_account`, and explicitly enables gateway JWT verification in `supabase/config.toml` (`[functions.delete-account] verify_jwt = true`).
- **Android Client Handling (`AccountDeletionRepository.kt` & `PrivacyAndDataDialogs.kt`):**
  - Added `Error.Reason.FUNCTION_NOT_DEPLOYED` (HTTP `404`, matching current `NOT_FOUND` response when undeployed).
  - Parses `stage` and `retryable` from `207` and `503` responses as `PartialFailure`.
  - Clears local session tokens **only** after confirmed `Success`; preserves active session tokens on `503`, `207`, `404`, `429`, `403`, `401`, network errors, and active-session `NOT_CONFIGURED`.
  - Replaced deprecated `Icons.Default.HelpOutline` with `Icons.AutoMirrored.Filled.HelpOutline`.

### 2. Premium Temple Sunrise Splash Screen Visibility Fix (`themes.xml`, `TempleSunriseSplash.kt`, `MainActivity.kt`)
- **Fixed Premature System Splash Exit & White Flash:** Added `android:windowBackground="@color/splash_teal_deep"` to `Theme.Shubhodaya.Splash` (API 24–30), held the AndroidX system splash until Compose renders frame 1 (`onFirstFrameDrawn`, bounded by `1000ms`), and installed `setOnExitAnimationListener { it.remove() }` for a seamless single-splash handoff.
- **Prevented Premature Home & Ad/Consent Interference:**
  - Gated `HomeScreen` / `OnboardingScreen` composition behind `!showBrandSplashOverlay` so Home never appears underneath or steals startup frame budget.
  - Deferred `AdsManager.initializeAndRequestConsent(this)` until **after** `showBrandSplashOverlay` completes.
  - Kept `requestNotificationPermissionIfNeeded()` out of `onCreate()`.
- **Frame-1 Visibility & Safe Insets:** Starts logo/title visibly on frame 1 (`logoAlpha` `0.55f → 1f`, `textAlpha` `0.60f → 1f`), runs a `1250ms` branded presentation (inside `1.0–1.5s` target) with a `1850ms` bounded safety timeout, matches dark teal system bars during splash via `LaunchedEffect`, and wraps layout with `WindowInsets.safeDrawing`.
- **Skipped Appropriately:** Warm resumes, config changes, notification deep links, and reduced motion bypass overlay animation cleanly.

### 3. Configuration Note (AI Studio Secrets Panel)
- Build-time `app/build.gradle.kts` strictly rejects any secret/`service_role` JWT in `SUPABASE_ANON_KEY` on connected and release/bundle builds. The AI Studio Secrets panel currently holds a `service_role` JWT for `SUPABASE_ANON_KEY` (not stored in the repo), which must be replaced by the owner with the public `anon` or `sb_publishable_*` key from Supabase Project Settings → API.

### 4. P0 Greeting Card Image Sharing Fix & App-Wide Sharing Audit (`FIX-SHARE-001`)
- **Root Cause Confirmed:** `GreetingCardGenerator.saveBitmapToCache` wrote cards to `context.cacheDir/greetings/`, whereas `app/src/main/res/xml/file_paths.xml` only exposed `cacheDir/images/`. `FileProvider.getUriForFile(...)` threw `IllegalArgumentException`, showing `"షేర్ చేయడం విఫలమైంది"`.
- **FileProvider & Storage Hardening (`file_paths.xml`, `GreetingCardGenerator.kt`):**
  - Preserved `<cache-path name="shared_images" path="images/" />`.
  - Added narrowly scoped `<cache-path name="shared_greetings" path="greetings/" />` and `<files-path name="saved_greetings" path="greetings/" />` (zero root/full-dir exposure, zero broad storage permissions).
  - Permanent `My Creations` now save to app-private `context.filesDir/greetings/`; legacy missing/expired cache files fail gracefully with bilingual Telugu/English messages.
  - Added PNG `compress(...)` verification, file existence and non-zero size checks, canonical path containment checks, `contentResolver.openInputStream` URI readability verification, `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` on both `ACTION_SEND` and `ACTION_CHOOSER`, non-Activity `FLAG_ACTIVITY_NEW_TASK`, orphaned MediaStore cleanup on gallery failure, and sanitized logging.
- **UI Thread & Duplicate Export Fix (`GreetingEditorScreen.kt`, `GreetingsScreen.kt`):**
  - Eliminated duplicate bitmap/file export on **Share** — saves once to `filesDir/greetings/` via `saveBitmapToSavedCreations` and shares via `shareGreetingFile`.
  - Moved photo decoding (with downsampling), card preview rendering (`Dispatchers.Default`), gallery/file saves (`Dispatchers.IO`), and thumbnail decoding (`Dispatchers.IO`) off the main thread.
  - Wrapped `My Creations` sharing in `try/catch` using `GreetingCardGenerator.shareGreetingFile(...)`.
- **Package ID Correction:** Replaced obsolete `com.aistudio.shubhodaya` (`DailyQuote.kt`) and `com.aistudio.shubhodaya.daily` (`GreetingsScreen.kt`) Play Store URLs with `com.spk.shubhodaya`. Zero `com.aistudio` references remain in `app/src/main/`.
- **App-Wide Sharing Audit (12 Areas):**
  - Hardened with `ClipData` URI grants, non-Activity flags, file validation, compression/MediaStore cleanup, and/or off-main-thread export: Greeting Cards, Christmas Cards, Festival Cards, Birthday & Anniversary Cards, Shubhalekha Invitations (`InvitationExport.kt`), Panchangam Cards (`PanchangSharePreviewBottomSheet.kt`, `PanchangShareCardGenerator.kt`), and Calendar `.ics` export (`CalendarExport.kt`).
  - Baby Names Cards, Numerology Cards, and Info Cards inherit corrected `AppConfig.PLAY_STORE_URL` (`com.spk.shubhodaya`).
  - Preserved existing `text/plain` sharing flows: Horoscope (`MoreSubScreens.kt`), Temple Information (`TempleIntentsHelper.kt`), Pilgrimage/Festivals/Poojas/Devotional/Radio/Tools/News (`MainActivity.kt`).
- **Regression Tests:** Added `GreetingSharingRegressionTest.kt` (11 Robolectric tests covering `file_paths.xml`, manifest authority & permissions, `FileProvider` resolution across all 3 directories, rejection of unauthorized/missing/zero-byte files, `ClipData`/flags/Play URL, Christmas card rendering with photo in Telugu & English, bilingual errors, and source-level guards).

### 5. GitHub CI Static Secret Hygiene False Positive Fix (`.github/scripts/check_static_hygiene.mjs`, `.github/workflows/android.yml`)
- Replaced naive `grep` (which falsely flagged harmless `service_role` validation/role-name references in `BackendConfigValidator.kt` lines 108, 123, 137) with a structured, non-leaking Node credential scanner.
- Scans all files in `app/src/main/` and `supabase/functions/` with zero exclusions; decodes JWT payloads to catch real privileged roles (`service_role`, `admin`, `supabase_admin`), detects `sb_secret_*`, Google/OpenAI/Stripe/GitHub/AWS keys, PEM private keys, client-only `SUPABASE_SERVICE_ROLE` references, hardcoded credential assignments, and disallowed manifest permissions without printing matched secret values.
- Added 7 unit/CLI regression tests in `.github/scripts/check_static_hygiene.test.mjs`, executed directly inside `.github/workflows/android.yml`.
- Updated `app/build.gradle.kts` `envOrProperty(...)` to use `providers.environmentVariable(name)` so updated environment values are never shadowed by cached Gradle daemon JVMs.

---

## Automated Verification Results

| Check | Result | Details |
|---|---|---|
| Static Hygiene Scanner Tests (`node --test .github/scripts/check_static_hygiene.test.mjs`) | **7 / 7 PASS** | Harmless checks allowed; synthetic privileged JWTs/keys caught without echoing values |
| Repository Static Hygiene Scan (`node .github/scripts/check_static_hygiene.mjs`) | **0 findings** | Full scan including `BackendConfigValidator.kt` |
| Backend Contract Tests (`node --test supabase/tests/backend_contracts.test.mjs`) | **9 / 9 PASS** | Includes atomic ordering & behavioral simulation |
| Android Unit & Robolectric Tests (`:app:testDebugUnitTest`) | **46 suites / 249 tests PASS** | `0 failures`, `0 errors`, `0 skipped` (includes 11 new sharing tests) |
| Android Lint (`:app:lintDebug`) | **0 errors** | `128 warnings`, `1 hint` |
| Debug APK (`:app:assembleDebug`) | **BUILD SUCCESSFUL** | `35,045,511 bytes` (`33.42 MiB`), `SHA-256: 75b301b06a30e71023a511447ed4397e4535d165b5560680626a3496b70c615c`, `8` uncompressed `.so` |
| Connected Build via AI Studio (`compile_applet`) | **BLOCKED (External Secret)** | Container env still injects a `role=service_role` JWT for `SUPABASE_ANON_KEY` (intentionally rejected at `app/build.gradle.kts:199`) |
| Live Supabase Deployment (`delete-account`, `live-status`, migration) | **PENDING** | `supabase` CLI not installed & no deploy env vars in container |
| Physical Device QA (Splash, WhatsApp/Telegram/Gmail Sharesheet, Save to Gallery) | **NOT EXECUTED** | No device/emulator/ADB available in container |
