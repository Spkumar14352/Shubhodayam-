# Shubhodayam — RC1 Release Configuration

**File Audited:** `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `.env.example`, `.github/workflows/android.yml`

## 1. Application Identity & SDK Matrix

| Property | Value |
|---|---|
| `applicationId` | `com.spk.shubhodaya` |
| `versionCode` | `2` |
| `versionName` | `1.0.0-rc1` |
| `minSdk` | `24` (Android 7.0) |
| `targetSdk` | `36` (Android 16 — meets Google Play Aug 2026 requirement) |
| `compileSdk` | `36.1` |
| `isCrunchPngs` (release) | `false` |
| `isMinifyEnabled` (release) | **`false`** (intentionally disabled until physical-device QA validates shrunk builds) |

## 2. R8 / ProGuard Status (REL-007 Clarification)

Previous Phase 4E documentation inaccurately referred to an "R8-shrunk APK/AAB". In reality, `app/build.gradle.kts` keeps `isMinifyEnabled = false` on `release`.
- **RC1 Decision:** Leave `isMinifyEnabled = false` so no unverified code-stripping crash can occur without device QA.
- **Readiness Prepared:** `app/proguard-rules.pro` now contains curated keep rules for `kotlinx.serialization`, `BuildConfig`, `FestivalData` / data models, WorkManager workers, Media3, AdMob, and Retrofit/OkHttp so post-RC1 shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) can be safely enabled and device-tested in a future milestone.

## 3. Secrets & BuildConfig Placeholders

Secrets are managed via environment variables / Gradle properties (never `local.properties` or committed files) and ignored from `.env` leaks via `secrets.ignoreList`:

- **Public/Optional Runtime Endpoints:** `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `LIVE_STATUS_URL`, `AI_PROXY_URL`, `CRICKET_PROXY_URL`, `PRIVACY_POLICY_URL`, `SUPPORT_EMAIL`.
- **Release AdMob:** `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, `ADMOB_NATIVE_UNIT_ID`.
- **Debug AdMob:** Hard-locked to official Google sample test publisher IDs (`ca-app-pub-3940256099942544/...`); production IDs are ignored in debug builds.
- **Server-Only Secrets (Strictly `""` in Release APK):** `GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY` are explicitly forced to empty strings in `buildTypes.release`.

## 4. Backup & Data Extraction Rules

- `backup_rules.xml` and `data_extraction_rules.xml` allowlist **only** `shubhodaya_user_prefs.xml`.
- Local family profiles, personal events, devotional favorites/history, pooja checklists, temple visits, and pilgrimage plans stay strictly on-device and excluded from Android cloud backup / device-to-device transfer.

## 5. CI/CD Pipeline (`.github/workflows/android.yml`)

- **`build-and-test` job:** Checks out repo, configures JDK 25/21 + Android SDK 36.1, enforces disallowed-permission and hardcoded-secret checks, builds debug APK with SHA-256 checksum, runs unit/Robolectric tests, runs `lintDebug`, runs `node --test supabase/tests/backend_contracts.test.mjs`, saves dependency tree snapshot, and uploads artifacts (14 days retention).
- **`release-candidate` job:** Runs only on `release/**`, branch `release`, or manual `workflow_dispatch` with `build_release_candidate=true`. Checks for signing secrets (`UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); skips gracefully if absent, decodes keystore with `chmod 600` and `trap rm`, builds `:app:bundleRelease :app:assembleRelease :app:lintRelease`, records SHA-256 checksums, and uploads for manual review. **No automatic Google Play publishing exists.**
