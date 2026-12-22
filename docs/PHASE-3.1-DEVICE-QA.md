# Phase 3.1 Device Compatibility & Performance QA Checklist

**Container Constraint:** No Android Emulator, physical device, or ADB is available in this cloud build environment. All runtime device checks below are **PENDING** owner/QA execution.

## Measured Build-Time Artifacts (Verified Locally)
- **Debug APK Size:** `32,134,809` bytes (`30.65 MiB`)
- **DEX Count:** `16`
- **Kotlin Compilation Warnings:** `0` (Debug & Release)
- **R8 / Code Shrinking:** `isMinifyEnabled = false` in `app/build.gradle.kts` (recommended follow-up to evaluate shrinking & resource shrinking with full Play/AdMob/Media3/YouTube keep rules before public launch).

## Manual API-Level & Device Matrix (All PENDING)

| API Level | Android Version | Key Checks | Status |
|-----------|----------------|------------|--------|
| API 24–25 | 7.0 / 7.1 | Core library desugaring (`java.time`), Keystore AES-256-GCM encrypt/decrypt, onboarding, Panchangam, widget | **PENDING** |
| API 31 | 12 | `PendingIntent` flags, notification & widget rendering, Media3 radio playback | **PENDING** |
| API 33 | 13 | Runtime `POST_NOTIFICATIONS` permission grant/deny flow, morning reminder notification | **PENDING** |
| API 34 | 14 | Foreground service `mediaPlayback` type stability, edge-to-edge layout insets | **PENDING** |
| API 35 | 15 | 16 KB page size native lib check, predictive back behavior, dark/light theme | **PENDING** |
| API 36 | 16 | Target SDK 36 behavior, system bar contrast, AdMob UMP consent & test ads | **PENDING** |

## End-to-End Functional Walkthrough Checklist (PENDING)
- [ ] All 20 modules open without crashes in Telugu and English.
- [ ] Light / Dark / System themes preserve readable contrast.
- [ ] Online vs offline behavior clearly labels Sample vs Live content (News, Cricket, Live TV, AI features).
- [ ] AI Report submission sends online when configured, saves encrypted offline when disconnected, and syncs automatically via WorkManager upon reconnect.
- [ ] Radio background playback continues cleanly and suppresses interstitial ads during active playback.
- [ ] Home screen Panchangam widget displays localized Telugu/English values and refreshes on tap.
- [ ] 2027 calendar & Panchangam spot-check (Ugadi, Sankranti, Vinayaka Chavithi, Dasara, Deepavali).
- [ ] Cold start time, memory footprint, and frame pacing profiled on a real mid-range device.
