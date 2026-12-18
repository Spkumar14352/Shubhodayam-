# Google AdMob & UMP Consent Configuration

## 1. Environment & Secrets Keys

Configure these keys in the AI Studio **Secrets panel** or root `.env` (for local CI/builds). Never commit production keys or hardcode them in Kotlin files.

| Variable | Purpose | Debug Behavior (Always Exclusive Google Test IDs) | Release Behavior (Configured vs Unset) |
| --- | --- | --- | --- |
| `ADMOB_APP_ID` | AdMob Application ID (`ca-app-pub-...~...`) | **Exclusively** `ca-app-pub-3940256099942544~3347511713` | Uses configured production ID (`ADMOB_RELEASE_APP_CONFIGURED = true`) or disables ads (`false`) |
| `ADMOB_BANNER_UNIT_ID` | Adaptive Banner Ad Unit (`ca-app-pub-.../...`) | **Exclusively** `ca-app-pub-3940256099942544/9214589741` | Uses configured production ID or disables banner (`null`) |
| `ADMOB_INTERSTITIAL_UNIT_ID` | Interstitial Ad Unit (`ca-app-pub-.../...`) | **Exclusively** `ca-app-pub-3940256099942544/1033173712` | Uses configured production ID or disables interstitial (`null`) |
| `ADMOB_NATIVE_UNIT_ID` | Native Ad Unit (`ca-app-pub-.../...`) | **Exclusively** `ca-app-pub-3940256099942544/2247696110` | Uses configured production ID or disables native ad (`null`) |

---

## 2. Debug vs Production Safety Rules

Implemented in `app/build.gradle.kts` (`secrets.ignoreList` + per-`buildType` fields) and `com.example.ads.AdMobConfig`:

1. **Strict Debug Isolation:**
   - `buildTypes.debug` hardcodes `manifestPlaceholders["admobAppId"]` and all four `BuildConfig.ADMOB_*` fields to official Google test IDs (`3347511713`, `9214589741`, `1033173712`, `2247696110`) and sets `ADMOB_RELEASE_APP_CONFIGURED = false`, ignoring configured production values even if set in `.env` or CI.
   - `AdMobConfig.resolve(isDebugBuild = true, ...)` unconditionally returns the 4 official Google test IDs and never selects production inventory.
2. **Manifest Placeholder (`${admobAppId}`) in Release:**
   - `AndroidManifest.xml` declares `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="${admobAppId}" />`.
   - When `ADMOB_APP_ID` is unset in `release`, Gradle supplies a syntactic placeholder (`ca-app-pub-0000000000000000~0000000000`) solely to prevent `MobileAdsInitProvider` crash on startup, while setting `BuildConfig.ADMOB_RELEASE_APP_CONFIGURED = false`.
   - `AdMobConfig.resolve(...)` sees `isReleaseAppConfigured == false` and disables **all** UMP requests, SDK initialization, and ad loads.
3. **Test ID Rejection in Release:**
   - Any `ca-app-pub-3940256099942544...` test publisher ID is rejected by `AdMobConfig.isValidProductionAppId` and `AdMobConfig.isValidProductionUnitId` when `BuildConfig.DEBUG == false`.

---

## 3. Consent (UMP) & Play Policy Compliance

- **Consent Flow (`AdsManager.initializeAndRequestConsent`):**
  - Invoked in `MainActivity.onCreate` only if `AdMobConfig.hasUsableAppId == true`.
  - Calls `ConsentInformation.requestConsentInfoUpdate(...)` followed by `UserMessagingPlatform.loadAndShowConsentFormIfRequired(...)`.
  - `MobileAds.initialize(...)` runs asynchronously on `Dispatchers.IO` only after `consentInfo.canRequestAds()` returns `true`.
- **EEA/GDPR Privacy Revocation:**
  - When `consentInfo.privacyOptionsRequirementStatus == REQUIRED`, `SettingsSubScreen` exposes **Ad Consent & Privacy Options** (`setting_ad_privacy_btn`) calling `AdsManager.showPrivacyOptionsForm(...)`.
- **Non-Intrusive Placement & Audio Rules:**
  - `ShubhodayaAdaptiveBannerAd` sits inside scrollable list footers (`HomeScreen`, `MoreScreen`) — never overlapping bottom navigation bars, video players, or forms.
  - `AdsManager.shouldShowInterstitial` strictly enforces `>= 3 minutes` between interstitials, `>= 4` navigation returns, and **`!isRadioPlaying`** so FM radio playback is never interrupted.
- **Play Console Disclosures Required Before Release:**
  - Declare `com.google.android.gms.permission.AD_ID` usage under Google Play **Advertising ID** and **Data Safety** forms.
  - Publish a valid `app-ads.txt` entry on your developer website matching your AdMob publisher ID.
