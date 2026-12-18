# Shubhodayam — Phase 2 Implementation Summary

**Application ID:** `com.spk.shubhodaya`  
**Namespace:** `com.example`  
**SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `versionCode = 1`, `versionName = "1.0"`  
**UI System:** Temple Teal (`#0F5E59`) & Gold (`#D4A537`) Material Design 3 Jetpack Compose

---

## 1. Workstream Implementation Overview

### P2-A — Production Foundation, Desugaring & CI System
- **Gradle Wrapper & Build Config:** Restored official `gradlew` and `gradlew.bat` via `./gradlew wrapper --gradle-version 9.3.1` (`gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`) and JVM toolchain (`gradle/gradle-daemon-jvm.properties`).
- **Core Library Desugaring (`app/build.gradle.kts`, `gradle/libs.versions.toml`):** Enabled `isCoreLibraryDesugaringEnabled = true` and added `com.android.tools:desugar_jdk_libs:2.1.5` while preserving `minSdk = 24` and `targetSdk = 36`, resolving all `554 [NewApi]` `java.time.*` lint errors cleanly without suppressions.
- **Environment-First Secrets & Release Stripping (`app/build.gradle.kts`, `.env.example`):** Added `ignoreList` entries for AdMob and API fields so `buildTypes.release` preserves configured production AdMob IDs while unconditionally stripping private third-party keys (`GEMINI_API_KEY = ""`, `CRICKET_API_KEY = ""`, `YOUTUBE_API_KEY = ""`), and `buildTypes.debug` exclusively uses official Google test AdMob IDs.
- **CI Workflow (`.github/workflows/android.yml`):** Inspected failed runs `50099683814` and `50229163117` (`setup-android@v3` SDK setup / Node 20 failure) and upgraded to `actions/checkout@v6`, `actions/setup-java@v5` (JDK 21 + 25), `android-actions/setup-android@v4` (`platforms;android-36.1`, `build-tools;36.0.0`, `accept-android-sdk-licenses: true`), `gradle/actions/setup-gradle@v5`, and `actions/upload-artifact@v6` (with `--stacktrace` on assemble, unit tests, and lintDebug).
- **Network & Backup Policies (`app/src/main/res/xml/`):**
  - `network_security_config.xml`: Enforces `cleartextTrafficPermitted="false"` app-wide.
  - `backup_rules.xml` & `data_extraction_rules.xml`: Include only `shubhodaya_user_prefs.xml` so transient caches and scheduler markers stay device-local.

### P2-B — Google AdMob & UMP Consent Integration
- **`app/src/main/java/com/example/ads/AdMobConfig.kt`:** Removed `resolveDebugUnit()`; `resolve(isDebugBuild = true, ...)` unconditionally returns **only** the official Google test App ID (`ca-app-pub-3940256099942544~3347511713`), Adaptive Banner (`ca-app-pub-3940256099942544/9214589741`), Interstitial (`1033173712`), and Native (`2247696110`) IDs, ignoring any configured production IDs in debug. Release builds preserve configured production IDs and disable ads (`canRequestAds = false`) if missing or set to test IDs.
- **`app/src/main/java/com/example/ads/AdsManager.kt`:** Coordinates UMP consent (`ConsentInformation`, `loadAndShowConsentFormIfRequired`, `showPrivacyOptionsForm`), initializes `MobileAds` on `Dispatchers.IO` only when consented, handles `loadNativeAd(...)` with non-blocking callbacks, and applies interstitial frequency limits (`>= 3` minutes cooldown, `>= 4` navigation returns, and **`!isRadioPlaying`**).
- **`app/src/main/java/com/example/ads/AdComponents.kt`:** `ShubhodayaAdaptiveBannerAd` placed cleanly at scrollable bottom areas in `HomeScreen` and `MoreScreen`, collapsing to `0.dp` when unconsented or failed.
- **Settings Privacy Control (`MoreSubScreens.kt`):** Surfaces **Ad Consent & Privacy Options** (`setting_ad_privacy_btn`) when UMP marks `privacyOptionsRequired = true`.

### P2-C — Panchangam Home-Screen Widget
- **Integrated into `/app` (`app/src/main/java/com/example/widget/`):**
  - `WidgetUpdater.kt`: Persists today + `tomorrow` JSON blocks (`date`, `dateDisplay`, `lang`, `cityId`, `cityName`, `vaaram`, `tithi`, `tithiEnds`, `nakshatra`, `nakshatraEnds`, `sunrise`, `sunset`, `rahuKalam`, `festival`) in `CapacitorStorage`.
  - `PanchangWidgetProvider.kt`: Registered in `AndroidManifest.xml`; supports Telugu/English, city-specific timings, offline recomputation via `AstronomyEngine` if cached data is missing/stale or prefs change, multi-instance updates, manual refresh (`ACTION_WIDGET_REFRESH`), and tap deep-link (`DEST_PANCHANG`).
  - `WidgetRefreshWorker.kt`: Schedules midnight `OneTimeWorkRequest` chaining plus a 6-hour backup periodic worker only while widgets are placed.
  - Integrated XML/drawables (`widget_panchang.xml`, `panchang_widget_info.xml`, `widget_bg.xml`, `ic_widget_refresh.xml`).

### P2-D — Complete Notification System
- **Morning Reminder (`DailyMorningReminderWorker.kt`):** Added same-day duplicate prevention (`KEY_LAST_POSTED_MORNING_DATE`).
- **Rahu Kalam & Festival Reminders (`RahuKalamReminderWorker.kt`, `FestivalReminderWorker.kt`):** WorkManager schedulers calculating city-specific Rahu Kalam (`-15m`) and 18:30 Festival Eve alerts with per-day dedup and clean cancellation.
- **Eclipse Alerts & Deep Links (`LocalNotificationScheduler.kt`, `EclipseReminders.kt`):** Added `DEST_GRAHANAM`, `FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP`, and `onlyIfTomorrowMajor`.
- **Boot/Time Recovery (`BootAndTimeChangeReceiver.kt`):** Re-synchronizes all WorkManager jobs, eclipse alarms, and placed widgets on `BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `DATE_CHANGED`, and `MY_PACKAGE_REPLACED`.
- **Least-Privilege Manifest (`AndroidManifest.xml`):** Removed unused `CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and cleartext allowance; gates `POST_NOTIFICATIONS` contextually after onboarding and in Settings.

### P2-E & P2-F — External Service & Backend Proxy Hardening
- **Backend Edge Function Proxies (`supabase/`):**
  - `supabase/config.toml` enables gateway JWT verification (`verify_jwt = true`) on `live-status`, `cricket-proxy`, and `ai-proxy`.
  - `supabase/functions/_shared/security.ts` verifies real per-user Supabase Auth JWTs via `supabase.auth.getUser(jwt)`, supports optional RS256 Firebase App Check / Play Integrity attestation (`FIREBASE_PROJECT_NUMBER`), enforces atomic rate limits & daily user/global quota caps via PL/pgSQL RPCs (`20261218000000_proxy_cache_and_rate_limits.sql`), and scrubs upstream error details. Static APK tokens are **not** used.
  - `ai-proxy` validates request schemas, caches deterministic non-PII tasks (`baby_names`, `greeting`) in `ai_response_cache`, and protects Gemini quota (`GEMINI_API_KEY` server-only). `cricket-proxy` (`CRICKET_API_KEY` server-only) and `live-status` (`YOUTUBE_API_KEY` server-only) enforce shared caching, daily upstream caps, and stale-cache fallback.
- **Android Auth Session & Offline Clients (`SupabaseSessionProvider.kt`):**
  - Obtains and refreshes per-install Supabase Auth session JWTs (`Authorization: Bearer <jwt>`) when optional HTTPS `SUPABASE_URL` and public `SUPABASE_ANON_KEY` are provided; returns `null` with zero network calls when blank so all AI, Cricket, and Live TV screens operate via offline fallbacks with no placeholder URLs required.
- **AI Services (`AiPanditService.kt`, `BabyNamesAiService.kt`, `GreetingAiService.kt`, `InvitationAiService.kt`):** Route production requests exclusively via HTTPS `AI_PROXY_URL` with bearer JWTs, block direct client-side `GEMINI_API_KEY` usage when `isDebugBuild == false`, keep `Mutex` deduplication, HTTP `429` cooldown, `CancellationException` propagation, and curated bilingual fallbacks.
- **Live Radio (`RadioRepository.kt`, `RadioPlaybackService.kt`, `RadioScreen.kt`):** `https://`-only stream filtering aligned with `network_security_config.xml`, `@OptIn(UnstableApi::class)`, inline error/retry banner (`radio_error_banner`, `radio_retry_btn`), and `>= 48.dp` touch targets.
- **News (`NewsRepository.kt`, `NewsScreen.kt`):** Added `NewsSourceType` (`LIVE`, `CACHED`, `SAMPLE_FALLBACK`), per-category `Mutex`, `https://`/`http://` sanitization, hardened `WebView` (`allowFileAccess = false`, `allowContentAccess = false`, `shouldOverrideUrlLoading`, `onRenderProcessGone`), retry banner (`news_retry_button`), and `>= 48.dp` touch targets.
- **Live Cricket (`CricketRepository.kt`, `MoreSubScreens.kt`):** Prefers HTTPS `CRICKET_PROXY_URL` with bearer JWTs and disables direct client keys in release builds, while retaining 5-minute caching, `Mutex`, HTTP `429` classification, `"Demo Data"` indicator, and retry (`cricket_retry_btn`).
- **Live TV (`LiveStatusRepository.kt`, `LiveTvScreen.kt`):** Enforces HTTPS `LIVE_STATUS_URL` server checks with bearer JWTs and blocks direct client `YOUTUBE_API_KEY` usage when `isDebugBuild == false`.

---

## 2. Complete Source Changes Inventory

| Area | Files Modified or Added |
| --- | --- |
| **Build, Desugaring & CI** | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradlew.bat`, `.env.example`, `.github/workflows/android.yml`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/{network_security_config.xml,backup_rules.xml,data_extraction_rules.xml}` |
| **Backend Proxies (Supabase)** | `supabase/config.toml`, `supabase/migrations/20261218000000_proxy_cache_and_rate_limits.sql`, `supabase/functions/_shared/security.ts`, `supabase/functions/{ai-proxy,cricket-proxy,live-status}/index.ts` |
| **AdMob & UMP** | `app/src/main/java/com/example/ads/{AdMobConfig.kt,AdsManager.kt,AdComponents.kt}`, `MainActivity.kt`, `HomeScreen.kt`, `MoreScreen.kt`, `MoreSubScreens.kt` |
| **Widget** | `app/src/main/java/com/example/widget/{WidgetUpdater.kt,PanchangWidgetProvider.kt,WidgetRefreshWorker.kt}`, `app/src/main/res/layout/widget_panchang.xml`, `app/src/main/res/xml/panchang_widget_info.xml`, `app/src/main/res/drawable/{widget_bg.xml,ic_widget_refresh.xml}`, `app/src/main/res/values/strings.xml` |
| **Notifications** | `app/src/main/java/com/example/services/{DailyMorningReminderWorker.kt,LocalNotificationScheduler.kt,EclipseReminders.kt,RahuKalamReminderWorker.kt,FestivalReminderWorker.kt,BootAndTimeChangeReceiver.kt}`, `MainViewModel.kt`, `MainActivity.kt`, `MoreSubScreens.kt` |
| **Services, Repos & UI Hardening** | `app/src/main/java/com/example/services/{AiPanditService.kt,BabyNamesAiService.kt,GreetingAiService.kt,InvitationAiService.kt,RadioPlaybackService.kt}`, `app/src/main/java/com/example/data/repository/{SupabaseSessionProvider.kt,NewsRepository.kt,CricketRepository.kt,RadioRepository.kt,LiveStatusRepository.kt}`, `app/src/main/java/com/example/screens/{NewsScreen.kt,RadioScreen.kt,MoreSubScreens.kt,LiveTvScreen.kt,BabyNamesScreen.kt,ShubhalekhaScreen.kt}` |
| **Unit & UI Tests** | `app/src/test/java/com/example/JavaTimeDesugaringTest.kt`, `app/src/test/java/com/example/LiveStatusTest.kt`, `app/src/test/java/com/example/ads/AdsManagerTest.kt`, `app/src/test/java/com/example/widget/PanchangWidgetProviderTest.kt`, `app/src/test/java/com/example/NotificationSchedulersTest.kt`, `app/src/test/java/com/example/data/RepositoryHardeningTest.kt`, `app/src/test/java/com/example/ui/BilingualUiRegressionTest.kt` |
| **Documentation** | `docs/{PHASE-2-IMPLEMENTATION.md,PHASE-2-TEST-EVIDENCE.md,ADMOB-CONFIGURATION.md,PRODUCTION-API-CONFIGURATION.md,WIDGET-AND-NOTIFICATIONS.md,RELEASE-BLOCKERS.md}` |

---

## 3. Updated Dependency Table

| Dependency | Version | Action | Purpose / Justification |
| --- | --- | --- | --- |
| `com.android.tools:desugar_jdk_libs` | `2.1.5` | **Added** | Core library desugaring for `java.time.*` APIs on `minSdk = 24`. |
| `androidx.work:work-runtime-ktx` | `2.10.0` | **Restored** | Required by `DailyMorningReminderWorker`, `WidgetRefreshWorker`, `RahuKalamReminderWorker`, `FestivalReminderWorker`. |
| `androidx.work:work-testing` | `2.10.0` | **Restored** | Enables deterministic WorkManager scheduling tests on JVM. |
| `com.google.android.gms:play-services-ads` | `24.7.0` | **Added** | Google Mobile Ads SDK for Adaptive Banners, Native Ads, and Interstitials. |
| `com.google.android.ump:user-messaging-platform` | `3.2.0` | **Added** | Google UMP SDK for GDPR/privacy consent & revocation flows. |
| `com.google.firebase:*`, `androidx.room:*`, `androidx.camera:*`, `play-services-location`, `coil-compose`, `androidx.navigation:navigation-compose`, `google-devtools-ksp` | Existing | **Commented Out** | Unused SDKs removed from compile/dex path to shrink APK footprint and resolve dependency hygiene. |

---

## 4. Existing Feature Preservation Report

All existing Phase 1 / baseline features remain intact and functional:
- **Onboarding & Language/Location Selection:** Language, City, and Rasi selection are saved once in `UserPreferencesRepository` and do **not** prompt repeatedly on subsequent app opens.
- **Home, Panchangam, Horoscope, Festivals, Muhurthams, Grahanam:** Verified offline calculations via `AstronomyEngine` and `FestivalCalendar`, zero changes to Vedic calculation formulas or Temple Teal & Gold Compose styling.
- **Live TV & FM Radio:** Existing curated station lists, HLS playback (`Media3 ExoPlayer`), persistent mini-player, and live channel status checks remain intact with HTTPS enforcement and touch-target fixes.
- **Greetings, Shubhalekha Invitations, Baby Names, Numerology, Calculators, Premium & Settings:** Preserved all generators, card editors, favorites/bookmarks, numeric tools, and non-monetary Premium info layout.

---

## 5. AI Content Safety, Privacy & Reporting Assessment

Across all 4 Gemini-powered capabilities (**AI Vedic Pandit**, **Baby Names AI**, **Greeting Writer**, **Shubhalekha Invitation Writer**):
1. **Prompt Guardrails:** Both the server-side `ai-proxy` Edge Function and debug-only fallback instruct `gemini-2.5-flash` to avoid medical, legal, financial, supernatural, curse, or superstitious claims, sanitize control characters/lengths, and avoid fabricating names/places.
2. **In-App Disclosure (`AiPanditSubScreen`):** Displays an explicit bilingual disclaimer (`"Note: Cultural & traditional guidance only — not medical, legal, or financial advice."`).
3. **Production Key & Privacy Posture:** Release APKs contain empty (`""`) private API keys and send requests only when an HTTPS `AI_PROXY_URL` is configured; responses are excluded from cloud backup (`backup_rules.xml`) and keys are never logged.
4. **Operational Note:** Live Supabase Edge Functions must be deployed before enabling online AI in production release builds; until deployed, all 4 AI screens fall back safely offline.
