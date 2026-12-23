# Shubhodayam — RC1 Physical Device QA Matrix

**Execution Status:** **NOT EXECUTED / PENDING** — This build environment has no physical Android devices, emulator, or ADB access. No manual/device test results are fabricated below. Every row must be executed and signed off by QA on real hardware before public Play Store production rollout.

---

## 1. Required Device Coverage

| Tier | OS / Form Factor | Representative Hardware | 16 KB Page Size | Status |
|---|---|---|---|---|
| Min API | Android 7.0 (API 24) | Older handset / emulator | N/A | **Not Executed** |
| Mid API | Android 12–13 (API 31–33) | Standard 6" phone (Samsung/Pixel/OnePlus) | N/A | **Not Executed** |
| Target API | Android 15–16 (API 35–36) | Pixel 8/9 or Android 16 emulator | **Required check** | **Not Executed** |
| OEM Battery | Android 13–15 (MIUI/OneUI/ColorOS) | Xiaomi/Samsung/Oppo handset | Optional | **Not Executed** |
| Large Screen | Foldable / Tablet (`Expanded`) | Pixel Tablet / Galaxy Tab | Optional | **Not Executed** |

---

## 2. Critical User Journey & RC1 Regression Checks

| ID | Feature / Scenario | Expected Result | Status |
|---|---|---|---|
| **QA-01** | Cold start & Home Dashboard (Offline / Airplane Mode) | Opens smoothly with cached Panchangam, festivals, devotional, poojas, and temples; no crash or endless spinner | **Not Executed** |
| **QA-02** | Telugu & English language switching | Strings, dates, calendar headings, and notifications switch cleanly; Telugu script renders without clipping | **Not Executed** |
| **QA-03** | **REL-001** WorkManager reminder survival | Morning, Rahu Kalam, Festival, Phase 4B, Phase 4C reminders fire, succeed, and schedule next day; survive force-stop/reboot/timezone change/DST | **Not Executed** |
| **QA-04** | **REL-002 / REL-003** Festival deduplication | Advance-day (eve/prep) alert does NOT suppress same-day alert; no duplicate notifications across schedulers | **Not Executed** |
| **QA-05** | **REL-004** Per-event `reminderTime` | Two personal events on same date with different custom times notify at their respective slots; blank falls back to global time | **Not Executed** |
| **QA-06** | **REL-005** Calendar accuracy | Ugadi, Shivaratri, Ekadashi, Guru Purnima, Navaratri, Durgashtami (Oct 19, 2026), Mahanavami, Dasara, Deepavali, Ratha Saptami render cleanly in Daily/Monthly/Yearly/Agenda | **Not Executed** |
| **QA-07** | **REL-006** Temple Discovery & Caution Dialog | Offline distance/bearing, search/filters, official `https://` link launch; Directions button shows caution dialog before handing off to Google Maps | **Not Executed** |
| **QA-08** | Pilgrimage Planner | Add/reorder/optimize stops, save notes, share bilingual itinerary, persist across app restart | **Not Executed** |
| **QA-09** | Devotional Library & Media3 Audio | Search, favorites, history, background audio playback notification, pause/resume/seek | **Not Executed** |
| **QA-10** | Pooja Guided Mode & Samagri Checklist | Resume session, `14sp–28sp` font scaling, keep-screen-on toggle, custom item add/reset, zero ads | **Not Executed** |
| **QA-11** | AI Vedic Pandit & Baby Names AI Report | Submit prompt (when backend live), verify response, tap flag/report icon -> submit `AiReportDialog` | **Not Executed** |
| **QA-12** | Live TV, Radio, News, Cricket | Online playback/scores & graceful offline/rate-limit (429) handling | **Not Executed** |
| **QA-13** | Accessibility & Theming | TalkBack focus/labels, `48.dp` touch targets, system font scale `200%`, Dark Mode contrast | **Not Executed** |
| **QA-14** | Ads Policy & Privacy | Debug uses test ads only; ads suppressed in reading, pooja, checklist, family, reminders, temples, planner, and audio flows | **Not Executed** |
| **QA-15** | Backup / Data Privacy | Uninstall & reinstall confirms local family/personal events/visits are excluded from cloud backup | **Not Executed** |
| **QA-16** | Upgrade from `versionCode = 1` to `2` | Preferences, family profiles, personal events (missing `reminderTime`), favorites, and planner survive upgrade seamlessly | **Not Executed** |
| **QA-17** | 16 KB Page-Size Runtime Launch | Signed build launches and runs Media3/DataStore/Graphics Path without `dlopen` alignment faults on 16 KB kernel | **Not Executed** |
