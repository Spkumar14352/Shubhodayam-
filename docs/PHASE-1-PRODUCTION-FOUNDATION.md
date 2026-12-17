# Phase 1 — Production foundation (partial, draft)
Baseline: a31277c0a20862cf6706b881ff420022861251bb. Tree inventory: 198 tracked files. Selected build, manifest, network, signing, backup, media and backend source inspected; not a full line-by-line audit.
## Changes
- Remove incomplete AdMob manifest placeholder and AD_ID declaration until SDK integration; remove duplicate INTERNET permission.
- Preserve package ID, SDKs, version, release signing and existing AI Studio debug key when present. Use default debug key otherwise. KEY_ALIAS optional, default upload.
- Ignore common keystore formats and local env variants. Existing tracked secrets are not removed by ignore rules.
- Add matching Media3 HLS dependency for existing .m3u8 radio streams; restrict service export and cross-protocol redirects. Verify notification/lockscreen controls and streams.
- Use Gemini header authentication and align greeting model with other existing AI services; redact selected request errors and response bodies. Require HTTPS for live-status server.
## Verification evidence
- GitHub tree and selected exact source read; expected source substitutions checked before creating commit.
- Local git clone failed with DNS resolution error; Android build, unit tests, lint, emulator and signed AAB NOT EXECUTED. No claim of feature parity or successful compilation.
## Remaining release blockers
- Full source and dependency audit, official Gradle wrapper files (not fabricated); install Gradle 9.3.1 and generate wrapper using gradle wrapper --gradle-version 9.3.1, then commit scripts and jar. Existing daemon toolchain requests Java 25; compile SDK 36.1 must be installed.
- From Android Studio or installed Gradle: gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug; then run instrumentation on physical/emulated devices. Run :app:bundleRelease with secure KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD and optional KEY_ALIAS; verify upload certificate and bundle.
- Client-side Gemini, Cricket and optional YouTube keys remain extractable; migrate to authenticated/rate-limited server or verified Firebase AI/App Check without disabling existing features. Rotate any previously distributed keys. Do not ship paid/private keys in APK/AAB. Verify model availability. Existing public live-status endpoint has verify_jwt=false; review caching and abuse controls.
- Global cleartext retained for legacy radio compatibility pending stream inventory and HTTPS-only migration; do not treat as security closure. Test radio discovery, HLS and redirects, media buttons.
- Location/camera permission necessity, notification timing, backup/data extraction rules, consent and privacy disclosures require full usage and device review; no unverified removal of functional permissions.
- AdMob and widget integration belong to Phase 2; no ads are implemented in this change.
- Do not merge until build and regression evidence is available.
