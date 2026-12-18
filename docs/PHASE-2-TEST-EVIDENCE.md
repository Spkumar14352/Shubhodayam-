# Shubhodayam — Phase 2 Test & Verification Evidence

All verification results below reflect commands actually executed in this build environment after the final Phase 2 edits. Items requiring an emulator, physical Android device, upload keystore, Maven Central access, or `.git` workspace metadata are explicitly documented as **Blocked** or **Not Executed**.

---

## 1. Executed Build & Toolchain Verification

### Gradle & Wrapper Verification (`./gradlew --version`)
- **Status:** **PASSED**
```text
Gradle 9.3.1
Kotlin: 2.2.21
Groovy: 4.0.29
Launcher JVM: 21.0.13.1 (Eclipse Adoptium 21.0.13.1+2-LTS)
Daemon JVM: Compatible with Java 25, any vendor (from gradle/gradle-daemon-jvm.properties)
```

### Debug Build (`:app:assembleDebug`)
- **Command:** `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Artifact:** `app/build/outputs/apk/debug/app-debug.apk` (`30M`)
- **Kotlin Compiler Warnings (pre-existing non-blocking):**
  - `HomeScreen.kt:1557:35`: `Condition is always 'true'`
  - `NumberWordsTool.kt:58:21`: Deprecated `LocalClipboardManager`

---

## 2. Unit & Robolectric Test Execution (`:app:testDebugUnitTest`)

- **Command:** `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Totals (parsed from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - **Total:** `121`
  - **Passed:** `121`
  - **Failed:** `0`
  - **Skipped:** `0`

| Test Suite | Total | Passed | Failed | Coverage Focus |
| --- | ---: | ---: | ---: | --- |
| `com.example.ads.AdsManagerTest` | 7 | 7 | 0 | Debug test fallback, release null/test-ID rejection, UMP consent/privacy-options transitions, radio-safe interstitial cooldown |
| `com.example.widget.PanchangWidgetProviderTest` | 5 | 5 | 0 | Offline fallback on missing/stale cache, EN/TE labels, multi-instance refresh, midnight `tomorrow` rollover & `ACTION_DATE_CHANGED` recomputation |
| `com.example.widget.WidgetUpdaterTest` | 3 | 3 | 0 | Pre-existing widget JSON formatting & festival lookup |
| `com.example.NotificationSchedulersTest` | 6 | 6 | 0 | Morning dedup, Rahu Kalam scheduling/city offset, festival eve gating, boot resync |
| `com.example.DailyMorningReminderTest` | 7 | 7 | 0 | Morning time parsing, delay calculation, WorkManager schedule/cancel sync |
| `com.example.data.RepositoryHardeningTest` | 6 | 6 | 0 | HTTPS stream filtering, News Live/Cached/Sample attribution, `SocketTimeoutException` timeouts, Cricket/AI 429 & `CancellationException` propagation, `AiPanditService` |
| `com.example.ui.BilingualUiRegressionTest` | 5 | 5 | 0 | Jetpack Compose Robolectric UI verification in EN/TE (`NewsScreen`, `RadioScreen`, `CricketSubScreen`, `SettingsSubScreen` Ad Privacy, `AiPanditSubScreen` disclaimer) |
| `com.example.BabyNamesTest` | 7 | 7 | 0 | Baby names lookup & filtering |
| `com.example.FestivalCalendarTest` | 6 | 6 | 0 | Telugu festival calculations |
| `com.example.FestivalDatesTest` | 8 | 8 | 0 | Festival date accuracy |
| `com.example.GrahanamMuhurthamTest` | 7 | 7 | 0 | Eclipse & Muhurtham windows |
| `com.example.LiveStatusTest` | 10 | 10 | 0 | Server & YouTube API parsing |
| `com.example.LiveTvViewModelTest` | 7 | 7 | 0 | Channel polling & error handling |
| `com.example.NumerologyCalculatorTest` | 5 | 5 | 0 | Numerology formulas |
| `com.example.RadioPlayerTest` | 4 | 4 | 0 | Curated stations & player state |
| `com.example.ShubhalekhaTest` | 7 | 7 | 0 | Invitation builders & word limits |
| `com.example.utilities.CalculatorsTest` | 14 | 14 | 0 | Utility calculators |
| `com.example.utilities.ToolRegistryTest` | 3 | 3 | 0 | Utilities registry |
| `com.example.ExampleUnitTest` | 4 | 4 | 0 | Baseline checks |

> **Container Note on Robolectric SDK:** Existing and Phase 2 Robolectric suites pin `@Config(sdk = [34])` because the offline build container caches Android SDK 34's `android-all` JAR and cannot reach Maven Central to download SDK 36 (`MavenArtifactFetcher` `IOException`).

---

## 3. Android Lint Verification (`:app:lintDebug`)

- **Command:** `./gradlew :app:lintDebug --no-daemon`
- **Status:** **FAILED (exit code `1`)**
- **Summary (`app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt`):**
  - **Errors:** `554` total (`554 [NewApi]`, `0 [FullBackupContent]`, `0 [UnsafeOptInUsageError]`)
  - **Warnings:** `114`
  - **Hints:** `3`
- **Root Cause Analysis:**
  - All `16` non-`NewApi` lint errors resolved (`12` `FullBackupContent` issues in `backup_rules.xml`/`data_extraction_rules.xml` and `4` `UnsafeOptInUsageError` calls in `RadioPlaybackService.kt`).
  - Remaining `554` errors are `[NewApi]` caused by pre-existing `java.time.*` calls across the app under `minSdk = 24` without `coreLibraryDesugaring` (`com.android.tools:desugar_jdk_libs` is unavailable in this offline container). See `docs/RELEASE-BLOCKERS.md`.

---

## 4. Section 9 Complete Verification Matrix

| Verification Requirement | Status | Evidence / Blocker |
| --- | --- | --- |
| Gradle wrapper & `--version` | **Passed** | `./gradlew --version` -> Gradle `9.3.1`, Kotlin `2.2.21` |
| Debug APK build (`:app:assembleDebug`) | **Passed** | Exit code `0`, `app/build/outputs/apk/debug/app-debug.apk` (`30M`) |
| Unit & Robolectric test suite (`:app:testDebugUnitTest`) | **Passed** | `121/121` passed across 19 test classes (`0` failed, `0` skipped) |
| Widget rendering, EN/TE localization, multi-instance & date rollover | **Passed** | `PanchangWidgetProviderTest` (5 tests) & `WidgetUpdaterTest` (3 tests) |
| Notification scheduling, dedup, WorkManager sync & boot resync | **Passed** | `NotificationSchedulersTest` (6 tests) & `DailyMorningReminderTest` (7 tests) |
| AdMob debug/release ID separation, consent gate & radio-safe interstitial | **Passed** | `AdsManagerTest` (7 tests) |
| API timeout (`SocketTimeoutException`), 429 rate-limit, News/Cricket/AI fallbacks & HTTPS radio | **Passed** | `RepositoryHardeningTest` (6 tests) |
| Telugu & English Compose UI regression & consent/error-banner checks | **Passed** | `BilingualUiRegressionTest` (5 tests) |
| Android Lint (`:app:lintDebug`) | **Failed (Pre-existing `[NewApi]` blocker)** | `554 [NewApi]` errors (`java.time.*` on `minSdk 24` without online `desugar_jdk_libs`); `0` non-`NewApi` errors |
| Signed release build (`:app:bundleRelease`) | **Blocked** | Upload keystore (`my-upload-key.jks`), `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` absent in container |
| Git branch `release/phase-2-pending-functionality` & Draft PR | **Blocked** | Container workspace contains no `.git` repository (`fatal: not a git repository`) |
| Live emulator/device E2E verification (AdMob SDK ad fill, UMP GDPR UI, physical widget pinning, boot reboot, ExoPlayer audio focus, live YouTube/RSS/CricAPI calls) | **Not Executed** | No Android Emulator (`adb`) or live Play Services runtime in container |
