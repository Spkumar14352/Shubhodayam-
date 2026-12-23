# Shubhodayam — Phase 5A.1 Security Verification

**Scope:** Android client configuration, network clients, Edge Function authorization, account deletion safety, secrets hygiene, and manifest permissions.

---

## Verified Controls (Automated & Static)

| Security Control | Implementation | Verification |
|---|---|---|
| **Exact Approved Supabase Origin** | `BackendConfigValidator` enforces exact host `vdumcpaxmdgjzmfxeplu.supabase.co`, port `443`, `https://` only, no credentials/query/fragment | `Phase5A1SecurityAndDeletionTest` (**PASS**) |
| **Strict Edge Function Path Allowlist** | Exact paths only: `ai-proxy`, `cricket-proxy`, `live-status`, `delete-account` | `Phase5A1SecurityAndDeletionTest` (**PASS**) |
| **Redirect Disabled on Auth Requests** | All Supabase repositories/AI services use `createNoRedirectClient()` (`followRedirects(false)`, `followSslRedirects(false)`) to prevent Authorization header leakage | Code audit & unit tests (**PASS**) |
| **Client Key Classification** | Accepts only `sb_publishable_*` or legacy `anon` JWTs; rejects `sb_secret_*`, `service_role`/`admin` JWTs, `AIzaSy*`, `sk-*`, `ghp_*`, `AKIA*`, UUID/placeholders in both Gradle and runtime | `Phase5A1SecurityAndDeletionTest`, `app/build.gradle.kts` (**PASS**) |
| **Self-Only Account Deletion** | `delete-account` derives `userId` exclusively from verified JWT, rejects cross-user IDs (`403`), requires `confirm === true`, rate-limits `delete_account` scope | `backend_contracts.test.mjs` (**8/8 PASS**) |
| **No PII in Deletion Audit** | `account_deletion_audit` stores zero `user_id`, email, or IP; RLS enabled; `service_role` only | `backend_contracts.test.mjs` (**PASS**) |
| **Privileged RPC Isolation** | `delete_user_account_data(uuid)` revokes `public`, `anon`, `authenticated`; grants `service_role` only | `backend_contracts.test.mjs` (**PASS**) |
| **External Legal/Email Link Validation** | `validateHttpsExternalUrl()` and `validateSupportEmail()` prevent unsafe intent schemes | `Phase5A1SecurityAndDeletionTest` (**PASS**) |
| **Zero Secret Leakage in CI Manifest** | `.github/workflows/android.yml` generates secret-free `build-manifest.json` | Workflow review (**PASS**) |
| **Least-Privilege Android Manifest** | Only `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | APK manifest dump (**PASS**) |
| **Cloud Backup Exclusion** | Local family profiles, personal events, notes, and plans remain excluded from cloud backup via `backup_rules.xml` allowlist | Existing Phase 4C–5A audit (**PASS**) |

---

## Remaining Security Verification (Requires Live Backend / Device)

- Live JWT verification, cross-user `403` test, and `429` rate-limit verification against deployed `vdumcpaxmdgjzmfxeplu` Edge Functions (**PENDING**).
- Live TLS/network interception inspection on physical Android device (**NOT EXECUTED**).
- Production signing keystore hygiene and `lintRelease` execution (**BLOCKED** — keystore absent in container).
