# Phase 5B.2-C — QA Test Report

## Automated Verification Summary
| Check | Command | Result |
|---|---|---|
| Android unit & Robolectric tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **PASS — 53 suites, 302 tests, 0 failures, 0 errors, 0 skipped** |
| New Part A hardening tests | `Phase5B2CHardeningTest` (Robolectric SDK 34) | **7 / 7 PASS** (0.26s) |
| New Part B/D/E Kundali tests | `Phase5B2CKundaliValidationTest` (Robolectric SDK 34) | **9 / 9 PASS** (0.503s) |
| Debug APK build | `./gradlew :app:assembleDebug --no-daemon` | **PASS** (19s) — `44,881,687` bytes (`42.80 MiB`) |
| Debug APK SHA-256 | `sha256sum app/build/outputs/apk/debug/app-debug.apk` | `ec29d8f6e53a05e307a82d8567ee0885ffbfe16c2acd6bb95bf2b257b464e4d2` |
| Android Lint | `./gradlew :app:lintDebug --no-daemon` | **PASS — 0 errors, 135 warnings, 2 hints** |
| Static secret & manifest hygiene | `node .github/scripts/check_static_hygiene.mjs` | **PASS — 0 findings** |
| Node backend & hygiene tests | `node --test ...` | **PASS — 36 / 36 tests** |
| Applet build verification | `compile_applet` | **PASS — Build succeeded** |

## Notable Coverage in New Suites
- `Phase5B2CHardeningTest`: transient Keystore recovery, invalidated key preservation, auth failure preservation, malformed ciphertext preservation, future schema read-only lock, failed `commit()` consistency (delete-last, clear-all, unlink, migration), concurrent duplicate-save rejection (`DUPLICATE_SAVE_IN_FLIGHT`), structured `LocalDataCleanupResult`, birthplace catalog provenance (no `2–5 km` claim across all 47 entries).
- `Phase5B2CKundaliValidationTest`: all 28 NASA JPL Horizons DE441 fixtures (196 planetary vectors + 137 retrograde checks), J2000 Spica offset quantification, all 12 Rashi / 27 Nakshatra / 108 Pada boundaries + Vimshottari lords, equatorial 4-quadrant Ascendant checks, polar undefined guard, high-latitude flag, Whole-Sign 12-house mapping, South Indian fixed-sign grid layout, `APPROXIMATE` instability detection, `UNKNOWN` noon/midnight non-fabrication, pre-1906 blocked review, 1943 India War Time `UTC+06:30`, and bilingual responsible astrology notice.

## Environment Limitation
No Android emulator or ADB is available inside this container. On-device visual rendering, TalkBack screen-reader audits, and Keystore hardware-backed lifecycle checks are tracked as pending in `PENDING_VERIFICATION.md`.
