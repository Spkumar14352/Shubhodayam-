# Phase 6A — Google Play Store Compliance Audit

## App Identity & Metadata
- **Application ID:** `com.spk.shubhodaya`
- **App Name (`strings.xml` & `metadata.json`):** `Shubhodaya` (10 chars, <= 30 char Play limit, no emojis/ALL CAPS/buzzwords)
- **Target Version:** `versionName = "1.0.0"`, proposed `versionCode = 3` *(confirm strictly greater than Play Console upload history)*
- **SDK Levels:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1` (current Play target API compliant)
- **Release Debuggable:** Release build type does not set `isDebuggable = true` (defaults to `false`)
- **Dynamic Code Loading (DCL):** None found.

## Binary Compatibility Verification (Inspected from Actual APK)
- **Artifact Inspected:** `app/build/outputs/apk/debug/app-debug.apk` (`34,931,067` bytes)
- **Native Libraries:** `8` total `.so` files (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`)
- **64-bit Support:** Present (`arm64-v8a`, `x86_64`)
- **16 KB Page-Size & Archive Alignment:** **8/8 uncompressed**, **ALL 8 zip data offsets `mod 16384 == 0`**, **ALL 64-bit ELF `PT_LOAD` `p_align == 16384`**. *(Must re-verify on the signed release AAB/APK once built.)*

## Permissions & API Minimization
- **Declared:** `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` (`mediaPlayback`), `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, foreground-only `ACCESS_COARSE_LOCATION` & `ACCESS_FINE_LOCATION`.
- **Disallowed/Broad Permissions:** **0** (no background location, no `READ_MEDIA_IMAGES`/`READ_MEDIA_VIDEO`, no `READ_EXTERNAL_STORAGE`, no exact alarm permissions).
- **Photo Selection:** Android Photo Picker (`PickVisualMedia`).

## Official Links & Support Contact
Configured in `app/build.gradle.kts` and `OfficialLegalLinks`:
- Privacy Policy: `https://shubhodayam.prodxstore.com/privacy-policy` *(live HTTP verification pending)*
- Terms: `https://shubhodayam.prodxstore.com/terms` *(live HTTP verification pending)*
- Support: `https://shubhodayam.prodxstore.com/support` *(live HTTP verification pending)*
- Data Deletion: `https://shubhodayam.prodxstore.com/data-deletion` *(live HTTP verification pending)*
- Support Email: `prodxstoresupport@gmail.com`

## Content Licensing & Third-Party Policies
| Content Type | Current Implementation | Licensing / Compliance Action Needed |
|---|---|---|
| Astronomy Calculations | `io.github.cosinekitty:astronomy:2.1.19` (MIT) | Preserve MIT copyright/notice in app attributions |
| Live TV | Official `android-youtube-player` embed; 11 verified channel IDs synced with `live-status`; 4 unverified IDs disabled | Confirm YouTube Terms compliance & embeddability; never overlay ads on player |
| Radio | HTTPS-only streams via Radio Browser API + curated fallback list | Verify stream redistribution/linking compliance per broadcaster before launch |
| Devotional Audio | HTTPS-only `audioUrl` catalog | Audit source recording copyrights/public-domain status prior to public launch |
| News | RSS-to-JSON headlines linking to original publisher HTTPS sites (`eenadu.net`, `sakshi.com`, `thehindu.com`, `espncricinfo.com`, `speakingtree.in`) | Confirm RSS/snippet attribution & fair-link terms |
| Astrology Content | Traditional cultural/informational framing with preliminary Lahiri & non-medical disclaimers | Keep disclaimers visible; no deceptive or guaranteed-outcome claims |
| AI Content Reporting | In-app `AiReportDialog` + `AiReportService` + `ai-proxy` rate-limited reporting with personalized excerpt redaction | Verified locally; verify end-to-end after `ai-proxy` deployment |
