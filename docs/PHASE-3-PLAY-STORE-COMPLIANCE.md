# Shubhodayam — Phase 3 Google Play Compliance & Privacy Readiness

**Date:** 2026-12-22  
**Application ID:** `com.spk.shubhodaya` (`targetSdk = 36`, `minSdk = 24`)

## 1. In-App Privacy Policy & Public Policy Draft
- **In-App:** Fixed missing `privacy_policy_body` string in `Translations.kt` (both Telugu and English) so Settings → Privacy Policy displays accurate disclosures covering local storage, Keystore-encrypted Supabase session tokens, AdMob/UMP consent, Gemini AI proxy, CricketData proxy, YouTube Live Status/Player, RSS news feeds, Radio Browser API, AI reporting, and local data deletion.
- **Public URL Required Before Play Store Launch:** Host a matching public HTTPS Privacy Policy webpage and paste its URL into Google Play Console (and add a real owner support/contact email address — no placeholder email invented here).

## 2. Draft Google Play Data Safety Declarations (Verify Before Submission)
| Data Category | Collected / Shared | Purpose | Notes |
| --- | --- | --- | --- |
| App activity / interactions | Via Google AdMob SDK (when configured) | Advertising / frequency capping | Subject to UMP consent form |
| Device / Advertising ID | Via Google AdMob SDK (when configured) | Advertising | Verify exact AdMob Data Safety guide in Play Console |
| User-entered prompts (AI Pandit / Baby Names / Greetings / Shubhalekha) | Sent over HTTPS to backend proxy -> Gemini API only when user triggers AI feature | App functionality | Not used to build ad profiles; `pandit` and `invitation` prompts excluded from shared cache |
| User-submitted AI content reports | Sent over HTTPS to `ai_content_reports` (or queued locally offline) | Safety / abuse review | Authenticated per-install user ID attached server-side; capped at 600-char excerpt + 400-char note |
| Preferences / City / Rasi / Bookmarks / Shortlists / Profiles | Stored locally on device | App functionality | Excluded from cloud backup except `shubhodaya_user_prefs.xml` (per `backup_rules.xml`) |
| Precise GPS Location | **NOT collected** | — | City selected manually from preset list |

## 3. Generative AI Policy Compliance
- Clear bilingual disclaimer shown inside `AiPanditSubScreen`: cultural & traditional guidance only — not medical, legal, or financial advice.
- Offline fallback responses explicitly labeled **`Offline / Curated Guidance`** (`ఆఫ్‌లైన్ సమాచారం`) vs **`AI Response`** (`AI సమాధానం`).
- In-app **Report AI Response** dialog wired into `AiPanditSubScreen`, `BabyNamesScreen`, and `ShubhalekhaScreen` with categories (`Inaccurate`, `Inappropriate`, `Offensive`, `Misleading`, `Other`), optional note, HTTPS backend submission (`ai_content_reports`), and bounded local offline queue.

## 4. Permissions Justification
- `INTERNET`, `ACCESS_NETWORK_STATE`: Live news, radio, cricket, Live TV status, optional AI features, AdMob.
- `POST_NOTIFICATIONS` (API 33+ runtime): Morning Panchangam/Horoscope, Rahu Kalam, Festival, and Eclipse reminders (requested gracefully after onboarding).
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (check manifest): Devotional/FM radio playback via Media3.
- `RECEIVE_BOOT_COMPLETED`: Reschedule local reminders after device reboot.
- **No broad storage permissions** (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO`): Shubhalekha photo selection uses zero-permission Android Photo Picker (`PickVisualMedia`).

## 5. Content Rating & Attribution Inventory
- **Content Rating (IARC):** Complete Play Console questionnaire honestly (cultural/spiritual app with user-generated text input for AI Pandit & News WebView; ad-supported via AdMob).
- **Attribution / Non-Affiliation Notice:** App clearly discloses non-affiliation with Doordarshan, Prasar Bharati, or any TV broadcaster (`disclaimer_line`).
- **Owner Checklist:** Replace placeholder support email, verify production AdMob `app-ads.txt` on developer domain, host public Privacy Policy URL, confirm Telugu/English store listing screenshots and feature graphic.
