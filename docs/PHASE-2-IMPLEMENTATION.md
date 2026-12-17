# Shubhodayam — Phase 2 Implementation Summary

**Application ID:** `com.spk.shubhodaya`  
**Namespace:** `com.example`  
**SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `versionCode = 1`, `versionName = "1.0"`  
**UI System:** Temple Teal (`#0F5E59`) & Gold (`#D4A537`) Material Design 3 Jetpack Compose

---

## P2-A — Production Foundation & Build System

- **Gradle Wrapper & Build Config:** Verified Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`) and JVM toolchain (`gradle/gradle-daemon-jvm.properties`).
- **Environment-First Secrets (`app/build.gradle.kts`, `.env.example`):** Replaced `local.properties`-only lookups with `envOrProperty(...)` supporting environment variables, Gradle properties, and `.env` without hardcoding production keys or altering `signingConfigs` (`release` / `debugConfig`).
- **Dependency Hygiene (`app/build.gradle.kts`, `gradle/libs.versions.toml`):**
  - Restored `androidx.work:work-runtime-ktx:2.10.0` and `androidx.work:work-testing:2.10.0` required by `DailyMorningReminderWorker.kt`.
  - Added `com.google.android.gms:play-services-ads:24.7.0` and `com.google.android.ump:user-messaging-platform:3.2.0`.
  - Commented out unused Firebase/Room/CameraX dependencies to reduce APK bloat.
- **CI Workflow (`.github/workflows/android.yml`):** Added GitHub Actions workflow running `--version`, `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, and uploading the debug APK and test/lint reports.
- **Network & Backup Policies (`app/src/main/res/xml/`):**
  - `network_security_config.xml`: Enforces `cleartextTrafficPermitted="false"`.
  - `backup_rules.xml` & `data_extraction_rules.xml`: Explicitly include only `shubhodaya_user_prefs.xml` so caches and scheduler metadata remain device-local.

---

## P2-B — Google AdMob & UMP Consent Integration

- **`app/src/main/java/com/example/ads/AdMobConfig.kt`:**
  - Validates `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, and `ADMOB_NATIVE_UNIT_ID`.
  - Debug builds default to Google's official test inventory (`ca-app-pub-3940256099942544~3347511713`, etc.) when custom IDs are absent.
  - Release builds strictly reject placeholders and `3940256099942544` test IDs, disabling all ads (`canRequestAds = false`) unless valid production inventory is configured.
- **`app/src/main/java/com/example/ads/AdsManager.kt`:**
  - Manages Google UMP (`ConsentInformation`, `loadAndShowConsentFormIfRequired`, `showPrivacyOptionsForm`).
  - Initializes `MobileAds` asynchronously off the UI thread only when UMP permits requesting ads.
  - Implements interstitial preloading and frequency capping (`>= 3` minutes cooldown and `>= 4` qualifying transitions) while **blocking interstitials whenever live FM radio is playing (`isRadioPlaying == true`)**.
  - Provides lifecycle-safe `loadNativeAd(...)` callback helper.
- **`app/src/main/java/com/example/ads/AdComponents.kt`:**
  - `ShubhodayaAdaptiveBannerAd` renders anchored adaptive banners at the bottom of scrollable content in `HomeScreen` (`home_ad_banner`) and `MoreScreen` (`more_ad_banner`) without obstructing bottom navigation or controls, collapsing to `0.dp` on failure or denied consent.
- **Privacy Controls (`SettingsSubScreen` in `MoreSubScreens.kt`):**
  - Displays `"Ad Consent & Privacy Options"` (`setting_ad_privacy_btn`) whenever UMP marks privacy options required.

---

## P2-C — Panchangam Home-Screen Widget

- **Integrated Widget Package (`app/src/main/java/com/example/widget/`):**
  - `WidgetUpdater.kt`: Persists today + tomorrow Panchang snapshots (`date`, `dateDisplay`, `lang`, `cityId`, `cityName`, `vaaram`, `tithi`, `tithiEnds`, `nakshatra`, `nakshatraEnds`, `sunrise`, `sunset`, `rahuKalam`, `festival`), exposes `computeAndSaveForCurrentPrefs(...)` and `hasPlacedWidgets(...)`.
  - `PanchangWidgetProvider.kt`: Registered in `AndroidManifest.xml`; supports Telugu & English, city-specific timings, offline recomputation via `AstronomyEngine` if cached data is missing or stale, multiple widget instances (`appWidgetIds`), manual refresh (`ACTION_WIDGET_REFRESH`), and tap deep-link to Panchangam (`DEST_PANCHANG`).
  - `WidgetRefreshWorker.kt` (`WidgetRefreshScheduler`): Schedules midnight `OneTimeWorkRequest` chaining plus a 6-hour backup periodic worker only while at least one widget is placed.
- **Resources & Layout:** Integrated `widget_panchang.xml`, `panchang_widget_info.xml` (`updatePeriodMillis="1800000"`), `widget_bg.xml`, and `ic_widget_refresh.xml` into `/app`.

---

## P2-D — Complete Notification System

- **Preserved & Enhanced Components:**
  - `DailyMorningReminderWorker.kt`: Added same-day duplicate prevention (`KEY_LAST_POSTED_MORNING_DATE`).
  - `LocalNotificationScheduler.kt`: Added `DEST_GRAHANAM`, `FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP` on tap intents, and `onlyIfTomorrowMajor` guard on `showUpcomingFestivalNotification`.
  - `EclipseReminders.kt`: Deep-links eclipse alerts directly to `DEST_GRAHANAM`.
- **Added Schedulers & Recovery:**
  - `RahuKalamReminderWorker.kt` (`RahuKalamReminderScheduler`): Computes 15-minute pre-window delay per selected city using `AstronomyEngine`, prevents same-day duplicates, and cancels cleanly when disabled.
  - `FestivalReminderWorker.kt` (`FestivalReminderScheduler`): Daily 18:30 WorkManager check posting an alert only when the next day is a major festival.
  - `BootAndTimeChangeReceiver.kt`: Registered for `BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `DATE_CHANGED`, and `MY_PACKAGE_REPLACED` to restore WorkManager schedules, eclipse alarms, and widget state.
- **UI & Permission Controls:** Contextual `POST_NOTIFICATIONS` checks on Android 13+ in `MainActivity.kt` (gated after onboarding completion) and Settings reminder toggles (`MoreSubScreens.kt`). Unused permissions (`CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`) removed from `AndroidManifest.xml`.

---

## P2-E & P2-F — Service Hardening, Security & Offline UX

- **AI Services (`BabyNamesAiService.kt`, `GreetingAiService.kt`, `InvitationAiService.kt`):** Added shared `OkHttpClient`, `Mutex` request deduplication, explicit HTTP `429` (`RateLimited`) handling and backoff, secret-free error logs, and strict `CancellationException` propagation.
- **Live Radio (`RadioRepository.kt`, `RadioPlaybackService.kt`, `RadioScreen.kt`):** Enforced `https://`-only radio streams matching `network_security_config.xml`, surfaced inline playback error & retry UI (`radio_error_banner` / `radio_retry_btn`), and restored `>= 48.dp` interactive touch targets.
- **News (`NewsRepository.kt`, `MainViewModel.kt`, `NewsScreen.kt`):** Added `NewsSourceType` (`LIVE`, `CACHED`, `SAMPLE_FALLBACK`), per-category `Mutex`, `https://`/`http://` sanitization, hardened in-app `WebView` (`allowFileAccess = false`, `allowContentAccess = false`, URL scheme check, `onRenderProcessGone`), retry banner, and `48.dp` card actions.
- **Live Cricket (`CricketRepository.kt`, `MoreSubScreens.kt`):** Added `Mutex`, HTTP `429` rate-limit classification, explicit `"Demo Data"` attribution when offline/unconfigured, retry button (`cricket_retry_btn`), and `48.dp` touch target on refresh.
- **Live TV (`LiveTvScreen.kt`):** Restored `48.dp` touch target on channel row favorite buttons.
