# Shubhodayam — Phase 5A.1 Privacy & Compliance Report

**Application ID:** `com.spk.shubhodaya`  
**Target API:** `36` | **Min API:** `24`  
**Support Email:** `prodxstoresupport@gmail.com`

---

## Hosted Official Legal & Support URLs (Integrated in App & BuildConfig)

| Resource | Configured URL | In-App Surface |
|---|---|---|
| **Official Website** | `https://shubhodayam.prodxstore.com` | About dialog |
| **Privacy Policy** | `https://shubhodayam.prodxstore.com/privacy-policy` | `More > Settings > Privacy & Data`, Privacy dialog **Open Online** |
| **Terms of Use** | `https://shubhodayam.prodxstore.com/terms` | `More > Settings > Privacy & Data` |
| **Support & Help** | `https://shubhodayam.prodxstore.com/support` | `More > Settings > Privacy & Data`, About dialog |
| **Data Deletion Info** | `https://shubhodayam.prodxstore.com/data-deletion` | `More > Settings > Privacy & Data` |
| **Support Email** | `prodxstoresupport@gmail.com` | `More > Settings > Privacy & Data`, About dialog |

All URLs are validated with `BackendConfigValidator.validateHttpsExternalUrl()` and `validateSupportEmail()` before launching external intents.

---

## Google Play Account & Data Deletion Compliance

- **In-App Deletion:** Implemented at `More > Settings > Privacy & Data > Delete Account & Data`, invoking `POST /functions/v1/delete-account` with `{ "confirm": true }` and offering a separate **Clear Local Data Only** option.
- **Website `data-deletion` Update Required (Owner Action):** Confirm `https://shubhodayam.prodxstore.com/data-deletion` explicitly lists:
  1. The in-app path (`More > Settings > Privacy & Data > Delete Account & Data`).
  2. The email fallback option (`prodxstoresupport@gmail.com`) for users who uninstalled the app or cannot sign in.
  3. Clear description of deleted vs anonymized retained records (`account_deletion_audit` retains zero PII) and expected processing timeframe.
- **Play Console Data Safety Form (Owner Action):** Disclose AI prompt processing via `ai-proxy`, AdMob advertising identifiers, optional account/auth handling, and submit the hosted `data-deletion` URL in the Data Deletion section.
- **Permissions & Backup:** Zero GPS, zero broad storage, zero SMS/contacts, zero exact-alarm permissions. Local family profiles, personal events, notes, and plans remain excluded from cloud backup via `backup_rules.xml`.
- **AI Safety & Non-Medical Disclaimers:** In-app `AiReportDialog` and cultural/non-medical Vratham disclaimers remain active.
- **Launch UX:** Automatic `POST_NOTIFICATIONS` prompt removed from `MainActivity.onCreate()`; requested contextually only.
