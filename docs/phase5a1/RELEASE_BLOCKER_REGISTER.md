# Shubhodayam — Phase 5A.1 Release Blocker Register

| ID | Severity | Area | Description | Owner | Status |
|---|---|---|---|---|---|
| **BLK-001** | Critical | Release Signing | Production upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) not available in build environment | Release Owner | **Open / Blocked** |
| **BLK-002** | Critical | Live Backend Deploy | Migration `20261223000000_phase5a1_account_deletion.sql` and Edge Functions `live-status` & `delete-account` are **NOT** yet deployed to `vdumcpaxmdgjzmfxeplu` (live endpoint currently returns `NOT_FOUND`) | Backend Owner | **Open / Pending** |
| **BLK-003** | Critical | Physical Device QA | Real-device/emulator QA (including screenshots/recordings of the fixed Temple Sunrise splash across fresh install, cold/warm/offline launch, API 24–36, dark/light modes, reduced motion, notification permission timing, and Greeting Card / WhatsApp / Sharesheet / Gallery sharing on real hardware) not executed | QA Owner | **Open / Pending** |
| **BLK-004** | High | AI Studio Secret Config | `SUPABASE_ANON_KEY` in the AI Studio Secrets panel currently holds a `service_role` JWT (intentionally rejected on connected/release builds); replace with public `anon` or `sb_publishable_*` key and rotate `service_role` if exposed | Product Owner | **Open / Action Required** |
| **BLK-005** | High | Play Console & Web Sync | Update `https://shubhodayam.prodxstore.com/data-deletion` to mirror in-app + email deletion path; complete Data Safety form, Content Rating, production AdMob IDs / `app-ads.txt`, and closed testing (if personal account) | Product Owner | **Open / Pending** |
| **BLK-006** | High | GitHub Sync & CI | Push updated Phase 5A.1 fixes to `Spkumar14352/Shubhodayam-` and verify remote Actions run including connected QA artifact | Release Owner | **Open / Pending** |
| **BLK-007** | Low | GIS Field Verification | Field-surveyed entrance pins for 24 AP/TG temples remain pending (mitigated by in-app caution dialog) | Content Owner | **Accepted with Mitigation** |

---

## Resolved in This Revision
- **P0 Greeting Card Image Sharing Failure (`FIX-SHARE-001`):** Fixed — added restricted `<cache-path name="shared_greetings" path="greetings/" />` and `<files-path name="saved_greetings" path="greetings/" />` to `file_paths.xml` while preserving `images/`, eliminated duplicate bitmap/file creation on Share, moved rendering/photo decoding/file I/O off the main thread, saved permanent `My Creations` under `filesDir/greetings/`, added `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` on intents & choosers, added compression/non-zero/URI readability checks, added bilingual Telugu/English error handling & sanitized logging, and replaced obsolete `com.aistudio.shubhodaya*` Play Store URLs with `com.spk.shubhodaya`.
- **App-Wide Sharing Audit Hardening:** Added `ClipData` URI grants, non-Activity flags, file validation, compression/MediaStore cleanup, and off-main-thread export to Panchang Cards (`PanchangSharePreviewBottomSheet`, `PanchangShareCardGenerator`), Shubhalekha Invitations (`InvitationExport`), and Calendar `.ics` export (`CalendarExport`). All text-share flows (Horoscope, Temples, Devotional, Festivals, Poojas, Radio, News, Tools) remain preserved.
- **Delete-Account Ordering Flaw:** Fixed — `auth.admin.deleteUser` is strictly blocked unless `dataDeleted === true`; data cleanup failures return retryable HTTP `503` without deleting the account.
- **Delete-Account Missing `config.toml` Gateway JWT Flag:** Fixed — added `[functions.delete-account] verify_jwt = true`.
- **Android 404/503/207 Handling & Token Preservation:** Fixed — added `FUNCTION_NOT_DEPLOYED`, `stage`/`retryable` parsing, and strict session preservation on any non-`Success` outcome.
- **Temple Sunrise Splash Visibility Defects:** Fixed — added `themes.xml` `windowBackground`, gated system splash removal on Compose frame 1 with `setOnExitAnimationListener`, deferred Home composition & `AdsManager.initializeAndRequestConsent`, added bounded `1850ms` safety timeout, matched system bars, and applied safe-area insets.
