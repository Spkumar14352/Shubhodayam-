# Shubhodayam — Phase 5A.1 Connected QA Test Report

**Build Target:** Debug APK (`app/build/outputs/apk/debug/app-debug.apk`)  
**Version:** `1.0.0-rc1` (`versionCode = 2`)  
**Base Commit:** `2f93a273d3eb6b51a98cb94d8866faddd6dcfd80`

---

## Executed Automated Tests (Verified in Build Container)

| Suite / Command | Result | Details |
|---|---|---|
| `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS** | **45 suites / 235 tests**, `0 failures`, `0 errors`, `0 skipped` |
| `node --test supabase/tests/backend_contracts.test.mjs` | **PASS** | **8 / 8 passed**, `0 failed` (includes `delete-account` & migration contracts) |
| `./gradlew :app:lintDebug --no-daemon` | **PASS** | **0 errors**, `127 warnings`, `1 hint` |
| `./gradlew :app:assembleDebug --no-daemon` | **PASS** | `33,586,192 bytes` (`32.03 MiB`), `SHA-256: ef34d48c2c85cfcd3b79458c354329daa14860b3033d1aa350d27279a160b926` |
| APK Native Library & Manifest Check | **PASS** | `8` uncompressed `.so` files, `1` Activity (`.MainActivity`), `0` disallowed permissions |

### Regression Suites Updated/Added in Phase 5A.1
- **Added:** `app/src/test/java/com/example/phase5a1/Phase5A1SecurityAndDeletionTest.kt`
- **Updated:** `Phase3_1ReleaseCandidateTest.kt`, `Phase3SecurityAndRegressionTest.kt`, `RepositoryHardeningTest.kt`, `LiveStatusTest.kt` (now assert approved origin `https://vdumcpaxmdgjzmfxeplu.supabase.co` and valid synthetic `sb_publishable_*` key format).
- **Extended:** `supabase/tests/backend_contracts.test.mjs` (validates `delete-account` JWT derivation, `confirm: true`, `403` cross-user rejection, `207` partial failure, anonymized audit table, and RPC privilege revocation).

### Known Non-Fatal Warning
- `PrivacyAndDataDialogs.kt:179`: `Icons.Filled.HelpOutline` deprecation warning (non-fatal; candidate for `Icons.AutoMirrored.Filled.HelpOutline` in a future cleanup).

---

## Live Connected HTTP Tests (PENDING — Not Executed)

Because `supabase` CLI and live `SUPABASE_*` secrets are not present in this container, none of the following live network calls were fabricated or executed:

| Live Check | Target | Status |
|---|---|---|
| Live `ai-proxy` chat & content report | `POST /functions/v1/ai-proxy` | **PENDING** |
| Live `cricket-proxy` match fetch | `GET /functions/v1/cricket-proxy` | **PENDING** |
| Live `live-status` YouTube channel status | `POST /functions/v1/live-status` | **PENDING** |
| Live `delete-account` disposable account test | `POST /functions/v1/delete-account` | **PENDING** |
| Cross-user `403` & rate-limit `429` live probe | Deployed Edge Functions | **PENDING** |
| Connected QA CI build with GitHub Secrets | `.github/workflows/android.yml` (`shubhodaya-connected-qa-apk`) | **PENDING** |
