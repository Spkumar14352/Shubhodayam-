# Shubhodayam — Google Play Data Safety Worksheet (RC1)

Draft guide for completing the **Google Play Console → App content → Data safety** form. Reconfirm against final production AdMob SDK and Supabase configuration before submitting.

## 1. Local-Only Data (Never Leaves Device — NOT Collected)

Stored exclusively in app-private `SharedPreferences` and excluded from Android cloud backup (`backup_rules.xml` / `data_extraction_rules.xml`):
- Family profiles (names, relationships, nakshatra/rashi metadata)
- Personal events, recurrence settings, custom reminder times, and notes
- Devotional favorites, reading history, and bookmarked poojas
- Samagri checklist progress and custom items
- Temple favorites, visited flags, personal notes, and pilgrimage plans
- Reminder delivery history log

## 2. Data Transmitted / Processed Off-Device (Review for Declaration)

| Data Type | Collected? | Shared? | Purpose | Ephemeral / Notes |
|---|---|---|---|---|
| **App interactions & Device/Ad ID** (Google Mobile Ads / AdMob) | Yes (by AdMob SDK) | Yes (advertising partners) | Advertising or marketing, Fraud prevention, Analytics | Declared per Google Mobile Ads SDK Data Safety guide; check consent/EEA/India settings |
| **User-entered prompts** (AI Vedic Pandit & Baby Names AI) | Yes (processed via `ai-proxy`) | Yes (external LLM provider behind Edge Function) | App functionality | Sent over HTTPS with JWT auth; instruct users not to enter sensitive personal data |
| **In-app AI content reports** (`AiReportDialog`) | Yes (via `ai-proxy` `task: "report"`) | No | Fraud prevention, security, and compliance / Content moderation | Stored with idempotent `clientReportId` in Supabase |
| **Diagnostics / Crash Logs** (if Play/SDK collects) | Confirm SDK list | Confirm | App functionality / Diagnostics | No third-party Crashlytics/Sentry SDK added in RC1 |
| **Precise or Approximate GPS Location** | **No** | **No** | — | Zero location permissions in manifest; distances use user-selected reference city coordinates |
| **Contacts / SMS / Photos / Microphone** | **No** | **No** | — | Zero permissions declared |

## 3. Security & Deletion Practices

- **Encrypted in transit:** Yes — all backend Edge Functions and official external links use HTTPS.
- **Data deletion:**
  - Users can clear local family profiles/events/history directly inside the app or by clearing app storage / uninstalling.
  - Backend AI report/account deletion mechanism URL must be linked inside the hosted Privacy Policy and Play Console Data Safety form before Production release.
- **Target audience:** Not directed at children under 13; configure appropriate Play Console age rating and content rating questionnaire.
