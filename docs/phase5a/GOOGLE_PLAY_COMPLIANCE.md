# Shubhodayam — Google Play Compliance Audit (RC1)

**Target API Level:** `36` (Android 16) | **Min API Level:** `24` (Android 7.0) | **App Title:** `Shubhodaya` (10 chars, `<= 30`, no emoji/ALL CAPS/buzzwords).  
**Overall Readiness:** **Code-Level Compliant; Console & Hosted Policy Items Pending Owner Action.**

| Policy Area | Requirement | RC1 Evidence / Status | Action Needed |
|---|---|---|---|
| **Target API Level** | New apps/updates must target API 36 (Android 16) | `targetSdk = 36`, `compileSdk = 36.1` (**PASS**) | None |
| **16 KB Memory Page Size** | Required for apps with native `.so` targeting API 35+ (Feb 1, 2027 deadline) | All 8 `.so` files in `app-debug.apk` are stored uncompressed with `PT_LOAD` `0x4000` (16 KB) alignment (**STATIC PASS**) | Execute runtime launch test on 16 KB device/emulator |
| **Permissions & Privacy** | Least privilege; no broad storage, SMS, contacts, or exact alarms | Static grep passed: **0** disallowed permissions (`READ_MEDIA_*`, `READ_EXTERNAL_STORAGE`, `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, GPS) (**PASS**) | None |
| **AI-Generated Content Policy** | Safety guardrails + mandatory in-app report/flag button + Data Safety disclosure | `AiPanditSubScreen` (`ai_pandit_report_btn_*`) and `BabyNamesScreen` (`baby_ai_report_btn`) expose `AiReportDialog` backed by `ai-proxy` `task: "report"` with idempotent `clientReportId` (**CODE PASS**) | Verify live report submission on Supabase; accurately disclose external AI processing in Data Safety |
| **Advertising (AdMob) Policy** | Test IDs in debug; no accidental-click interference; respect spiritual reading flows | Debug locked to official Google sample test publisher `ca-app-pub-3940256099942544/...`; ads suppressed in reading/pooja/checklist/family/reminder/temple/planner/audio screens (**PASS**) | Configure production AdMob IDs & `app-ads.txt` on developer domain before production |
| **Closed Testing Rule** | Personal developer accounts created on/after Nov 13, 2023 must run 12 testers opted in continuously for 14 days before Production | Process requirement outside codebase (**PENDING**) | Complete in Play Console if using a personal account |
| **Data Safety & Privacy Policy** | Accurate Data Safety form + publicly hosted HTTPS Privacy Policy URL matching in-app link + Account Deletion | Official URLs (`https://shubhodayam.prodxstore.com/privacy-policy`, `/terms`, `/support`, `/data-deletion`), `prodxstoresupport@gmail.com`, and in-app **Delete Account & Data** implemented in **Phase 5A.1** (**CODE PASS; CONSOLE & LIVE DEPLOY PENDING**) | Update web `data-deletion` page if needed, deploy `delete-account` Edge Function, and complete Play Console Data Safety form |
| **Health / Medical Disclaimer** | Vratham/fasting content must not make medical claims | Cultural/spiritual non-medical disclaimers included in Vratham catalog (**PASS**) | Verify in Telugu & English during device QA |
| **Location / Navigation Honesty** | Do not mislead users with unverified map pin accuracy | Removed unsupported `1500m` default; added caution `AlertDialog` before launching external Directions (**PASS**) | Field-survey entrance pins when capacity allows |
| **Dynamic Code Loading (DCL)** | No downloading external `.dex`/`.jar`/`.so` | None present (**PASS**) | None |
| **Backup / Local Data** | Family profiles & personal events stay private | `backup_rules.xml` & `data_extraction_rules.xml` allowlist only `shubhodaya_user_prefs.xml` (**PASS**) | Confirm after reinstall on device |
