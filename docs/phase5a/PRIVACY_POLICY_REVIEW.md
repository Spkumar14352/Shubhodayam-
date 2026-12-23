# Shubhodayam — Privacy Policy Review (RC1)

**Status:** **HOSTED & WIRED IN PHASE 5A.1** — Official URLs (`https://shubhodayam.prodxstore.com/privacy-policy`, `/terms`, `/support`, `/data-deletion`) and `prodxstoresupport@gmail.com` are now wired into `app/build.gradle.kts`, `.env.example`, CI, `More > Settings > Privacy & Data`, and the About dialog. See `docs/phase5a1/PRIVACY_COMPLIANCE_REPORT.md` for current status and owner checklist.

---

## Mandatory Privacy Policy Sections Before Play Store Submission

1. **Identity & Contact:** Developer/publisher legal name, app name (`Shubhodayam` / `Shubhodaya`), package ID (`com.spk.shubhodaya`), and monitored public support email (`prodxstoresupport@gmail.com`).
2. **Local-Only Personal Data:** State clearly that family profiles, personal events, custom reminder times, favorites, checklists, temple notes, and pilgrimage plans stay strictly on-device and are excluded from cloud backup (`backup_rules.xml` allowlist).
3. **Zero Location / Zero Broad Storage Permissions:** Note that temple distances use user-selected reference cities (no GPS permissions) and reminders do not request exact-alarm permissions.
4. **AI Features Disclosure:** Explain that prompts entered in AI Vedic Pandit and Baby Names AI are transmitted over HTTPS via Supabase Edge Function (`ai-proxy`) to an external generative AI provider solely to return responses; warn users not to share sensitive personal, medical, or financial information; document the in-app report/flag feature (`AiReportDialog`).
5. **Advertising (AdMob):** Disclose Google Mobile Ads SDK collection of advertising identifiers/app interactions for ad delivery, analytics, and fraud prevention; link Google's advertising privacy policy.
6. **External Links & Embedded Media:** Explain that official temple links, YouTube Live TV streams, and external Maps/Directions launch third-party services governed by their own privacy policies.
7. **Cultural & Non-Medical Disclaimers:** Clarify that Panchangam, horoscope, numerology, and Vratham content are for cultural, educational, and devotional purposes only and do not constitute medical, legal, or financial advice.
8. **Data Retention & Deletion Requests:** Document the Phase 5A.1 in-app **Account & Data Deletion** flow (`More > Settings > Privacy & Data > Delete Account & Data`, backed by `delete-account` Edge Function + standalone **Clear Local Data Only** option) and mirror it plus `prodxstoresupport@gmail.com` fallback on `https://shubhodayam.prodxstore.com/data-deletion`.
9. **Children's Privacy:** Confirm the app is not targeted at children under 13.
10. **Effective Date & Update Notice:** Include a version date and update mechanism.
