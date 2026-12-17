# Shubhodayam — Phase 2 Test & Verification Evidence

All results below reflect commands actually executed in this container after the final Phase 2 code and test edits.

---

## 1. Executed Toolchain & Build Verification

### Gradle & Wrapper Verification
```text
$ ./gradlew --version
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
- **Kotlin Compiler Warnings (non-blocking pre-existing):**
  - `HomeScreen.kt:1557:35`: `Condition is always 'true'`
  - `NumberWordsTool.kt:58:21`: Deprecated `LocalClipboardManager`

---

## 2. Unit & Robolectric Test Execution (`:app:testDebugUnitTest`)

- **Command:** `./gradlew :app:testDebugUnitTest --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Totals (verified from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - **Total:** `112`
  - **Passed:** `112`
  - **Failed:** `0`
  - **Skipped:** `0`

| Test Suite | Total | Passed | Failed | Notes |
| --- | ---: | ---: | ---: | --- |
| `com.example.ads.AdsManagerTest` | 6 | 6 | 0 | AdMob debug/release ID separation, consent gate, radio-safe interstitial cooldown |
| `com.example.widget.PanchangWidgetProviderTest` | 4 | 4 | 0 | Offline fallback on missing/stale cache, EN/TE labels, multi-instance refresh |
| `com.example.widget.WidgetUpdaterTest` | 3 | 3 | 0 | Pre-existing widget JSON formatting & festival lookup |
| `com.example.NotificationSchedulersTest` | 6 | 6 | 0 | Morning dedup, Rahu Kalam scheduling/city offset, festival eve gating, boot resync |
| `com.example.DailyMorningReminderTest` | 7 | 7 | 0 | Morning time parsing, delay calc, WorkManager sync/cancel |
| `com.example.data.RepositoryHardeningTest` | 4 | 4 | 0 | HTTPS stream filter, News Live/Cache/Sample attribution, Cricket 429, AI cancellation/429 |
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

> **Container Note on Robolectric SDK:** Existing project Robolectric tests pin `@Config(sdk = [34])` (or `[33]`) because the offline container pre-caches Android SDK 34's `android-all` JAR and cannot reach Maven Central to download SDK 36 (`MavenArtifactFetcher` `IOException`). All Phase 2 Robolectric test suites follow `@Config(sdk = [34])` for reproducible offline execution.

---

## 3. Android Lint Verification (`:app:lintDebug`)

- **Command:** `./gradlew :app:lintDebug --no-daemon`
- **Status:** **FAILED (exit code `1`)**
- **Summary (`app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt`):**
  - **Errors:** `554` total (`554 [NewApi]`, `0 [FullBackupContent]`, `0 [UnsafeOptInUsageError]`)
  - **Warnings:** `114`
  - **Hints:** `3`
- **Root Cause Analysis:**
  - All `16` non-`NewApi` lint errors uncovered in the initial run (`12` `FullBackupContent` rules in `backup_rules.xml`/`data_extraction_rules.xml` and `4` Media3 `@OptIn(UnstableApi::class)` calls in `RadioPlaybackService.kt`) were fixed and verified clean (`0` remaining).
  - Every remaining `554` error is `[NewApi]` caused by pre-existing `java.time.*` calls across the app on `minSdk = 24` without `coreLibraryDesugaring` (`com.android.tools:desugar_jdk_libs` is not cached in this offline container). See `docs/RELEASE-BLOCKERS.md`.

---

## 4. Not Executed / Blocked in Container

The following items could **not** be executed here and are explicitly marked blocked:

1. **Git Branching & PR Creation (`release/phase-2-pending-functionality`):** `git` metadata (`.git`) is not present in the container workspace (`fatal: not a git repository`).
2. **Signed Release Build (`:app:bundleRelease`):** Production upload keystore (`KEYSTORE_PATH` / `my-upload-key.jks`), `STORE_PASSWORD`, and `KEY_PASSWORD` are not present.
3. **Interactive Emulator / Physical Device Verification:** No Android emulator or `adb` runtime exists in this execution container. Live rendering of AdMob test banners/interstitials, UMP GDPR consent dialogs, physical widget pinning/midnight alarms, `BootAndTimeChangeReceiver` on real device reboot, ExoPlayer HTTPS audio focus, and live RSS/CricAPI/Gemini network calls require verification on an emulator or physical Android device.
4. **Core Library Desugaring Verification:** Cannot download `com.android.tools:desugar_jdk_libs` in the offline container without Maven access.
