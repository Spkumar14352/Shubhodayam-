# Shubhodayam — Phase 3 Test Evidence

**Date:** 2026-12-22  
**Gradle Version:** `9.3.1` (`--no-daemon`)

## 1. Executed Build & Verification Commands
| Command | Exit Code | Duration | Result |
| --- | --- | --- | --- |
| `compile_applet` (`assembleDebug`) | 0 | ~95s | **PASS** |
| `./gradlew :app:testDebugUnitTest --no-daemon` | 0 | 3m 11s | **PASS** (21 suites, 135 tests, 0 fail, 0 err, 0 skip) |
| `./gradlew :app:lintDebug --no-daemon` | 0 | 2m 39s | **PASS** (0 errors, 123 warnings, 3 hints) |
| `./gradlew :app:lintRelease --no-daemon` | 0 | 3m 14s | **PASS** (0 errors, 123 warnings, 3 hints) |
| `./gradlew :app:bundleRelease` | — | — | **BLOCKED** (No upload keystore/passwords in container) |
| `deno check` / `deno test` | — | — | **NOT EXECUTED** (`deno` not installed in container) |
| Instrumented / Emulator / Device QA | — | — | **NOT EXECUTED** (No Android emulator or ADB available) |

## 2. Exact Unit & Robolectric Test Breakdown (`TEST-*.xml`)
| Suite | Tests | Fail | Err | Skip | Time |
| --- | ---: | ---: | ---: | ---: | ---: |
| `com.example.BabyNamesTest` | 7 | 0 | 0 | 0 | 16.714s |
| `com.example.DailyMorningReminderTest` | 7 | 0 | 0 | 0 | 19.195s |
| `com.example.ExampleUnitTest` | 4 | 0 | 0 | 0 | 0.156s |
| `com.example.FestivalCalendarTest` | 6 | 0 | 0 | 0 | 0.813s |
| `com.example.FestivalDatesTest` | 8 | 0 | 0 | 0 | 0.621s |
| `com.example.GrahanamMuhurthamTest` | 7 | 0 | 0 | 0 | 0.87s |
| `com.example.JavaTimeDesugaringTest` | 2 | 0 | 0 | 0 | 16.369s |
| `com.example.LiveStatusTest` | 10 | 0 | 0 | 0 | 0.358s |
| `com.example.LiveTvViewModelTest` | 7 | 0 | 0 | 0 | 0.21s |
| `com.example.NotificationSchedulersTest` | 6 | 0 | 0 | 0 | 2.888s |
| `com.example.NumerologyCalculatorTest` | 5 | 0 | 0 | 0 | 0.007s |
| `com.example.RadioPlayerTest` | 4 | 0 | 0 | 0 | 2.702s |
| `com.example.ShubhalekhaTest` | 7 | 0 | 0 | 0 | 6.956s |
| `com.example.ads.AdsManagerTest` | 8 | 0 | 0 | 0 | 0.01s |
| `com.example.data.RepositoryHardeningTest` | 9 | 0 | 0 | 0 | 0.54s |
| `com.example.phase3.Phase3SecurityAndRegressionTest` | 8 | 0 | 0 | 0 | 0.372s |
| `com.example.ui.BilingualUiRegressionTest` | 5 | 0 | 0 | 0 | 3.429s |
| `com.example.utilities.CalculatorsTest` | 14 | 0 | 0 | 0 | 0.021s |
| `com.example.utilities.ToolRegistryTest` | 3 | 0 | 0 | 0 | 0.029s |
| `com.example.widget.PanchangWidgetProviderTest` | 5 | 0 | 0 | 0 | 0.772s |
| `com.example.widget.WidgetUpdaterTest` | 3 | 0 | 0 | 0 | 0.121s |
| **TOTAL** | **135** | **0** | **0** | **0** | — |

## 3. Android Lint Summary (Debug & Release Identical)
- **Errors:** **0**
- **Warnings:** **123**
  - `UseKtx`: 41
  - `GradleDependency`: 31
  - `NewerVersionAvailable`: 10
  - `ModifierParameter`: 9
  - `HardcodedText`: 9
  - `UnusedResources`: 7 (`colors.xml` template colors `purple_200/500/700`, `teal_200/700`, `black`, `white`)
  - `IconLauncherShape`: 5
  - `AndroidGradlePluginVersion`: 2
  - `IconLocation`: 2
  - `RtlHardcoded`: 2 (`widget_panchang.xml` lines 9, 11)
  - `ApplySharedPref`: 1 (`UserPreferencesRepository.kt:241`)
  - `OldTargetApi`: 1
  - `RedundantLabel`: 1 (`AndroidManifest.xml:31`)
  - `SetJavaScriptEnabled`: 1 (`NewsScreen.kt:674`)
  - `SmallSp`: 1 (`widget_panchang.xml:62`, `10.5sp`)
- **Hints:** **3** (`AutoboxingStateCreation`: 3)

## 4. Kotlin Compiler Warnings
- Only 1 remaining compiler warning across Debug and Release: `NumberWordsTool.kt:58:21` (`LocalClipboardManager` deprecated in favor of `LocalClipboard`).

## 5. Debug APK Artifact & BuildConfig Verification
- **Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Size:** `33,149,961 bytes` (`31.61 MiB`)
- **SHA-256:** `2893a4fa1a122ad17ce0ef65615280fe476ab61190feb1e345b10005a5924ed5`
- **Zip entries:** `352` (suspicious files `.jks`/`.keystore`/`.pem`/`.env`/`service_role`: **none**)
- **Release `BuildConfig.java`:** `GEMINI_API_KEY=""`, `CRICKET_API_KEY=""`, `YOUTUBE_API_KEY=""`, `ADMOB_RELEASE_APP_CONFIGURED=false` (expected since no `.env` is stored in container).
- **Debug `BuildConfig.java`:** exclusively Google official test AdMob IDs (`ca-app-pub-3940256099942544~3347511713`, `/9214589741`, `/1033173712`, `/2247696110`).
