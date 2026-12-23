# Shubhodayam — Phase 4E Device QA Checklist

> **Execution Status:** **Not Executed** — No physical Android device, ADB, or interactive emulator control is available in this cloud build container. Complete this checklist on real hardware before public Play Store release.

| # | Test Scenario | Target OS / Device | Expected Outcome | Status |
|---|---|---|---|---|
| 1 | Cold install & first launch (Telugu / English) | Android 14–16 (API 34–36) | Home renders cleanly in Temple Teal & Gold; no crashes or blank states | **Not Executed** |
| 2 | Low-API compatibility check | Android 7.0–9.0 (API 24–28) | Desugared `java.time`, notifications, WebView, and audio service run without crash | **Not Executed** |
| 3 | Temple Directory search & filters | Compact & Tablet | District, Category, Deity, Radius, State, Favorites, Visited, and aliases filter smoothly | **Not Executed** |
| 4 | Recently Viewed history & Clear History | Any | Opening temples populates horizontal MRU strip; Clear History empties it persistently | **Not Executed** |
| 5 | Temple Detail cross-links | Any | Tapping linked prayer opens Devotional Reader; tapping Pooja Guide opens Pooja Detail | **Not Executed** |
| 6 | Map / Directions / Official Portal intents | Device with & without Maps app | Opens `geo:` pin or HTTPS fallback; no crash when handler missing | **Not Executed** |
| 7 | Pilgrimage Planner date validation & share | Any | Rejects `2027-02-30`; share dialog defaults `Include private notes` unchecked | **Not Executed** |
| 8 | Pilgrimage Visit Reminder → Calendar | Any | Button adds deterministic Calendar/Reminder entry without duplicating | **Not Executed** |
| 9 | Lock-screen notification privacy | Locked device | Personal events & morning horoscope display generic placeholder only | **Not Executed** |
| 10 | DST & timezone change resync | Toggle TZ / clock | All 4 daily self-rescheduling workers reschedule cleanly via `BootAndTimeChangeReceiver` | **Not Executed** |
| 11 | Ad suppression verification | Debug build | Interstitials never interrupt Devotional, Pooja, Family, Reminders, Temples, Planner, or Audio | **Not Executed** |
| 12 | TalkBack, font scaling (130%–200%), & dark mode | Accessibility ON | Touch targets ≥ 48dp, legible Telugu/English text, no clipping | **Not Executed** |
| 13 | Offline airplane-mode run | Airplane Mode | Panchangam, Calendar, Devotional, Pooja, Temple Directory, and Planner operate fully offline | **Not Executed** |
| 14 | Media3 background audio playback | Background / screen off | Foreground service notification controls play/pause/stop reliably | **Not Executed** |
| 15 | Signed release build smoke test | Production keystore + real AdMob | R8-shrunk APK/AAB launches with valid production config and zero debug test IDs | **Not Executed** |
