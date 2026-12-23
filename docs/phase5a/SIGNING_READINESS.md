# Shubhodayam — Signing Readiness Checklist

**Status:** **NOT EXECUTED / BLOCKED (Missing Production Upload Keystore)**  
**Constraint Enforced:** `signingConfigs` and `signingConfig` assignments in `app/build.gradle.kts` were **preserved untouched**. No production keystore or password was generated, modified, or committed to the repository.

---

## 1. Current Signing Configuration (`app/build.gradle.kts`)

The `release` signing config reads credentials exclusively from environment variables:

| Environment Variable | Purpose | Default / Behavior if Missing |
|---|---|---|
| `KEYSTORE_PATH` | Path to upload `.jks` keystore file | Defaults to `${rootDir}/my-upload-key.jks` (not present in repo/container) |
| `STORE_PASSWORD` | Keystore password | `null` (release signing fails without it) |
| `KEY_ALIAS` | Upload key alias | Defaults to `"upload"` |
| `KEY_PASSWORD` | Key password | `null` (release signing fails without it) |

The `debugConfig` signing config uses `debug.keystore` when supplied, otherwise Android Gradle default debug signing. **Debug APK must NEVER be uploaded to Google Play.**

---

## 2. Required Owner Actions Before Signed RC1 Build

1. **Generate or locate upload keystore** (outside Git repository) using `keytool -genkey -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload`.
2. **Store offline encrypted backup** of the keystore and passwords in a password manager / HSM.
3. **Configure GitHub Actions repository secrets** (never commit to git):
   - `UPLOAD_KEYSTORE_BASE64` (`base64 -w 0 upload-keystore.jks`)
   - `STORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
   - `ADMOB_APP_ID`, `ADMOB_BANNER_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, `ADMOB_NATIVE_UNIT_ID`
   - `PRIVACY_POLICY_URL`, `SUPPORT_EMAIL`
4. **Enroll in Google Play App Signing** on first upload (Google holds the final app signing key; your `.jks` is the upload key).
5. **Verify SHA-256 fingerprint** of signed AAB/APK via `apksigner verify --print-certs` and `keytool -printcert -jarfile app-release.aab`.
6. **Confirm Play App Signing SHA-1 / SHA-256** match any OAuth/Firebase configurations if enabled later.
