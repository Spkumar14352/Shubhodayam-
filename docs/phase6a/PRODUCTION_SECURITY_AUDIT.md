# Phase 6A — Production Security Audit

## Static & Source Verification Results
- **Credential & Permission Hygiene (`check_static_hygiene.mjs`):** **0 findings** across `app/src/main/` and `supabase/functions/`.
- **No Privileged Credentials in Client:** `app/build.gradle.kts` strips `GEMINI_API_KEY`, `CRICKET_API_KEY`, and `YOUTUBE_API_KEY` to `""` in `release` builds, and rejects `sb_secret_*`, `service_role`, `admin`, and `supabase_admin` JWTs in `SUPABASE_ANON_KEY`.
- **Network Security (`network_security_config.xml`):** Global `cleartextTrafficPermitted="false"`; Radio discovery (`RadioRepository.kt`) and News/Devotional URLs enforce `https://`.
- **Backup & Device Transfer Privacy (`backup_rules.xml`, `data_extraction_rules.xml`):** Explicit allowlist includes **only** `shubhodaya_user_prefs.xml`. Encrypted birth profiles (`shubhodaya_birth_profiles_enc.xml`), family profiles, and auth session tokens are strictly excluded from cloud backup and device transfer.
- **Manifest Permissions (`AndroidManifest.xml`):**
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, foreground-only `ACCESS_COARSE_LOCATION` & `ACCESS_FINE_LOCATION`.
  - **0 broad/disallowed permissions** (`ACCESS_BACKGROUND_LOCATION`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_CONTACTS`, `READ_SMS`, `MANAGE_EXTERNAL_STORAGE` absent).
  - Photo selection strictly uses Android Photo Picker (`ActivityResultContracts.PickVisualMedia`).
  - Only `.MainActivity` is exported; all receivers (`PanchangWidgetProvider`, `EclipseReminderReceiver`, `BootAndTimeChangeReceiver`), `RadioPlaybackService`, and `FileProvider` have `android:exported="false"`.
- **Edge Function Security (`supabase/functions/`):**
  - `ai-proxy`, `cricket-proxy`, `live-status`, and `delete-account` ALL call `authenticateRequest(req)` verifying a real per-user Supabase Auth JWT (anonymous or signed-in) — rejecting missing, malformed, forged, or static anon keys.
  - Optional cryptographic Firebase App Check verification activates automatically when `FIREBASE_PROJECT_NUMBER` is set.
  - Per-user and per-IP rate limits (`consume_rate_limit`) and daily quotas (`consume_daily_quota`) execute **before** cache lookups/upstream calls.
  - `ai-proxy` enforces `MAX_BODY_BYTES = 20_480`, `MAX_ASTROLOGY_CONTEXT_BYTES = 4096`, `MAX_CONTEXT_STALENESS_DAYS = 7`, strict zero-PII allowlist (`5b3-astro-ctx-v1`), `consentConfirmed === true` for non-`GENERAL` modes, `cacheTtlMs: 0` for personalized Q&A/invitations, `<CALCULATED_ASTROLOGY_DATA_READ_ONLY>` prompt isolation, and server-side personalized report excerpt redaction.
  - `delete-account` derives identity strictly from the verified JWT, blocks cross-user target IDs (HTTP `403`), requires `confirm: true`, cleans up server records before deleting Auth user (preserving retryability on partial failure), and runs rate-limited.
  - `ai-proxy`, `cricket-proxy`, and `live-status` all enforce upstream request timeouts (`AbortSignal.timeout`) and sanitize logged error metadata without leaking keys or prompts.
- **Release Signing Hygiene:** No `.jks`/`.keystore` upload keys committed; `debug.keystore` is strictly dev-only.

## Unverified Runtime / External Security Items
- Live RLS policy enforcement and deployed RPC privileges on `vdumcpaxmdgjzmfxeplu` have **NOT** been verified against the live database in this container.
- Live `ai-proxy` deployment and HTTP penetration/smoke tests remain **NOT executed**.
- Signed release AAB signature fingerprint (`apksigner` / `jarsigner` / `bundletool`) cannot be inspected until upload keystore secrets are supplied in CI.
