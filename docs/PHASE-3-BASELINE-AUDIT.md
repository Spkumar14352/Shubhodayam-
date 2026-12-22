# Shubhodayam — Phase 3 Baseline Audit

**Date:** 2026-12-22  
**Application ID:** `com.spk.shubhodaya` (`namespace = "com.example"`)  
**SDK Levels:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`  
**Version:** `versionCode = 1`, `versionName = "1.0"`  
**Repository:** `https://github.com/Spkumar14352/Shubhodayam-` (reviewed `main` commit `11a345c3493ce00afb76f9a3715fee3b7c2f8df7`)

## 1. Environment & Tooling State
- **Git workspace metadata:** `.git` directory is absent inside this cloud build container (`git` binary exists at `/usr/bin/git`, cannot create branches/PRs remotely from container).
- **Gradle Wrapper:** `gradlew`, `gradlew.bat`, and Gradle `9.3.1` configured.
- **AGP / Kotlin:** AGP `9.1.1`, `kotlin = 2.2.10` (built-in Kotlin support), core library desugaring enabled (`com.android.tools:desugar_jdk_libs:2.1.5`).
- **Backend CLIs:** `deno` and `supabase` CLIs are **not installed** in this container (`node` is available).
- **Android Emulator / ADB / Physical Device:** Not available in this execution environment.
- **Signing / Secrets:** No `.env` file and no production upload keystore (`my-upload-key.jks` / `STORE_PASSWORD` / `KEY_PASSWORD`) present in container.

## 2. Remote CI Baseline (`50306455509`)
- Job `155173356502` ran `Set up JDK 25` and `Set up JDK 21` successfully, then **failed at `Set up Android SDK`**.
- **Root cause found in `.github/workflows/android.yml`:** `packages` was passed as a YAML multiline block scalar (`|`) with newlines to `android-actions/setup-android@v4`. Fix applied in Phase 3: single space-separated string (`"platform-tools platforms;android-36.1 build-tools;36.0.0"`), diagnostic environment logging, and `if-no-files-found: warn` on artifact upload.
- Because `Set up Android SDK` failed, remote `assembleDebug`, `testDebugUnitTest`, and `lintDebug` were skipped on run `50306455509`.

## 3. Remote Supabase Baseline (Live Read-Only Check)
Project: `shubhodayam` (`vdumcpaxmdgjzmfxeplu`, region Mumbai, Free plan).
Unauthenticated `POST` probes executed during Phase 3 (zero upstream provider quota consumed):
- `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy` -> **HTTP 401** (`UNAUTHORIZED_NO_AUTH_HEADER`) — confirmed deployed with JWT verification.
- `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/cricket-proxy` -> **HTTP 401** (`UNAUTHORIZED_NO_AUTH_HEADER`) — confirmed deployed with JWT verification.
- `https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/live-status` -> **HTTP 404** (`NOT_FOUND`) — confirmed **not yet deployed**.

## 4. Historical vs. Phase 3 Local Baseline
| Metric | Prior Phase 2 Baseline | Phase 3 Verified Local |
| --- | --- | --- |
| Unit & Robolectric Suites | 20 suites | **21 suites** |
| Unit & Robolectric Tests | 127 passed | **135 passed, 0 failed, 0 skipped** |
| `:app:lintDebug` | 0 errors, 115 warnings, 3 hints | **0 errors, 123 warnings, 3 hints** |
| `:app:lintRelease` | Not reported | **0 errors, 123 warnings, 3 hints** |
| Debug APK | Verified | **33,149,961 B (31.61 MiB)** |

## 5. Key Defects & Gaps Discovered During Audit
1. **BUG-01 (High — Security):** `supabase/functions/ai-proxy/index.ts` checked `ai_response_cache` and returned `200 HIT` **before** enforcing per-user/per-IP minute rate limits (unlimited cached reads possible).
2. **BUG-02 (High — Security):** `SupabaseSessionProvider.kt` stored Supabase Auth `access_token` and `refresh_token` in plaintext `SharedPreferences("shubhodaya_supabase_session")`.
3. **BUG-03 (High — Privacy/Compliance):** `Translations.kt` lacked the `privacy_policy_body` key referenced in `MoreSubScreens.kt:2483`, causing the Privacy Policy dialog to render the literal string `"privacy_policy_body"`.
4. **BUG-04 (Medium — Functional):** Clicking a live news headline on the Home Dashboard (`HomeScreen.kt:1103`) switched to the News tab instead of opening the selected article. Clicking a fallback sample headline updated `readingNewsItem`, which was never rendered in `MainActivity.kt`.
5. **BUG-05 (Medium — Compliance):** AI features (`AiPanditSubScreen`, `BabyNamesScreen`, `ShubhalekhaScreen`) lacked an in-app AI response reporting workflow, and `AiPanditSubScreen` did not label offline curated fallback responses separately from live AI responses.
6. **BUG-06 (Medium — CI):** `.github/workflows/android.yml` multiline `packages` scalar broke `android-actions/setup-android@v4`.
7. **BUG-07 (Low — Accessibility):** Bookmark `IconButton` on `HomeScreen.kt` `NewsHeadlineCard` was constrained to `40.dp` (< `48.dp` minimum touch target).
8. **BUG-08 (Low — Data Quality):** `NewsRepository.kt` did not deduplicate articles sharing the same normalized link/guid/title across RSS feeds.
9. **BUG-09 (Low — Accuracy):** `Translations.kt` `device_storage_notice` claimed zero data transmission despite optional Supabase Auth, Gemini, Cricket, YouTube, RSS, Radio, and AdMob network calls.
10. **BUG-10 (Low — Cleanup):** `cricket-proxy` and `live-status` double-counted minute rate-limit counters on cache misses; `consume_rate_limit` had a redundant CASE branch; no cleanup RPC existed for expired cache/rate-limit/quota rows.
11. **Known `TODO` markers preserved (non-blocking):** `NewsFeed.kt` (`verify feeds`), `Channel.kt` (4 channels missing official YouTube channel IDs: DD Yadagiri, Hindu Dharmam TV, Gemini Comedy, Star Maa Gold), `InvitationStore.kt` (`Play Billing` deferred — no fake purchases introduced).
