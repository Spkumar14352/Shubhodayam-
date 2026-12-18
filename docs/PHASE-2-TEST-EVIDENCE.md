# Shubhodayam — Phase 2 Test & Verification Evidence

All verification results below reflect commands actually executed after the **Phase 2 Final Corrections** (`AdMobConfig` debug isolation, Core Library Desugaring, GitHub Actions CI & `gradlew.bat` restoration, and release API key stripping + backend proxy clients). Items requiring a live Supabase deployment, upload keystore, physical device/emulator (`adb`), or `.git` workspace metadata are explicitly documented as **Blocked** or **Not Executed**.

---

## 1. Executed Build & Toolchain Verification

### Gradle Wrapper & Toolchain Verification
- **`gradlew` & `gradlew.bat`:** Restored via `./gradlew wrapper --gradle-version 9.3.1 --no-daemon` (`BUILD SUCCESSFUL`).
- **Gradle & Daemon JVM:** Gradle `9.3.1`, Kotlin `2.2.21`, Daemon JVM Java `25` (`gradle/gradle-daemon-jvm.properties`), Launcher JVM Java `21`.

### Debug APK Build (`:app:assembleDebug`)
- **Command:** `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Artifact:** `app/build/outputs/apk/debug/app-debug.apk`
- **Kotlin Compiler Warnings (pre-existing non-blocking):**
  - `HomeScreen.kt:1557:35`: `Condition is always 'true'`
  - `NumberWordsTool.kt:58:21`: Deprecated `LocalClipboardManager`

### Build-Variant `BuildConfig` & Manifest Verification (`:app:generateDebugBuildConfig` / `:app:generateReleaseBuildConfig`)
Verified empirically both with default workspace environment and with `-PADMOB_*` + `-PGEMINI_API_KEY` / `-PCRICKET_API_KEY` / `-PYOUTUBE_API_KEY` Gradle properties:
- **Debug (`BuildConfig.java` & merged `AndroidManifest.xml`):** Unconditionally sets `ADMOB_RELEASE_APP_CONFIGURED = false`, `ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713"`, `ADMOB_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"`, `ADMOB_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"`, `ADMOB_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"`.
- **Release (`BuildConfig.java`):** Preserves configured production `ADMOB_*` values (`ADMOB_RELEASE_APP_CONFIGURED = true` when valid non-test App ID is provided) while unconditionally setting `GEMINI_API_KEY = ""`, `CRICKET_API_KEY = ""`, and `YOUTUBE_API_KEY = ""`.

---

## 2. Unit & Robolectric Test Execution (`:app:testDebugUnitTest`)

- **Command:** `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Reconciled Totals (parsed directly from `app/build/test-results/testDebugUnitTest/TEST-*.xml`):**
  - **Total:** `127` across `20` test suites
  - **Passed:** `127`
  - **Failed:** `0`
  - **Skipped:** `0`

| Test Suite | Total | Passed | Failed | Coverage Focus |
| --- | ---: | ---: | ---: | --- |
| `com.example.ads.AdsManagerTest` | 8 | 8 | 0 | Debug exclusively uses Google test IDs (`3347511713` / `9214589741` / `1033173712` / `2247696110`) even when prod IDs are supplied, release null/test-ID rejection, UMP consent/privacy-options, radio-safe interstitial cooldown |
| `com.example.JavaTimeDesugaringTest` | 2 | 2 | 0 | Verifies `java.time` APIs (`LocalDate`, `LocalTime`, `ZonedDateTime`, `Duration`, `ChronoUnit`, `DateTimeFormatter`) and `PanchangProvider`/`LunarCalendar` on Robolectric **API 24 & API 25** (`minSdk = 24`) |
| `com.example.data.RepositoryHardeningTest` | 9 | 9 | 0 | `SupabaseSessionProvider` unconfigured/cache/refresh JWT flow, release mode blocks direct client-side keys & missing session calls, rejects `http://` proxies, sends `Authorization: Bearer <jwt>` without static app secrets, timeout/429 fallbacks, `CancellationException` propagation |
| `com.example.LiveStatusTest` | 10 | 10 | 0 | Server & YouTube API parsing, release-mode direct `YOUTUBE_API_KEY` exclusion, HTTPS enforcement, and missing-session offline guard |
| `com.example.widget.PanchangWidgetProviderTest` | 5 | 5 | 0 | Offline fallback, EN/TE labels, multi-instance refresh, midnight `tomorrow` rollover & `ACTION_DATE_CHANGED` |
| `com.example.widget.WidgetUpdaterTest` | 3 | 3 | 0 | Widget JSON formatting & festival lookup |
| `com.example.NotificationSchedulersTest` | 6 | 6 | 0 | Morning dedup, Rahu Kalam scheduling/city offset, festival eve gating, boot resync |
| `com.example.DailyMorningReminderTest` | 7 | 7 | 0 | Morning time parsing, delay calculation, WorkManager schedule/cancel sync |
| `com.example.ui.BilingualUiRegressionTest` | 5 | 5 | 0 | Compose Robolectric UI verification in EN/TE (`NewsScreen`, `RadioScreen`, `CricketSubScreen`, `SettingsSubScreen` Ad Privacy, `AiPanditSubScreen`) |
| `com.example.BabyNamesTest` | 7 | 7 | 0 | Baby names lookup & filtering |
| `com.example.FestivalCalendarTest` | 6 | 6 | 0 | Telugu festival calculations |
| `com.example.FestivalDatesTest` | 8 | 8 | 0 | Festival date accuracy |
| `com.example.GrahanamMuhurthamTest` | 7 | 7 | 0 | Eclipse & Muhurtham windows |
| `com.example.LiveTvViewModelTest` | 7 | 7 | 0 | Channel polling & error handling |
| `com.example.NumerologyCalculatorTest` | 5 | 5 | 0 | Numerology formulas |
| `com.example.RadioPlayerTest` | 4 | 4 | 0 | Curated stations & player state |
| `com.example.ShubhalekhaTest` | 7 | 7 | 0 | Invitation builders & word limits |
| `com.example.utilities.CalculatorsTest` | 14 | 14 | 0 | Utility calculators |
| `com.example.utilities.ToolRegistryTest` | 3 | 3 | 0 | Utilities registry |
| `com.example.ExampleUnitTest` | 4 | 4 | 0 | Baseline checks |

---

## 3. Android Lint Verification (`:app:lintDebug`)

- **Command:** `./gradlew :app:lintDebug --no-daemon`
- **Status:** **PASSED (exit code `0`)**
- **Summary (parsed from `app/build/reports/lint-results-debug.xml`):**
  - **Errors:** `0` (**`0 [NewApi]`**, down from `554` via `isCoreLibraryDesugaringEnabled = true` + `com.android.tools:desugar_jdk_libs:2.1.5` at `minSdk = 24`, with zero `[NewApi]` suppressions)
  - **Warnings:** `115`
  - **Hints:** `3`

---

## 4. Phase 2 Final Verification Matrix

| Verification Requirement | Status | Evidence / Blocker |
| --- | --- | --- |
| Gradle wrapper (`gradlew` / `gradlew.bat`) | **Passed** | Restored via `./gradlew wrapper --gradle-version 9.3.1 --no-daemon` |
| Debug APK build (`:app:assembleDebug`) | **Passed** | Exit code `0`, `l8DexDesugarLibDebug` & `assembleDebug` succeeded |
| Unit & Robolectric test suite (`:app:testDebugUnitTest`) | **Passed** | `127/127` passed across `20` test suites (`0` failed, `0` skipped) |
| `java.time` compatibility on Android API 24 & 25 | **Passed** | `JavaTimeDesugaringTest` (`@Config(sdk = [24, 25])`, `2/2` passed) |
| Android Lint (`:app:lintDebug`) | **Passed** | Exit code `0`; `0` errors (`0 [NewApi]`), `115` warnings, `3` hints |
| Debug vs Release `BuildConfig` AdMob & key separation | **Passed** | Verified via `:app:generateDebugBuildConfig` & `:app:generateReleaseBuildConfig` (`SHUBHODAYA_APP_TOKEN` removed; `GEMINI_API_KEY`/`CRICKET_API_KEY`/`YOUTUBE_API_KEY` empty `""` in release) |
| Supabase Edge Function TypeScript check & live deploy | **Not Executed / Blocked** | `deno` and `supabase` CLIs and live project credentials are absent in container |
| GitHub Actions CI run (`50099683814` & `50229163117` root-cause fix) | **Updated Locally / Pending Remote CI Trigger** | Fixed `.github/workflows/android.yml` (`setup-android@v4`, `setup-java@v5`, `platforms;android-36.1`, Node 24 actions); cannot trigger remotely until pushed to GitHub |
| Git branch push & Pull Request update | **Blocked** | Container workspace lacks `.git` repository metadata |
| Live Supabase Edge Function deployment (`ai-proxy`, `cricket-proxy`, `live-status`) | **Blocked** | No live Supabase project credentials/CLI session in container |
| Signed release build (`:app:bundleRelease`) | **Blocked** | Upload keystore (`my-upload-key.jks`), `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` absent in container |
| Live emulator/device E2E QA (`adb`) | **Not Executed** | No Android Emulator or `adb` in container |
