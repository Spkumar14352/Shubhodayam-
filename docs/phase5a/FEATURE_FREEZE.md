# Shubhodayam — RC1 Feature Freeze Statement

**Effective Date:** Phase 5A (`1.0.0-rc1`, `versionCode = 2`)  
**Policy:** No new user-facing feature modules or unrelated architectural changes are permitted between RC1 and public v1.0.0 release. Only defect fixes, security corrections, accessibility refinements, performance improvements, and release preparation changes are accepted.

## Frozen Feature Scope (22 Modules)

1. Daily Panchangam & Muhurthams (location-aware sunrise, sunset, tithi, nakshatram, yogam, karanam, Rahu Kalam, Yamagandam, Gulika Kalam)
2. Telugu Calendar (`Daily`, `Monthly`, `Yearly`, `Agenda` views + `CalendarPanchangCache`)
3. Horoscope (daily rashifal views)
4. Festival Calendar & Companion (19 companion entries, rolling lunar calculations)
5. Devotional Library (23 offline bilingual entries, 8 categories, 10 deities, search, favorites, history, daily card)
6. Pooja Vidhanam (14 offline guides, Guided Pooja Mode)
7. Samagri Checklist (required/optional items, custom items, search, export)
8. Vratham Library (10 cultural observances with non-medical disclaimers)
9. AI Vedic Pandit (`ai-proxy` Edge Function + in-app report/flag mechanism)
10. Cricket (`cricket-proxy` Edge Function + offline fallback)
11. Live TV (`live-status` Edge Function + configured YouTube channels)
12. Telugu Radio (Media3 audio playback infrastructure)
13. News (bilingual feed & offline fallback)
14. Numerology & Calculators (including Baby Names, Grahanam, Shubhalekha)
15. Family Profiles (local-only `More → My Family`)
16. Personal Events (local-only recurring events + per-event `reminderTime` added strictly to close `REL-004`)
17. Reminder Center (WorkManager scheduling, OS status check, festival subscriptions, bounded delivery log)
18. Home Dashboard Customization (section order/visibility toggles)
19. Temple Discovery (24 offline AP/TG temples, Haversine distance/bearing, NFC search & filters, caution dialog added strictly to close `REL-006`)
20. Pilgrimage Planner (multi-stop straight-line route optimizer & bilingual share export)
21. Home Screen Widgets (privacy-safe opt-in event display defaulting to `false`)
22. AdMob Integration (test IDs strictly enforced in debug builds; ads suppressed in reading/pooja/family/reminder/temple/planner/audio flows)

## Excluded From RC1 (Deferred Post-v1.0.0)

- Live GPS tracking / background location services
- Cloud sync of family profiles, personal events, favorites, or pilgrimage plans
- Exact-alarm (`SCHEDULE_EXACT_ALARM`) reminders
- New temple entries beyond the frozen 24 AP/TG catalog
- Phase 5B expansion work
