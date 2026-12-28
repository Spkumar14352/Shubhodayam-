# Phase 6A — AdMob Production Monetization Readiness Report

## Current Configuration Status: **BLOCKED (Production IDs Not Configured in Container)**
- **Debug builds (`app/build.gradle.kts`, `AdMobConfig.kt`):** Locked exclusively to official Google sample test publisher `ca-app-pub-3940256099942544` (`APP_ID`, `BANNER`, `INTERSTITIAL`, `NATIVE`). Configured production IDs are ignored in debug builds.
- **Release builds (`app/build.gradle.kts`, `AdMobConfig.kt`):**
  - Never fall back to Google test IDs or invented IDs.
  - When unconfigured, `ADMOB_RELEASE_APP_CONFIGURED = false` and `AdsManager` cleanly disables ads without crashing or blocking app usage.
  - **Phase 6A CI Fix:** `.github/workflows/android.yml` now **fails closed** on production release candidate builds if any of `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_NATIVE_UNIT_ID`, or `ADMOB_INTERSTITIAL_UNIT_ID` is missing or uses Google's sample test prefix.
- **Required GitHub / Release Secrets:**
  - `ADMOB_APP_ID` (`ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX`)
  - `ADMOB_BANNER_UNIT_ID` (`ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX`)
  - `ADMOB_NATIVE_UNIT_ID` (`ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX`)
  - `ADMOB_INTERSTITIAL_UNIT_ID` (`ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX`)

## Policy, UX & Placement Audit
- **UMP Consent (`AdsManager.kt`):** Requests consent update via Google User Messaging Platform before initializing Mobile Ads; defers initialization until **after** `showBrandSplashOverlay` finishes (`MainActivity.kt:200–205`).
- **Accessible Privacy Options (`MoreSubScreens.kt:2119–2132`):** Displays `"Ad Consent & Privacy Options"` (`setting_ad_privacy_btn`) whenever `adsState.privacyOptionsRequired` is true.
- **No Ads on Protected / Sensitive Screens:** Confirmed **zero** ad calls in `TempleSunriseSplashOverlay`, `LiveTvScreen` (respecting YouTube player policy), `PrivacyAndDataDialogs` / account deletion, `AiPanditChatUi`, Devotional reading, Pooja guided mode, Vrathams, My Family, Birth Profiles, Janma Kundali, Marriage Compatibility, Reminders, Temples, and Pilgrimage Planner.
- **Banner Placements:** Only 2 adaptive banners (`HomeScreen` bottom, `MoreScreen` hub bottom), collapsing to `0.dp` on failure or missing consent (no blank gaps or layout shifts causing accidental clicks).
- **Interstitial Frequency Capping (`AdsManager.kt`):** Minimum `4` non-protected actions AND minimum `3 minutes` (`180,000 ms`) between interstitials; strictly suppressed when radio is playing or on protected screens.
- **Live Ad Safety:** Never test by clicking live production ads; always use Google test IDs or registered test devices.

## `app-ads.txt` Readiness (`https://shubhodayam.prodxstore.com/app-ads.txt`)
- **Status:** **PENDING OWNER ACTION (Not Hosted/Verified in Container).**
- **Required Line Format** *(replace `pub-XXXXXXXXXXXXXXXX` with the real publisher ID from your AdMob account — do NOT invent)*:
  ```text
  google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0
  ```
- Confirm `https://shubhodayam.prodxstore.com/app-ads.txt` returns HTTP `200`, `text/plain`, and matches the Play Store developer website URL before scaling ad traffic.

## Scope Note
Subscriptions, paid credits, and billing libraries remain intentionally excluded under the Phase 6A feature freeze.
