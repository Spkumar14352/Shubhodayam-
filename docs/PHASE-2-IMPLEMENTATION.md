# Shubhodayam — Phase 2 Implementation Summary

**Application ID:** `com.spk.shubhodaya`  
**Namespace:** `com.example`  
**SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `versionCode = 1`, `versionName = "1.0"`  
**UI System:** Temple Teal (`#0F5E59`) & Gold (`#D4A537`) Material Design 3 Jetpack Compose

---

## 1. Workstream Implementation Overview

### P2-A — Production Foundation & Build System
- **Gradle Wrapper & Build Config:** Verified Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`) and JVM toolchain (`gradle/gradle-daemon-jvm.properties`).
- **Environment-First Secrets (`app/build.gradle.kts`, `.env.example`):** Replaced `local.properties`-only lookups with `envOrProperty(...)` supporting environment variables, Gradle properties, and `.env` without hardcoding production keys or altering `signingConfigs` (`release` / `debugConfig`).
- **CI Workflow (`.github/workflows/android.yml`):** Added GitHub Actions workflow executing `--version`, `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, and uploading debug APKs plus test/lint reports.
- **Network & Backup Policies (`app/src/main/res/xml/`):**
  - `network_security_config.xml`: Enforces `cleartextTrafficPermitted="false"` app-wide.
  - `backup_rules.xml` & `data_extraction_rules.xml`: Include only `shubhodaya_user_prefs.xml` so transient caches and scheduler markers stay device-local.

### P2-B — Google AdMob & UMP Consent Integration
- **`app/src/main/java/com/example/ads/AdMobConfig.kt`:** Resolves `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, and `ADMOB_NATIVE_UNIT_ID`; falls back to Google test IDs exclusively in debug builds and disables ads (`canRequestAds = false`) in release builds if production inventory is missing or uses test IDs (`3940256099942544`).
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

### P2-E & P2-F — External Service Hardening, Offline UX & Safety
- **AI Services (`AiPanditService.kt`, `BabyNamesAiService.kt`, `GreetingAiService.kt`, `InvitationAiService.kt`):** Shared lazy `OkHttpClient` with explicit timeouts (`10s` connect, `15s–45s` read), `Mutex` request deduplication, HTTP `429` cooldown/classification, `CancellationException` propagation, secret-free error logs, and bilingual offline fallbacks.
- **Live Radio (`RadioRepository.kt`, `RadioPlaybackService.kt`, `RadioScreen.kt`):** `https://`-only stream filtering aligned with `network_security_config.xml`, `@OptIn(UnstableApi::class)`, inline error/retry banner (`radio_error_banner`, `radio_retry_btn`), and `>= 48.dp` touch targets.
- **News (`NewsRepository.kt`, `NewsScreen.kt`):** Added `NewsSourceType` (`LIVE`, `CACHED`, `SAMPLE_FALLBACK`), per-category `Mutex`, `https://`/`http://` sanitization, hardened `WebView` (`allowFileAccess = false`, `allowContentAccess = false`, `shouldOverrideUrlLoading`, `onRenderProcessGone`), retry banner (`news_retry_button`), and `>= 48.dp` touch targets.
- **Live Cricket (`CricketRepository.kt`, `MoreSubScreens.kt`):** `Mutex`, HTTP `429` rate-limit labeling, explicit `"Demo Data"` indicator when unconfigured/offline, and retry action (`cricket_retry_btn`).
- **Live TV (`LiveTvScreen.kt`):** Preserved live channel streaming and updated favorite touch targets to `>= 48.dp`.

---

## 2. Complete Source Changes Inventory

| Area | Files Modified or Added |
| --- | --- |
| **Build & CI** | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.env.example`, `.github/workflows/android.yml`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/{network_security_config.xml,backup_rules.xml,data_extraction_rules.xml}` |
| **AdMob & UMP** | `app/src/main/java/com/example/ads/{AdMobConfig.kt,AdsManager.kt,AdComponents.kt}`, `MainActivity.kt`, `HomeScreen.kt`, `MoreScreen.kt`, `MoreSubScreens.kt` |
| **Widget** | `app/src/main/java/com/example/widget/{WidgetUpdater.kt,PanchangWidgetProvider.kt,WidgetRefreshWorker.kt}`, `app/src/main/res/layout/widget_panchang.xml`, `app/src/main/res/xml/panchang_widget_info.xml`, `app/src/main/res/drawable/{widget_bg.xml,ic_widget_refresh.xml}`, `app/src/main/res/values/strings.xml` |
| **Notifications** | `app/src/main/java/com/example/services/{DailyMorningReminderWorker.kt,LocalNotificationScheduler.kt,EclipseReminders.kt,RahuKalamReminderWorker.kt,FestivalReminderWorker.kt,BootAndTimeChangeReceiver.kt}`, `MainViewModel.kt`, `MainActivity.kt`, `MoreSubScreens.kt` |
| **Services, Repos & UI Hardening** | `app/src/main/java/com/example/services/{AiPanditService.kt,BabyNamesAiService.kt,GreetingAiService.kt,InvitationAiService.kt,RadioPlaybackService.kt}`, `app/src/main/java/com/example/data/repository/{NewsRepository.kt,CricketRepository.kt,RadioRepository.kt}`, `app/src/main/java/com/example/screens/{NewsScreen.kt,RadioScreen.kt,MoreSubScreens.kt,LiveTvScreen.kt,BabyNamesScreen.kt,ShubhalekhaScreen.kt}` |
| **Unit & UI Tests** | `app/src/test/java/com/example/ads/AdsManagerTest.kt`, `app/src/test/java/com/example/widget/PanchangWidgetProviderTest.kt`, `app/src/test/java/com/example/NotificationSchedulersTest.kt`, `app/src/test/java/com/example/data/RepositoryHardeningTest.kt`, `app/src/test/java/com/example/ui/BilingualUiRegressionTest.kt` |
| **Documentation** | `docs/{PHASE-2-IMPLEMENTATION.md,PHASE-2-TEST-EVIDENCE.md,ADMOB-CONFIGURATION.md,PRODUCTION-API-CONFIGURATION.md,WIDGET-AND-NOTIFICATIONS.md,RELEASE-BLOCKERS.md}` |

---

## 3. Updated Dependency Table

| Dependency | Version | Action | Purpose / Justification |
| --- | --- | --- | --- |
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
- **Live TV & FM Radio:** Existing curated station lists, HLS playback (`Media3 ExoPlayer`), persistent mini-player, and YouTube live checks remain intact with HTTPS enforcement and touch-target fixes.
- **Greetings, Shubhalekha Invitations, Baby Names, Numerology, Calculators, Premium & Settings:** Preserved all generators, card editors, favorites/bookmarks, numeric tools, and non-monetary Premium info layout.

---

## 5. AI Content Safety, Privacy & Reporting Assessment

Across all 4 Gemini-powered capabilities (**AI Vedic Pandit**, **Baby Names AI**, **Greeting Writer**, **Shubhalekha Invitation Writer**):
1. **Prompt Guardrails:** Every prompt instructs `gemini-2.5-flash` to avoid medical, legal, financial, supernatural, curse, or superstitious claims, keep outputs concise and culturally respectful, and avoid fabricating names/places not provided by the user.
2. **In-App Disclosure (`AiPanditSubScreen`):** Displays an explicit bilingual disclaimer (`"Note: Cultural & traditional guidance only — not medical, legal, or financial advice."`).
3. **Privacy Posture:** User questions, baby-name syllables, and greeting/invitation prompts are sent transiently over HTTPS only when the user taps generate/send and `GEMINI_API_KEY` is configured; responses are not backed up to cloud (`backup_rules.xml`) and API keys are never logged.
4. **Play Store Pre-Release Recommendation:** Because user prompts are transmitted directly to Gemini when `GEMINI_API_KEY` is configured client-side, before Play Store submission move Gemini requests behind Firebase AI Logic + App Check or an authenticated backend proxy and add an in-app user content/feedback reporting option in accordance with Google Play AI-Generated Content policy.
