# Privacy & Security Review (Phase 5B.1)

**Status:** DESIGN REVIEW — confirms zero regressions to existing privacy/security controls and defines guardrails for future birth-profile features.

## 1. Existing Controls Preserved in Phase 5B.1
- **Backend Key Hygiene:** `SUPABASE_ANON_KEY` remains a public `publishable` key (`sb_publishable_...`), validated by `BackendConfigValidator.kt` and Gradle checks. `check_static_hygiene.mjs` passed with **0 findings**.
- **Edge Function Auth & Limits:** `ai-proxy` JWT verification, RLS policies, rate limiting, account deletion flows, and prompt-injection/role-spoofing sanitization (`pandit.ts`) remain completely untouched.
- **Location Privacy:**
  - Foreground-only location (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`).
  - **No `ACCESS_BACKGROUND_LOCATION`.**
  - GPS Temple Discovery coordinates remain in-memory only and strictly separate from Panchangam city and future birth profiles.
  - All Haversine distances are now explicitly labeled **straight-line** / **సరళ రేఖ**.
- **No Unapproved Cloud Storage:** Zero Supabase tables, migrations, or storage buckets were created for birth profiles.

## 2. Privacy Classification of Future Birth Profile Data
A birth profile (`DOB + exact birth time + birthplace lat/lon + optional name`) is **sensitive personal data** (in combination, it can identify individuals and reveals cultural/religious practices).

| Risk | Mitigation (Phase 5B.2+) |
|---|---|
| Unintended cloud upload | **Local-only default.** Require explicit opt-in consent and dedicated privacy review before ever adding cloud sync. |
| Auto-backup leakage to third-party cloud backups | Exclude birth profile storage file from unencrypted Android Auto Backup (`backup_rules.xml` / `data_extraction_rules.xml`) in Phase 5B.2. |
| Device theft / local inspection | Prefer Android Keystore-backed encryption for persisted birth profile JSON (or note clearly if using app-private sandbox only). |
| Excessive PII forwarded to Gemini AI | Send **only derived astrological placements** (Lagna, Rashis, Nakshatra, Dasha) — **never** name, DOB, exact clock time, birthplace name, or lat/lon. Enforce allowlist stripping server-side in `ai-proxy` just like existing GPS stripping. |
| Cross-user caching of personal charts | Enforce `cacheTtlMs: 0` on any future `kundali_explain` backend task. |
| Confusing GPS with Birthplace | Opening Astrology/Kundali **never** calls `AndroidLocationProvider` or requests runtime location permission. |
| Prompt injection via `displayName` or notes | Never send `displayName` or free-text `notes` to AI prompts; bound and sanitize user question length (`≤ 800 chars`). |
| Sensitive content & fear-based outputs | Enforce non-medical / non-financial / non-fear-based disclaimer rules; integrate existing `task: "report"` flagging mechanism. |
| Right to erasure | One-tap single profile delete + "Delete All Birth Data" + include local birth profiles in existing account/data deletion guidance. |

## 3. Data Export / PDF Security
- Generate PDFs strictly on-device via Android `android.graphics.pdf.PdfDocument` (zero server upload, zero third-party cloud PDF APIs).
- Save/share only when the user explicitly taps Export/Share via Storage Access Framework / `FileProvider` share intent (`FLAG_GRANT_READ_URI_PERMISSION`).
- Never leave world-readable temporary PDFs on shared storage.

## 4. Security Verification Performed in Phase 5B.1
- Static hygiene check (`node .github/scripts/check_static_hygiene.mjs`): **passed (0 findings)**.
- JVM unit test suite: **50 suites, 275 tests, 0 failures**.
- Connected preview build (`compile_applet`): **succeeded**.
