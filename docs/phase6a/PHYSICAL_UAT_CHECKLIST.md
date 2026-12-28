# Phase 6A — Physical Device UAT Checklist

> **STATUS: NOT EXECUTED.** No physical device or emulator is available in the build container. Complete every item on real Android hardware before Google Play public launch. Never click live production ads.

## Environment Matrix
- [ ] Android 7–9 (API 24–28) low-RAM device
- [ ] Android 12–13 (API 31–33) runtime notification & photo picker check
- [ ] Android 14–16 (API 34–36) edge-to-edge, foreground service, and 16 KB page-size device (if available)

## Functional & UX Flows
- [ ] **Fresh Install:** Onboarding, default Telugu/English selection, offline Home render without blocking on network/AdMob
- [ ] **Upgrade Install:** Upgrade from previous Play/RC build preserves `shubhodaya_user_prefs.xml` & encrypted birth profiles without crash or silent reset
- [ ] **Cold & Warm Startup:** Single seamless Temple Sunrise splash; zero ad or permission dialogs over splash; warm launch skips brand overlay
- [ ] **Offline Launch:** Airplane mode loads Panchangam, Telugu Calendar, Festivals, Pooja, Vrathams, Devotional, Temples, Kundali, Dasha, Compatibility, and offline AI Pandit guidance cleanly
- [ ] **Language & Theme:** Full Telugu & English readability (no truncated chips/headers), Light & Dark themes, `48.dp` touch targets
- [ ] **Permissions:** `POST_NOTIFICATIONS` prompted politely when enabled; foreground location requested ONLY on user tap in Nearby Temples; manual city picker works when denied
- [ ] **Photo Picker, Sharing & Saving:** Greeting card & Shubhalekha photo selection via Android Photo Picker (no storage permission prompt), WhatsApp/Sharesheet share, Save to Gallery, smooth scrolling in My Creations thumbnails
- [ ] **Live TV & Radio:** Official YouTube player playback without overlaid ads; Radio foreground media notification & play/pause/stop; interrupted-audio suppression of interstitials
- [ ] **General & Personalized AI Pandit:** General Q&A works; Personalized mode defaults consent `OFF`, displays exact preview dialog, returns grounded answer, revokes consent on profile switch/reset, and shows redacted preview in `AiReportDialog`
- [ ] **AdMob Test Ads & UMP:** Debug/QA builds display **Google test ads only**; banners collapse cleanly on failure; no ads on splash, Live TV, Devotional, Pooja, Family, Birth Profiles, Kundali, Compatibility, Reminders, Temples, Planner, or Account Deletion; privacy options row opens UMP form when required
- [ ] **Account Deletion:** In-app confirmation deletes synthetic test account server data then Auth user; verify idempotency and retry message on simulated failure
- [ ] **Screenshots:** Capture EN + TE screenshots of Home, Panchangam, Kundali, Dasha, Compatibility, AI Pandit consent dialog, Live TV, Settings/Privacy, and Play Store listing assets
