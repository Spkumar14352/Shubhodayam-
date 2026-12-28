# Phase 6A — Google Play Data Safety Worksheet (Evidence-Based Draft)

> **IMPORTANT:** Do **NOT** declare "No data collected or shared". Complete Play Console Data Safety strictly from actual SDK and feature behavior below after confirming third-party AdMob/UMP and Gemini API provider retention terms.

## Data Storage & Processing Summary
| Data Type | Collected / Transmitted? | Local-Only vs Network | Purpose | Notes / Controls |
|---|---|---|---|---|
| **Device / Advertising ID & Ad Interactions** (Google Mobile Ads / UMP) | **Yes — Shared with Google AdMob SDK** *(when consent permits)* | Network (SDK) | Advertising, analytics/measurement, fraud prevention | Gated by UMP consent; privacy options accessible in Settings when required |
| **Anonymous User ID** (Supabase Auth anonymous JWT) | **Yes — Collected** | Network (Supabase) | App functionality, rate limiting, security, abuse prevention, account deletion | No email/password/phone required; deletable in-app via `delete-account` |
| **Approximate / Precise Location** (Foreground GPS) | **Processed ephemerally on-device** *(optional, user-triggered in Nearby Temples only)* | On-device (never background; confirm whether coordinates leave device in any external intent) | App functionality (temple distance) | Never sent to `ai-proxy`, Panchangam AI context, or Supabase; manual city picker available |
| **Birth Profiles** (name, DOB, birth time, birthplace, coordinates) | **Local-Only (Encrypted)** | Encrypted on-device (`shubhodaya_birth_profiles_enc.xml`, excluded from backup) | App functionality (offline Kundali, Dasha, Compatibility) | **Never** transmitted to Supabase or Gemini |
| **Derived Zero-PII Astrology Context (`5b3-astro-ctx-v1`)** | **Yes — Optional / Opt-In Only** | Transmitted to `ai-proxy` -> Gemini when user explicitly grants session consent | Personalized AI Vedic Pandit Q&A | Ephemeral session consent (default `false`); zero names/DOB/time/location/GPS/IDs; `cacheTtlMs: 0`; review Gemini provider retention terms |
| **User AI Prompts & Feedback Reports** | **Yes — Transmitted when used** | Network (`ai-proxy` -> Gemini / `ai_content_reports` table) | AI responses & content safety reporting | Personalized report excerpts are redacted client-side & server-side (`[personalized_astrology_response_redacted]`) |
| **Family Profiles, Personal Events, Saved Greetings, Devotional Favorites** | **Local-Only** | Device SharedPreferences (`shubhodaya_user_prefs.xml` backup allowlist excludes family/encrypted birth data) | App functionality | Deleted locally when cleared or via app storage reset |
| **Photos Selected for Cards/Invitations** | **Local-Only** | Zero-permission Android Photo Picker (`PickVisualMedia`) | Card/invitation creation & user-initiated sharing | Never uploaded to app backend |

## Required Play Console Confirmations Before Submission
- **Data encrypted in transit:** Yes (global `cleartextTrafficPermitted="false"`, HTTPS-only endpoints).
- **Data deletion mechanism:** Yes — in-app account deletion (`Settings -> Delete Account`, backed by `delete-account` Edge Function) + web request URL (`https://shubhodayam.prodxstore.com/data-deletion`). Verify live URL & deployed function before declaring ready.
- **Anonymous Auth & AdMob SDK disclosures:** Match actual `play-services-ads` / `user-messaging-platform` Play SDK Data Safety guidance.
- **Gemini API processing terms:** Confirm whether paid/enterprise vs free-tier API terms apply to `GEMINI_API_KEY` before finalizing retention and third-party sharing answers.
