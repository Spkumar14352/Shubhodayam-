# Shubhodayam — Phase 5A.1 Physical Device QA Checklist

> **Honest Status:** **NOT EXECUTED.** No physical Android device, emulator, or ADB access exists in the cloud build container. All rows below must be executed on real hardware using the connected QA APK (`shubhodaya-connected-qa-apk`) or signed RC artifact before approving production rollout.

| # | Test Case | Expected Behavior | Status |
|---|---|---|---|
| 1 | Cold launch & Temple Sunrise splash | Single smooth splash animation, no duplicate system splash, no OS permission dialog covering splash | **NOT EXECUTED** |
| 2 | Telugu & English language switching | All new Phase 5A.1 Privacy & Data labels, dialogs, and buttons render cleanly in `te` and `en` | **NOT EXECUTED** |
| 3 | Contextual notification permission | Prompt appears only when enabling reminders or completing onboarding — never on cold launch | **NOT EXECUTED** |
| 4 | Official legal & support links | Privacy Policy, Terms, Support, Data Deletion, and Email (`prodxstoresupport@gmail.com`) open reliably | **NOT EXECUTED** |
| 5 | Account & Data Deletion (cloud + local) | Confirmation checkbox gates submit; disposable account deletes cleanly (`200`); `207` partial shows retry; session cleared | **NOT EXECUTED** |
| 6 | Clear Local Data Only | Clears on-device profiles/events/notes/preferences without touching cloud account | **NOT EXECUTED** |
| 7 | Live TV connected status & playback | Displays accurate `LIVE` / `OFFLINE` / error states from deployed `live-status` function | **NOT EXECUTED** |
| 8 | AI Pandit & content report | Sends prompt via `ai-proxy`, submits report via `AiReportDialog`, respects `429` limits gracefully | **NOT EXECUTED** |
| 9 | Cricket live proxy | Loads data via `cricket-proxy` with redirect-disabled client and graceful offline fallback | **NOT EXECUTED** |
| 10 | WorkManager reminder delivery | Daily, festival (`offset_2`, `offset_1`, `offset_0`), and per-event reminders fire without duplicates across Doze/OEM battery saving | **NOT EXECUTED** |
| 11 | Temple Discovery & Directions caution | Distance calculation works with zero GPS permissions; caution dialog appears before opening external Maps | **NOT EXECUTED** |
| 12 | 16 KB page-size runtime, dark mode, TalkBack & 200% font scale | No native crash on 16 KB kernel; accessible contrast, touch targets (`>= 48dp`), and scaling across API 24–36 | **NOT EXECUTED** |
| 13 | Reinstall backup behavior | Local family profiles & personal events excluded from cloud backup (`backup_rules.xml`) | **NOT EXECUTED** |
