# Shubhodayam — Phase 5A.1 Connected QA Test Report

**Build Target:** Debug APK (`app/build/outputs/apk/debug/app-debug.apk`)  
**Version:** `1.0.0-rc1` (`versionCode = 2`)  
**Base Commit:** `2f93a273d3eb6b51a98cb94d8866faddd6dcfd80`

---

## Executed Automated Verification

| Check | Result | Details |
|---|---|---|
| Android Debug APK Build (`:app:assembleDebug`) | **BUILD SUCCESSFUL** | `35,040,135 bytes` (`33.42 MiB`), `SHA-256: be15c92aefd9c50b8fc350d6dcd0dec41c76aeda81390c1c9584e812268a565b` |
| Android Unit & Robolectric Tests (`:app:testDebugUnitTest`) | **45 suites / 238 tests PASS** | `0 failures`, `0 errors`, `0 skipped` |
| Android Lint (`:app:lintDebug`) | **0 errors** | `128 warnings`, `1 hint` |
| Backend Contract & Behavioral Tests (`node --test supabase/tests/backend_contracts.test.mjs`) | **9 / 9 PASS** | `0 failures`, includes atomic deletion ordering simulation |
| Native `.so` Packaging | **PASS** | `8` `.so` entries, `0` compressed |

### New/Updated Tests in This Revision
- `supabase/tests/backend_contracts.test.mjs`: added `if (!dataDeleted)` gate ordering check, `supabase/config.toml` `verify_jwt = true` assertion for `delete-account`, and behavioral simulation verifying `auth.admin.deleteUser` is never called on cleanup failure.
- `app/src/test/java/com/example/phase5a1/Phase5A1SecurityAndDeletionTest.kt`: added `503 data_cleanup`, `207 auth_deletion`, `404 FUNCTION_NOT_DEPLOYED`, active-session `NOT_CONFIGURED`, and deferred `AdsManager` initialization assertions.
- `app/src/test/java/com/example/phase5a/Phase5ASplashAddendumTest.kt`: added overlay timing bounds (`1000–1500ms`), `OVERLAY_SAFETY_TIMEOUT_MS`, `themes.xml` `android:windowBackground`, required brand strings, `WindowInsets.safeDrawing`, `setOnExitAnimationListener`, and Home gating assertions.

---

## Pending / Not Executed Checks

- Live Supabase deployment (`supabase db push` / `supabase functions deploy live-status delete-account`) and live HTTP smoke tests — **PENDING**.
- AI Studio `compile_applet` connected build — **BLOCKED** until `SUPABASE_ANON_KEY` in the AI Studio Secrets panel is replaced with the public `anon` / `sb_publishable_*` key (currently holds a `service_role` JWT, which is intentionally rejected).
- Physical device / emulator QA screenshots & screen recordings (fresh install, cold/warm/offline launch, dark/light modes, API 24–36, reduced motion, notification permission timing) — **NOT EXECUTED / PENDING**.
