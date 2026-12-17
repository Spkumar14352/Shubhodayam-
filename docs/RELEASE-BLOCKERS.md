# Shubhodayam — Remaining Production Release Blockers

The following items are required before submitting a production release APK/AAB to Google Play Store. None of these items were fabricated or bypassed in Phase 2.

---

## 1. Core Library Desugaring (`minSdk = 24` + `java.time.*`) — CRITICAL
- **Finding:** `:app:lintDebug` reports **554 `[NewApi]` errors** caused by pre-existing `java.time.*` API calls (`LocalDate`, `LocalTime`, `ZonedDateTime`, `ZoneId`, `Duration`) running under `minSdk = 24` without `coreLibraryDesugaring`.
- **Impact:** On Android 7.0 / 7.1 (`API 24–25`) devices, invoking un-desugared `java.time.*` classes throws `NoClassDefFoundError` at runtime.
- **Why not added here:** The build container is offline (`com.android.tools:desugar_jdk_libs` is not cached in `/opt/gradle`).
- **Required Fix (in connected CI / Android Studio):**
  1. Enable `compileOptions { isCoreLibraryDesugaringEnabled = true }` in `app/build.gradle.kts`.
  2. Add `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")` to `dependencies`.
  3. Re-run `./gradlew :app:lintDebug` to verify **0 errors**.

---

## 2. Production AdMob Credentials & Play Console Disclosures
- **Missing Secrets:** `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, and `ADMOB_NATIVE_UNIT_ID` are not yet set to real production IDs. Until configured, release builds safely keep AdMob disabled (`ADMOB_RELEASE_APP_CONFIGURED = false`).
- **Required Actions:**
  1. Provision real AdMob App ID and Ad Unit IDs in AdMob Console and set them in AI Studio Secrets / CI `.env`.
  2. Configure GDPR/UMP consent message in AdMob Privacy & Messaging for the `com.spk.shubhodaya` app.
  3. Publish `app-ads.txt` on the app's developer website.
  4. Complete the Google Play Data Safety & Advertising ID (`AD_ID`) declarations.

---

## 3. Server-Side Proxying for Third-Party API Keys
- **Current State:** `GEMINI_API_KEY` and `CRICKET_API_KEY` (and optional `YOUTUBE_API_KEY` when `LIVE_STATUS_URL` is unset) are injected via `BuildConfig` at build time.
- **Risk:** Client-embedded keys in APK/AAB `BuildConfig` can be extracted via static decompilation.
- **Recommended Fix:**
  - Set `LIVE_STATUS_URL` to the deployed HTTPS Supabase Edge Function (`live-status`) and leave `YOUTUBE_API_KEY` blank in release builds.
  - Proxy Gemini calls (Baby Names, Greetings, Shubhalekha) through Firebase AI Logic + App Check or a backend Edge Function, and proxy CricAPI behind a server cache.

---

## 4. Release Signing Keystore & Signed Bundle Verification
- **Missing Secrets:** Upload keystore (`KEYSTORE_PATH` / `my-upload-key.jks`), `STORE_PASSWORD`, and `KEY_PASSWORD` are not available in this container.
- **Required Action:** Run `./gradlew :app:bundleRelease` in a secure CI/local environment with upload keystore secrets to verify ProGuard/R8, signing, and Play Asset Delivery before uploading to Play Console.

---

## 5. Git Repository Sync & Pull Request Workflow
- **Blocked in Container:** Workspace lacks `.git` metadata, so branch `release/phase-2-pending-functionality` could not be checked out, committed, pushed, or opened as a PR automatically.
- **Required Action:** Commit changes to branch `release/phase-2-pending-functionality` from your local clone of `https://github.com/Spkumar14352/Shubhodayam-` and open the Pull Request targeting `main` (triggering `.github/workflows/android.yml`).

---

## 6. Device / Emulator End-to-End QA
- Container has no Android Emulator or ADB. Before release, manually test on Android 7.0 (`API 24`), Android 12 (`API 31`), and Android 14–16 (`API 34–36`):
  - AdMob test banner rendering, UMP consent dialog, Privacy Options re-entry, and zero audio interruption during FM radio playback.
  - Home-screen widget placement, multi-instance rendering, manual refresh tap, `DEST_PANCHANG` launch, and midnight/timezone rollover.
  - Scheduled notifications (`DailyMorning`, `RahuKalam`, `FestivalEve`, `Eclipse`) after reboot and deep-link navigation.
  - Live FM radio audio focus, Live TV YouTube playback/offline fallback, News offline vs cached badges & WebView isolation, and Cricket rate-limit/retry flows.
