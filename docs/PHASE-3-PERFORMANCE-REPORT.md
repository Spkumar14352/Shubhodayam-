# Shubhodayam — Phase 3 Performance Report

**Date:** 2026-12-22  
**Measurement Rule:** Only directly measured build/artifact values are recorded below. No physical-device frame rates, cold-start milliseconds, or battery benchmarks were invented (no device/emulator available in this container).

## 1. Directly Measured Artifact Metrics
| Metric | Value | Source |
| --- | --- | --- |
| Debug APK Path | `app/build/outputs/apk/debug/app-debug.apk` | Gradle `:app:assembleDebug` |
| Debug APK Size | **33,149,961 bytes (31.61 MiB)** | `os.path.getsize` |
| Zip Entries | **352** | Python `zipfile` |
| Uncompressed DEX Total | **86,558,520 bytes** (debug unminified, no R8) | Python `zipfile` |
| Uncompressed `res/` Total | **2,166,168 bytes** | Python `zipfile` |
| Uncompressed `assets/` Total | **43,033 bytes** | Python `zipfile` |

*Note:* Release APK/AAB sizes are expected to be smaller if R8 minification (`isMinifyEnabled`) and resource shrinking are enabled after verifying ProGuard/R8 rules for Moshi, Retrofit, Media3, AdMob, and AstronomyEngine. Currently `isMinifyEnabled = false` in `app/build.gradle.kts` to stay conservative until full device QA completes.

## 2. Directly Measured Build & Verification Durations (`--no-daemon`)
| Task | Duration |
| --- | --- |
| `compile_applet` (incremental debug APK) | ~95s |
| `./gradlew :app:testDebugUnitTest --no-daemon` | 3m 11s |
| `./gradlew :app:lintDebug --no-daemon` | 2m 39s |
| `./gradlew :app:lintRelease --no-daemon` | 3m 14s |

## 3. Static Performance & Reliability Review
- **Main-Thread Safety:** Network calls (`NewsRepository`, `CricketRepository`, `LiveStatusRepository`, `RadioRepository`, `SupabaseSessionProvider`, `AiPanditService`, `AiReportService`) run on `Dispatchers.IO`. Astronomy/eclipse/widget calculations run on `Dispatchers.Default` in `MainViewModel`.
- **Network Hardening:** `OkHttpClient` timeouts configured (10–12s connect, 12–20s read); `Mutex` prevents duplicate concurrent refreshes in `NewsRepository`, `CricketRepository`, `SupabaseSessionProvider`, and `AiPanditService`.
- **Memory & Lifecycle:** `InAppArticleBrowserDialog` handles `onRenderProcessGone` on API 26+; `MainViewModel.onCleared()` stops radio playback; `AiReportService` bounds its local report queue to 25 items.
- **Unverified (Device QA Required):** Cold/warm start time, LazyColumn scroll jank on low-RAM devices, WebView memory under heavy publisher pages, ExoPlayer HLS buffering on cellular networks, WorkManager Doze-mode wake timing.
