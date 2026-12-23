# Shubhodayam — Phase 5A.1 Release Blocker Register

| ID | Severity | Area | Description | Owner | Status |
|---|---|---|---|---|---|
| **BLK-001** | Critical | Release Signing | Production upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) not available in build environment; signed `app-release.aab`/`app-release.apk` and `lintRelease` cannot be produced here | Release Owner | **Open / Blocked** |
| **BLK-002** | Critical | Live Backend Deploy | Migration `20261223000000_phase5a1_account_deletion.sql` and Edge Functions `live-status` & `delete-account` are not yet deployed to `vdumcpaxmdgjzmfxeplu`; live authenticated smoke tests (`ai-proxy`, `cricket-proxy`, `live-status`, `delete-account`, `403`, `429`) are pending | Backend Owner | **Open / Pending** |
| **BLK-003** | Critical | Physical Device QA | Real-device testing across API 24–36 (splash, deferred notification prompt, deletion flow, Live TV, reminders/Doze, TalkBack, 200% font scale, 16 KB page-size runtime) not executed | QA Owner | **Open / Pending** |
| **BLK-004** | High | Play Console & Web Sync | Update `https://shubhodayam.prodxstore.com/data-deletion` to mirror in-app + email deletion path; complete Play Console Data Safety form, Content Rating, production AdMob IDs / `app-ads.txt`, and `12 testers × 14 days` closed test (if personal account) | Product Owner | **Open / Pending** |
| **BLK-005** | High | GitHub Sync & CI | Push Phase 5A.1 changes to `Spkumar14352/Shubhodayam-` and verify remote Actions run including connected QA artifact (`shubhodaya-connected-qa-apk`) with real `SUPABASE_ANON_KEY` | Release Owner | **Open / Pending** |
| **BLK-006** | Low | GIS Field Verification | Field-surveyed entrance pins for 24 AP/TG temples remain pending (mitigated by in-app caution dialog before external Maps launch) | Content Owner | **Accepted with Mitigation** |

---

## Resolved in Phase 5A.1 (No Longer Blockers)
- **Hosted Legal & Support URLs Missing:** Resolved — official URLs (`https://shubhodayam.prodxstore.com/...`) and `prodxstoresupport@gmail.com` are now wired into `BuildConfig`, `.env.example`, CI, Settings (`Privacy & Data`), and About dialog.
- **No In-App Account Deletion Flow:** Resolved in code — `delete-account` Edge Function, anonymized audit migration, `AccountDeletionRepository`, and `DeleteAccountAndDataDialog` implemented and unit/contract tested (pending live deploy under `BLK-002`).
- **Notification Prompt Obscuring Splash:** Resolved — removed automatic `requestNotificationPermissionIfNeeded()` from `MainActivity.onCreate()`.
- **Permissive Backend URL/Key Handling:** Resolved — strict `BackendConfigValidator`, redirect-disabled clients, and UUID placeholder rejection in Gradle.
