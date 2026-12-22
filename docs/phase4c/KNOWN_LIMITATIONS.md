# Shubhodayam — Phase 4C Known Limitations

1. **Varjyam Not Calculated:** The existing `AstronomyEngine` does not compute Varjyam timings. The calendar Date Detail Panel discloses this transparently rather than fabricating estimates.
2. **Manual Rasi & Nakshatra Only:** Family profiles store user-selected Rasi and Nakshatra labels marked as manual. Automated natal chart / janma-rasi computation from birth time and coordinates is not part of Phase 4C.
3. **Inexact Notification Delivery Timing:** All reminders use Android `WorkManager` with zero exact-alarm permissions (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`). Doze mode, battery saver, or OEM background restrictions may delay notification delivery.
4. **No Cloud Sync for Family/Personal Data:** Family profiles, personal events, custom dashboard layout, and reminder history are intentionally local-only and excluded from Android cloud backup. Reinstalling the app clears local records.
5. **No Physical Device / Emulator QA in Build Environment:** Automated unit, Robolectric, Lint, and backend contract tests passed in this container, but interactive rendering, dark-theme contrast on physical panels, widget placement/resizing, WorkManager firing under Doze, and TalkBack traversal on real hardware were **not executed**.
6. **GitHub Push Pending:** The build container does not contain a `.git` repository remote; changes must be pushed from the workspace GitHub integration.
7. **Remaining Minor Lint Style Warnings:** Three `UseKtx` hints/warnings remain in `Phase4CReminderWorker.kt` (`edit().putString(...).apply()`).
